package org.example;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class TrameObep {
    private static final int LONGUEUR_MAX = 9999;

    private TrameObep() {}

    static void envoyer(DataOutputStream sortie, String commande, String... valeurs) throws IOException {
        StringBuilder requete = new StringBuilder(commande);
        for (String valeur : valeurs) {
            requete.append('#').append(valeur.replace("%", "%25").replace("#", "%23")
                    .replace("\r", "%0D").replace("\n", "%0A"));
        }
        byte[] octets = requete.toString().getBytes(StandardCharsets.UTF_8);
        if (octets.length == 0 || octets.length > LONGUEUR_MAX) {
            throw new IOException("La requête dépasse la taille autorisée par OBEP.");
        }
        // TCP1 attend quatre chiffres ASCII, puis les octets du message.
        sortie.writeBytes(String.format(Locale.ROOT, "%04d", octets.length));
        sortie.write(octets);
        sortie.flush();
    }

    static String[] recevoir(DataInputStream entree) throws IOException {
        byte[] entete = new byte[4];
        entree.readFully(entete);
        int longueur = 0;
        for (byte chiffre : entete) {
            if (chiffre < '0' || chiffre > '9') {
                throw reponseInvalide();
            }
            longueur = longueur * 10 + chiffre - '0';
        }
        if (longueur < 1 || longueur > LONGUEUR_MAX) {
            throw reponseInvalide();
        }
        byte[] octets = new byte[longueur];
        entree.readFully(octets);
        // Conserver les octets jusqu’au décodage des champs et de leurs échappements %XX.
        String[] champs = new String(octets, StandardCharsets.ISO_8859_1).split("#", -1);
        for (int i = 0; i < champs.length; i++) {
            champs[i] = decoder(champs[i]);
        }
        return champs;
    }

    private static String decoder(String champ) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream(champ.length());
        for (int i = 0; i < champ.length(); i++) {
            int octet = champ.charAt(i);
            if (octet == '%') {
                if (i + 2 >= champ.length()) {
                    throw reponseInvalide();
                }
                int haut = Character.digit(champ.charAt(++i), 16);
                int bas = Character.digit(champ.charAt(++i), 16);
                if (haut < 0 || bas < 0) {
                    throw reponseInvalide();
                }
                octet = haut * 16 + bas;
            }
            if (octet == 0) {
                throw reponseInvalide();
            }
            octets.write(octet);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(octets.toByteArray())).toString();
        } catch (CharacterCodingException e) {
            throw reponseInvalide();
        }
    }

    private static IOException reponseInvalide() {
        return new IOException("Trame OBEP invalide.");
    }
}
