package ServeurGeneriqueTCP;

import java.net.Socket;

public interface Protocole {
    String getNom();

    // Les protocoles avec état peuvent libérer leur session à la fermeture de la socket.
    default void deconnexion(Socket socket) {}

    // Le protocole est partagé. Seul le serveur lit et écrit sur la socket.
    Reponse TraiteRequete(Requete requete, Socket socket) throws FinConnexionException;
}
