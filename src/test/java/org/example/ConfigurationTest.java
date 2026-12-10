package org.example;

import org.example.config.Configuration;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

public class ConfigurationTest {
    @Rule
    public final TemporaryFolder dossier = new TemporaryFolder();

    @Test
    public void relectureEtDiagnostics() throws IOException {
        Path fichier = dossier.newFile("achat.properties").toPath();
        String[] args = {fichier.toString()};
        Files.writeString(fichier, "PORT_PAYMENT=5001\n");
        assertEquals(5001, Configuration.charger(args, "").port("PORT_PAYMENT"));
        Files.writeString(fichier, "PORT_PAYMENT=5012\n");
        Configuration config = Configuration.charger(args, "");
        assertEquals(5012, config.port("PORT_PAYMENT"));
        verifierErreur(fichier, "IP_SERVEUR", assertThrows(IllegalArgumentException.class,
                () -> config.obligatoire("IP_SERVEUR")));

        for (String port : new String[]{"0", "65536", "abc"}) {
            Files.writeString(fichier, "PORT_PAYMENT=" + port);
            verifierErreur(fichier, "PORT_PAYMENT", assertThrows(IllegalArgumentException.class,
                    () -> Configuration.charger(args, "").port("PORT_PAYMENT")));
        }
    }

    private void verifierErreur(Path fichier, String cle, Exception erreur) {
        assertTrue(erreur.getMessage().contains(fichier.toString()));
        assertTrue(erreur.getMessage().contains(cle));
    }
}
