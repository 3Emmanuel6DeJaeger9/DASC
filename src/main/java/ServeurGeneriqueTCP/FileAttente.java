package ServeurGeneriqueTCP;

import java.util.ArrayDeque;
import java.util.concurrent.FutureTask;

final class FileAttente {
    private final ArrayDeque<FutureTask<Reponse>> requetes = new ArrayDeque<>();
    private boolean fermee;

    synchronized void ajouter(FutureTask<Reponse> tache) {
        if (fermee) {
            tache.cancel(false);
            return;
        }
        requetes.addLast(tache);
        notify();
    }

    synchronized FutureTask<Reponse> retirer() throws InterruptedException {
        while (requetes.isEmpty() && !fermee) {
            wait();
        }
        return requetes.pollFirst();
    }

    synchronized void fermer() {
        fermee = true;
        for (FutureTask<Reponse> tache : requetes) {
            tache.cancel(false);
        }
        requetes.clear();
        notifyAll();
    }
}
