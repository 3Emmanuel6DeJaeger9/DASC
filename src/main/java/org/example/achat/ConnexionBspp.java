package org.example.achat;

import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

public final class ConnexionBspp implements AutoCloseable {
    private final Socket socket = new Socket();
    private final ObjectOutputStream sortie;
    private final ObjectInputStream entree;

    public ConnexionBspp(String hote, int port, int delaiConnexion, int delaiReponse) throws IOException {
        try {
            socket.connect(new InetSocketAddress(hote, port), delaiConnexion);
            socket.setSoTimeout(delaiReponse);
            sortie = new ObjectOutputStream(socket.getOutputStream());
            sortie.flush();
            entree = new ObjectInputStream(socket.getInputStream());
        } catch (IOException e) {
            close();
            throw e;
        }
    }

    int portLocal() {
        return socket.getLocalPort();
    }

    public synchronized Reponse echanger(Requete requete) throws IOException {
        try {
            System.out.printf("[Vendeur %d] envoi %s%n", socket.getLocalPort(), requete.getClass().getSimpleName());
            sortie.reset();
            sortie.writeObject(requete);
            sortie.flush();
            if (!(entree.readObject() instanceof Reponse reponse)) {
                throw new IOException("Réponse BSPP invalide.");
            }
            System.out.printf("[Vendeur %d] reçu %s%n", socket.getLocalPort(), reponse.getClass().getSimpleName());
            return reponse;
        } catch (ClassNotFoundException | IOException e) {
            // Après un délai dépassé, une réponse tardive pourrait décaler tous les échanges.
            close();
            throw new IOException("Échange BSPP interrompu.", e);
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
