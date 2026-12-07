package org.example;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Arrays;

final class FenetreEncodage extends JFrame {
    final JMenuItem login = new JMenuItem("Login");
    final JMenuItem logout = new JMenuItem("Logout");
    final JMenuItem quitter = new JMenuItem("Quitter");

    final JTextField titre = new JTextField(30);
    final JTextField isbn = new JTextField(19);
    final JSpinner pages = entier(0, 0, 2000, 10);
    final JSpinner annee = entier(1900, 1900, 2100, 1);
    final JTextField prix = new JTextField("0,00", 7);
    final JSpinner stock = entier(0, 0, 1000, 1);
    final JComboBox<ClientObep.Choix> auteurs = new JComboBox<>();
    final JComboBox<ClientObep.Choix> sujets = new JComboBox<>();
    final JButton ajouterAuteur = new JButton("Ajouter");
    final JButton ajouterSujet = new JButton("Ajouter");
    final JButton ajouterLivre = new JButton("Ajouter nouveau livre");
    final JButton vider = new JButton("Vider les champs");

    private final JTextField hote = new JTextField(18);
    private final JTextField port = new JTextField(7);
    private final JTextField identifiant = new JTextField(18);
    private final JLabel statut = new JLabel("Non connecté");
    private final DefaultTableModel livres = new DefaultTableModel(
            new String[]{"Id", "Titre", "Auteur", "Sujet", "ISBN", "Pages", "Année", "Prix", "Stock"}, 0) {
        @Override
        public boolean isCellEditable(int ligne, int colonne) {
            return false;
        }
    };

    record Identifiants(String hote, String port, String login, String motDePasse) {}
    record NouvelAuteur(String nom, String prenom, String naissance) {}

