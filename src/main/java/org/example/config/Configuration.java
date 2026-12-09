package org.example.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Configuration {
    private final Path fichier;
    private final Properties proprietes = new Properties();

    private Configuration(Path fichier) {
        this.fichier = fichier;
    }

    public static Configuration charger(String[] args, String fichierParDefaut) throws IOException {
        if (args.length > 1) {
            throw new IllegalArgumentException("Un seul argument est attendu : le chemin du fichier .properties.");
        }
        Path fichier = args.length == 0 ? Path.of("config", fichierParDefaut) : Path.of(args[0]);
        Configuration configuration = new Configuration(fichier);
        try (Reader lecteur = Files.newBufferedReader(fichier)) {
            configuration.proprietes.load(lecteur);
        } catch (IOException | IllegalArgumentException e) {
            throw new IOException("Impossible de lire la configuration " + fichier + " (" + e.getMessage() + ").", e);
        }
        return configuration;
    }

    public String obligatoire(String cle) {
        String valeur = proprietes.getProperty(cle);
        if (valeur == null || valeur.isBlank()) {
            throw erreur(cle, "clé obligatoire absente ou vide");
        }
        return valeur;
    }

    public int entierPositif(String cle) {
        return entier(cle, Integer.MAX_VALUE);
    }

    public int port(String cle) {
        return entier(cle, 65535);
    }

    private int entier(String cle, int maximum) {
        String texte = obligatoire(cle).strip();
        try {
            int valeur = Integer.parseInt(texte);
            if (valeur >= 1 && valeur <= maximum) {
                return valeur;
            }
        } catch (NumberFormatException e) {
            // Le même diagnostic couvre un texte invalide et une valeur hors limites.
        }
        throw erreur(cle, "entier attendu entre 1 et " + maximum);
    }

    private IllegalArgumentException erreur(String cle, String raison) {
        return new IllegalArgumentException(fichier + " [" + cle + "] " + raison + ".");
    }
}
