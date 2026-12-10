package org.example.achat;

import org.example.model.entity.Book;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

final class VueAchat extends JPanel {
    private static final Color ENCRE = new Color(28, 54, 77);
    private static final Color VERT = new Color(0, 105, 94);
    private final NumberFormat euros = NumberFormat.getCurrencyInstance(Locale.FRANCE);
    final JTextField nom = new JTextField(13), prenom = new JTextField(13);
    final JCheckBox nouveau = new JCheckBox("Nouveau client");
    final JButton accueillir = action("Accueillir");
    final JLabel identite = titre("Accueil");
    final JTextField numero = new JTextField(), titre = new JTextField(), auteur = new JTextField(),
            prenomAuteur = new JTextField(), sujet = new JTextField(), prix = new JTextField();
    final List<JTextField> filtres = List.of(numero, titre, auteur, prenomAuteur, sujet, prix);
    final JButton rechercher = new JButton("Rechercher");
    final JTable livres = table(new String[]{"N°", "Titre", "Auteur", "Sujet", "ISBN", "Année", "Prix", "Stock"},
            48, 260, 175, 140, 135, 62, 82, 55);
    final JTable panier = table(new String[]{"N°", "Livre", "Prix unitaire", "Quantité", "Montant"},
            48, 380, 125, 90, 130);
    final JSpinner ajout = quantite(), retrait = quantite();
    final JButton ajouter = action("Ajouter au panier"), retirer = new JButton("Retirer"),
            vider = new JButton("Vider le panier"), annuler = new JButton("Annuler la session"),
            payer = action("Valider le paiement");
    final JLabel total = titre("");
    final JLabel message = new JLabel();
    private final JLabel resultats = new JLabel();