    FenetreEncodage(String adresseServeur, String portServeur) {
        super("Application Encodage");
        hote.setText(adresseServeur);
        port.setText(portServeur);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        JMenu session = new JMenu("Session");
        session.add(login);
        session.add(logout);
        session.addSeparator();
        session.add(quitter);
        JMenuBar menu = new JMenuBar();
        menu.add(session);
        setJMenuBar(menu);

        JPanel contenu = new JPanel(new BorderLayout(0, 14));
        contenu.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        JPanel formulaire = new JPanel(new GridLayout(1, 2, 20, 0));
        formulaire.add(formulaireLivre());
        formulaire.add(formulaireClassement());
        contenu.add(formulaire, BorderLayout.NORTH);
        contenu.add(tableau(), BorderLayout.CENTER);
        contenu.add(statut, BorderLayout.SOUTH);
        setContentPane(contenu);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    private JPanel formulaireLivre() {
        JPanel panneau = new JPanel(new GridBagLayout());
        placer(panneau, etiquette("Titre", titre), 0, 0, 1, 1, 0);
        placer(panneau, titre, 1, 0, 4, 1, 1);
        placer(panneau, etiquette("ISBN", isbn), 0, 1, 1, 1, 0);
        placer(panneau, isbn, 1, 1, 3, 1, 1);
        placer(panneau, vider, 4, 1, 1, 3, 0);
        placer(panneau, etiquette("Pages", pages), 0, 2, 1, 1, 0);
        placer(panneau, pages, 1, 2, 1, 1, 0);
        placer(panneau, etiquette("Année de publication", annee), 2, 2, 1, 1, 0);
        placer(panneau, annee, 3, 2, 1, 1, 0);
        placer(panneau, etiquette("Prix", prix), 0, 3, 1, 1, 0);
        placer(panneau, prix, 1, 3, 1, 1, 0);
        placer(panneau, etiquette("Stock", stock), 2, 3, 1, 1, 0);
        placer(panneau, stock, 3, 3, 1, 1, 0);
        return panneau;
    }

    private JPanel formulaireClassement() {
        JPanel panneau = new JPanel(new GridBagLayout());
        auteurs.setPrototypeDisplayValue(new ClientObep.Choix(0, "Nom et prénom de l’auteur"));
        sujets.setPrototypeDisplayValue(new ClientObep.Choix(0, "Nom du sujet du livre"));
        placer(panneau, etiquette("Auteur", auteurs), 0, 0, 1, 1, 0);
        placer(panneau, auteurs, 1, 0, 1, 1, 1);
        placer(panneau, ajouterAuteur, 2, 0, 1, 1, 0);
        placer(panneau, etiquette("Sujet", sujets), 0, 1, 1, 1, 0);
        placer(panneau, sujets, 1, 1, 1, 1, 1);
        placer(panneau, ajouterSujet, 2, 1, 1, 1, 0);
        placer(panneau, ajouterLivre, 0, 2, 3, 1, 1);
        return panneau;
    }

    private JPanel tableau() {
        JLabel libelle = new JLabel("Liste des livres encodés lors de cette session");
        libelle.setForeground(new Color(32, 74, 135));
        libelle.setFont(libelle.getFont().deriveFont(Font.BOLD, 16f));

        JTable tableau = new JTable(livres);
        tableau.setFillsViewportHeight(true);
        tableau.getTableHeader().setReorderingAllowed(false);
        int[] largeurs = {45, 220, 160, 135, 140, 60, 60, 65, 60};
        for (int i = 0; i < largeurs.length; i++) {
            tableau.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        }
        tableau.setPreferredScrollableViewportSize(new Dimension(980, 160));

        JPanel panneau = new JPanel(new BorderLayout(0, 6));
        panneau.add(libelle, BorderLayout.NORTH);
        panneau.add(new JScrollPane(tableau), BorderLayout.CENTER);
        return panneau;
    }

    private static JSpinner entier(int valeur, int minimum, int maximum, int pas) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(valeur, minimum, maximum, pas));
        JSpinner.NumberEditor editeur = new JSpinner.NumberEditor(spinner, "0");
        editeur.getTextField().setFocusLostBehavior(JFormattedTextField.PERSIST);
        spinner.setEditor(editeur);
        return spinner;
    }

    private static JLabel etiquette(String texte, JComponent champ) {
        JLabel etiquette = new JLabel(texte);
        etiquette.setLabelFor(champ);
        return etiquette;
    }

    private static void placer(JPanel panneau, JComponent champ, int x, int y, int largeur,
                               int hauteur, double poids) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = largeur;
        c.gridheight = hauteur;
        c.weightx = poids;
        c.anchor = GridBagConstraints.LINE_START;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(3, 4, 3, 4);
        panneau.add(champ, c);
    }

    private static JPanel formulaireDialogue(String[] etiquettes, JComponent... champs) {
        JPanel panneau = new JPanel(new GridBagLayout());
        for (int i = 0; i < champs.length; i++) {
            placer(panneau, etiquette(etiquettes[i], champs[i]), 0, i, 1, 1, 0);
            placer(panneau, champs[i], 1, i, 1, 1, 1);
        }
        return panneau;
    }

    Identifiants demanderIdentifiants() {
        JPasswordField passe = new JPasswordField(18);
        JPanel panneau = formulaireDialogue(new String[]{"Serveur", "Port", "Login", "Mot de passe"},
                hote, port, identifiant, passe);
        int reponse = JOptionPane.showConfirmDialog(this, panneau, "Entrée en session",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        char[] caracteres = passe.getPassword();
        try {
            if (reponse == JOptionPane.OK_OPTION) {
                return new Identifiants(hote.getText().strip(), port.getText().strip(),
                        identifiant.getText(), new String(caracteres));
            }
            return null;
        } finally {
            Arrays.fill(caracteres, '\0');
            passe.setText("");
        }
    }

    NouvelAuteur demanderAuteur() {
        JTextField nom = new JTextField(20);
        JTextField prenom = new JTextField(20);
        JTextField naissance = new JTextField(10);
        JPanel panneau = formulaireDialogue(new String[]{"Nom", "Prénom", "Naissance (AAAA-MM-JJ)"},
                nom, prenom, naissance);
        int reponse = JOptionPane.showConfirmDialog(this, panneau, "Nouvel auteur",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (reponse != JOptionPane.OK_OPTION) {
            return null;
        }
        return new NouvelAuteur(nom.getText().strip(), prenom.getText().strip(), naissance.getText().strip());
    }

    String demanderSujet() {
        return JOptionPane.showInputDialog(this, "Nom du sujet", "Nouveau sujet", JOptionPane.PLAIN_MESSAGE);
    }

    void afficherEtat(boolean connecte, boolean occupe) {
        boolean disponible = connecte && !occupe;
        login.setEnabled(!connecte && !occupe);
        logout.setEnabled(disponible);
        for (JComponent champ : new JComponent[]{titre, isbn, pages, annee, prix, stock, auteurs,
                sujets, ajouterAuteur, ajouterSujet, ajouterLivre, vider}) {
            champ.setEnabled(disponible);
        }
    }

    void afficherStatut(String texte) {
        statut.setText(texte);
    }

    void afficherErreur(String message) {
        JOptionPane.showMessageDialog(this, message, "Application Encodage", JOptionPane.ERROR_MESSAGE);
    }

    void ajouterLigne(Object... colonnes) {
        livres.addRow(colonnes);
    }

    void viderFormulaire() {
        titre.setText("");
        isbn.setText("");
        pages.setValue(0);
        annee.setValue(1900);
        prix.setText("0,00");
        stock.setValue(0);
    }

    void reinitialiserSession() {
        auteurs.removeAllItems();
        sujets.removeAllItems();
        livres.setRowCount(0);
    }
}
