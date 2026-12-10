package ServeurGeneriqueTCP;

public class FinConnexionException extends Exception {
    private final Reponse reponse;

    public FinConnexionException(Reponse reponse) {
        this.reponse = reponse;
    }

    public Reponse getReponse() {
        return reponse;
    }
}
