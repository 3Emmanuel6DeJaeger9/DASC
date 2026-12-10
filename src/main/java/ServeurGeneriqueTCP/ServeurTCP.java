package ServeurGeneriqueTCP;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

public final class ServeurTCP implements AutoCloseable {
    private final Protocole protocole;
    private final Logger logger;
    private final ServerSocket ecoute;
    private final FileAttente file = new FileAttente();
    private final Thread[] pool;
    private final Thread acceptation;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final ExecutorService connexions = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("Connexion-", 1).factory());

    public ServeurTCP(InetAddress adresse, int port, int taillePool, Protocole protocole,
                      Logger logger) throws IOException {
        if (taillePool < 1) {
            throw new IllegalArgumentException("La taille du pool doit être positive.");
        }
        this.protocole = Objects.requireNonNull(protocole);
        this.logger = Objects.requireNonNull(logger);
        pool = new Thread[taillePool];
        ecoute = new ServerSocket(port, 0, adresse);
        for (int i = 0; i < taillePool; i++) {
            pool[i] = new Thread(this::traiterFile, "Pool-" + (i + 1));
            pool[i].start();
        }
        acceptation = new Thread(this::accepter, "Ecoute-" + getPort());
        acceptation.start();
        trace("%s en écoute sur le port %d, pool de %d", protocole.getNom(), getPort(), taillePool);
    }

    public int getPort() {
        return ecoute.getLocalPort();
    }

    public void attendreArret() throws InterruptedException {
        acceptation.join();
    }

    private void accepter() {
        try {
            while (!ecoute.isClosed()) {
                Socket socket = ecoute.accept();
                clients.add(socket);
                connexions.execute(() -> servir(socket));
            }
        } catch (IOException e) {
            if (!ecoute.isClosed()) {
                trace("Échec de accept : %s", e.getClass().getSimpleName());
            }
        }
    }

    private void traiterFile() {
        try {
            FutureTask<Reponse> tache;
            while ((tache = file.retirer()) != null) {
                tache.run();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Reponse traiter(Requete requete, Socket socket) throws FinConnexionException {
        String commande = requete.getClass().getSimpleName();
        try {
            Reponse reponse = Objects.requireNonNull(protocole.TraiteRequete(requete, socket));
            trace("Client %d, %s -> %s", socket.getPort(), commande, reponse.getClass().getSimpleName());
            return reponse;
        } catch (FinConnexionException e) {
            trace("Client %d, %s -> fin de session", socket.getPort(), commande);
            throw e;
        } catch (RuntimeException e) {
            trace("Client %d, %s -> échec (%s)", socket.getPort(), commande, e.getClass().getSimpleName());
            throw e;
        }
    }

    private void servir(Socket socket) {
        try (socket; ObjectOutputStream sortie = new ObjectOutputStream(socket.getOutputStream())) {
            sortie.flush();
            try (ObjectInputStream entree = new ObjectInputStream(socket.getInputStream())) {
                dialoguer(socket, entree, sortie);
            }
        } catch (EOFException e) {
            // Le client a fermé son flux.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | ClassNotFoundException | CancellationException e) {
            if (!ecoute.isClosed()) {
                trace("Client %d, échange interrompu (%s)", socket.getPort(), e.getClass().getSimpleName());
            }
        } finally {
            clients.remove(socket);
            protocole.deconnexion(socket);
            trace("Client %d déconnecté", socket.getPort());
        }
    }

    private void dialoguer(Socket socket, ObjectInputStream entree, ObjectOutputStream sortie)
            throws IOException, ClassNotFoundException, InterruptedException {
        while (!ecoute.isClosed()) {
            if (!(entree.readObject() instanceof Requete requete)) {
                trace("Client %d, objet inattendu", socket.getPort());
                return;
            }
            // Une seule requête en cours par connexion. Le pool ne fait aucune attente réseau.
            trace("Socket %d, reçu %s", socket.getPort(), requete.getClass().getSimpleName());
            FutureTask<Reponse> tache = new FutureTask<>(() -> traiter(requete, socket));
            file.ajouter(tache);
            try {
                Reponse reponse = tache.get();
                envoyer(sortie, reponse);
                trace("Socket %d, envoyé %s", socket.getPort(), reponse.getClass().getSimpleName());
            } catch (ExecutionException e) {
                if (e.getCause() instanceof FinConnexionException fin && fin.getReponse() != null) {
                    envoyer(sortie, fin.getReponse());
                }
                return;
            }
        }
    }

    private static void envoyer(ObjectOutputStream sortie, Reponse reponse) throws IOException {
        // Oublier les objets déjà sérialisés sur cette connexion persistante.
        sortie.reset();
        sortie.writeObject(reponse);
        sortie.flush();
    }

    private void trace(String format, Object... valeurs) {
        logger.Trace("[" + Thread.currentThread().getName() + "] " + format.formatted(valeurs));
    }

    @Override
    public synchronized void close() throws IOException {
        if (ecoute.isClosed()) {
            return;
        }
        ecoute.close();
        // Attendre la dernière admission avant de fermer les sockets bloquées en lecture.
        attendre(acceptation);
        file.fermer();
        for (Socket socket : clients) {
            try {
                socket.close();
            } catch (IOException e) {
                trace("Client %d, erreur de fermeture", socket.getPort());
            }
        }
        connexions.close();
        for (Thread thread : pool) {
            attendre(thread);
        }
        trace("Serveur arrêté");
    }

    private static void attendre(Thread thread) {
        boolean interrompu = false;
        while (thread.isAlive()) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                interrompu = true;
            }
        }
        if (interrompu) {
            Thread.currentThread().interrupt();
        }
    }
}