    VueAchat() {
        super(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        nom.setDisabledTextColor(ENCRE);
        prenom.setDisabledTextColor(ENCRE);
        JPanel accueil = new JPanel(new BorderLayout(12, 0));
        accueil.add(identite, BorderLayout.WEST);
        accueil.add(rangee(new JLabel("Nom"), nom, new JLabel("Prénom"), prenom, nouveau, accueillir),
                BorderLayout.EAST);
        add(accueil, BorderLayout.NORTH);

        JPanel criteres = new JPanel(new GridLayout(1, 0, 8, 0));
        String[] noms = {"N° du livre", "Titre", "Nom de l’auteur", "Prénom", "Sujet", "Prix max. (€)"};
        for (int i = 0; i < noms.length; i++) {
            JPanel champ = new JPanel(new BorderLayout(0, 3));
            JLabel label = new JLabel(noms[i]);
            label.setLabelFor(filtres.get(i));
            champ.add(label, BorderLayout.NORTH);
            champ.add(filtres.get(i));
            criteres.add(champ);
        }
        JPanel recherche = new JPanel(new BorderLayout(10, 0));
        recherche.add(criteres);
        recherche.add(rechercher, BorderLayout.EAST);
        JPanel catalogue = new JPanel(new BorderLayout(0, 7));
        catalogue.add(recherche, BorderLayout.NORTH);
        catalogue.add(avecEntete(livres));
        JPanel choix = new JPanel(new BorderLayout());
        choix.add(resultats, BorderLayout.WEST);
        choix.add(rangee(new JLabel("Quantité"), ajout, ajouter), BorderLayout.EAST);
        catalogue.add(choix, BorderLayout.SOUTH);

        JPanel vente = new JPanel(new BorderLayout(0, 6));
        JPanel entete = new JPanel(new BorderLayout());
        entete.add(titre("Panier"), BorderLayout.WEST);
        entete.add(total, BorderLayout.EAST);
        vente.add(entete, BorderLayout.NORTH);
        vente.add(avecEntete(panier));
        JPanel commandes = new JPanel(new BorderLayout());
        commandes.add(rangee(new JLabel("Quantité"), retrait, retirer, vider), BorderLayout.WEST);
        commandes.add(rangee(annuler, payer), BorderLayout.EAST);
        vente.add(commandes, BorderLayout.SOUTH);

        JSplitPane separation = new JSplitPane(JSplitPane.VERTICAL_SPLIT, catalogue, vente);
        separation.setResizeWeight(0.57);
        separation.setBorder(null);
        catalogue.setMinimumSize(new Dimension(0, 165));
        vente.setMinimumSize(new Dimension(0, 140));
        add(separation);
        add(message, BorderLayout.SOUTH);
        accueil("Saisissez le nom et le prénom du client.");
    }

    private static JPanel rangee(Component... composants) {
        JPanel ligne = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        for (Component composant : composants) {
            ligne.add(composant);
        }
        return ligne;
    }

    private static JLabel titre(String texte) {
        JLabel label = new JLabel(texte);
        label.setForeground(ENCRE);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 18f));
        return label;
    }

    private static JButton action(String texte) {
        JButton bouton = new JButton(texte);
        bouton.setBackground(VERT);
        bouton.setForeground(Color.WHITE);
        bouton.setFocusPainted(false);
        return bouton;
    }

    private static JSpinner quantite() {
        JSpinner champ = new JSpinner(new SpinnerNumberModel(1, 1, Integer.MAX_VALUE, 1));
        JSpinner.NumberEditor editeur = new JSpinner.NumberEditor(champ, "0");
        editeur.getTextField().setColumns(5);
        editeur.getTextField().setFocusLostBehavior(JFormattedTextField.PERSIST);
        champ.setEditor(editeur);
        return champ;
    }

    private static JScrollPane avecEntete(JTable table) {
        JScrollPane zone = new JScrollPane(table);
        zone.setColumnHeaderView(table.getTableHeader());
        return zone;
    }

    private static JTable table(String[] noms, int... largeurs) {
        DefaultTableModel modele = new DefaultTableModel(noms, 0) {
            @Override
            public boolean isCellEditable(int ligne, int colonne) {
                return false;
            }
        };
        JTable table = new JTable(modele);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(201, 233, 228));
        table.setSelectionForeground(ENCRE);
        table.setShowVerticalLines(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        table.getTableHeader().setForeground(ENCRE);
        table.getTableHeader().setPreferredSize(new Dimension(0, 27));
        table.setPreferredScrollableViewportSize(new Dimension(850, 130));
        for (int i = 0; i < largeurs.length; i++) {
            TableColumn colonne = table.getColumnModel().getColumn(i);
            colonne.setPreferredWidth(largeurs[i]);
        }
        return table;
    }

    void afficherLivres(List<Book> liste) {
        DefaultTableModel modele = (DefaultTableModel) livres.getModel();
        modele.setRowCount(0);
        for (Book livre : liste) {
            String nomAuteur = livre.author() == null ? "" :
                    livre.author().firstName() + " " + livre.author().lastName();
            modele.addRow(new Object[]{livre.id(), livre.title(), nomAuteur,
                    livre.subject() == null ? "" : livre.subject().name(), livre.isbn(), livre.publishYear(),
                    livre.price() == null ? "—" : euros.format(livre.price()), livre.stockQuantity()});
        }
        resultats.setText(liste.size() + (liste.size() == 1 ? " résultat" : " résultats"));
    }

    void afficherPanier(PanierVente vente) {
        DefaultTableModel modele = (DefaultTableModel) panier.getModel();
        modele.setRowCount(0);
        for (PanierVente.Ligne ligne : vente.lignes()) {
            Book livre = ligne.livre();
            modele.addRow(new Object[]{livre.id(), livre.title(), euros.format(livre.price()),
                    ligne.quantite(), euros.format(ligne.montant())});
        }
        total.setText("Total   " + euros.format(vente.total()));
    }

    void accueil(String texte) {
        identite.setText("Accueil");
        nom.setText("");
        prenom.setText("");
        nouveau.setSelected(false);
        filtres.forEach(champ -> champ.setText(""));
        for (JSpinner champ : List.of(ajout, retrait)) {
            champ.setValue(1);
            ((JSpinner.DefaultEditor) champ.getEditor()).getTextField().setValue(1);
        }
        afficherLivres(List.of());
        resultats.setText("");
        afficherPanier(new PanierVente());
        informer(texte, false);
        activer(false, false);
        nom.requestFocusInWindow();
    }

    void activer(boolean actif, boolean occupe) {
        boolean vente = actif && !occupe;
        for (JComponent c : List.of(nom, prenom, nouveau, accueillir)) {
            c.setEnabled(!actif && !occupe);
        }
        filtres.forEach(champ -> champ.setEnabled(vente));
        for (JComponent c : List.of(rechercher, livres, panier, ajout, retrait, annuler)) {
            c.setEnabled(vente);
        }
        ajouter.setEnabled(vente && livres.getSelectedRow() >= 0);
        retirer.setEnabled(vente && panier.getSelectedRow() >= 0);
        vider.setEnabled(vente && panier.getRowCount() > 0);
        payer.setEnabled(vente && panier.getRowCount() > 0);
        setCursor(Cursor.getPredefinedCursor(occupe ? Cursor.WAIT_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    void informer(String texte, boolean erreur) {
        message.setForeground(erreur ? new Color(163, 45, 28) : VERT);
        message.setText(texte);
    }
}
