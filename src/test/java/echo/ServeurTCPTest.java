package echo;

import ServeurGeneriqueTCP.Protocole;
import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;
import ServeurGeneriqueTCP.ServeurTCP;
import org.junit.Test;

import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.Socket;

import static org.junit.Assert.assertThrows;

public class ServeurTCPTest {
    @Test(timeout = 20000)
    public void echangesPersistants() throws Exception {
        VerificationEcho.main(new String[0]);
    }

    @Test(timeout = 10000)
    public void arretPendantLesLectures() throws Exception {
        InetAddress local = InetAddress.getLoopbackAddress();
        Protocole protocole = new Protocole() {
            @Override
            public String getNom() {
                return "Test fermeture";
            }

            @Override
            public Reponse TraiteRequete(Requete requete, Socket socket) {
                throw new AssertionError("Aucune requête attendue");
            }
        };
        try (ServeurTCP serveur = new ServeurTCP(local, 0, 1, protocole, message -> {});
             Socket a = new Socket(local, serveur.getPort());
             Socket b = new Socket(local, serveur.getPort())) {
            // A a initialisé ses deux flux. B n'a même pas transmis son en-tête.
            ObjectOutputStream sortie = new ObjectOutputStream(a.getOutputStream());
            sortie.flush();
            ObjectInputStream entreeA = new ObjectInputStream(a.getInputStream());
            ObjectInputStream entreeB = new ObjectInputStream(b.getInputStream());
            serveur.close();
            assertThrows(EOFException.class, entreeA::readObject);
            assertThrows(EOFException.class, entreeB::readObject);
        }
    }
}
