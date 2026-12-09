package org.example.model.dao;

import java.util.ArrayList;
import java.util.List;

final class Filtres {
    private final StringBuilder conditions = new StringBuilder(" WHERE 1=1");
    private final List<Object> valeurs = new ArrayList<>();

    void egal(String colonne, Object valeur) {
        if (valeur != null && !"".equals(valeur)) {
            ajouter(colonne + " = ?", valeur);
        }
    }

    void contient(String colonne, String texte) {
        if (texte != null && !texte.isEmpty()) {
            String motif = texte.replace("!", "!!").replace("%", "!%").replace("_", "!_");
            ajouter(colonne + " LIKE ? ESCAPE '!'", "%" + motif + "%");
        }
    }

    void ajouter(String condition, Object valeur) {
        conditions.append(" AND ").append(condition);
        valeurs.add(valeur);
    }

    String conditions() {
        return conditions.toString();
    }

    Object[] parametres() {
        return valeurs.toArray();
    }
}
