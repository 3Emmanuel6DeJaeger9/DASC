# DASC

## Démarrer depuis IntelliJ IDEA

Ouvrir le `pom.xml` avec le JDK 21 et garder la racine du projet comme répertoire de travail. Dans la fenêtre Maven, exécuter `Lifecycle → package`. En terminal avec Maven et le JDK 21 dans le PATH, la commande équivalente est `mvn package`.

| Programme | Classe principale | Fichier externe par défaut |
|---|---|---|
| Client Encodage Swing | `org.example.Main` | `config/client-encodage.properties` |
| Serveur Achat | `org.example.achat.ServeurAchat` | `config/serveur-achat.properties` |
| Client Achat | `org.example.achat.ClientAchat` | `config/client-achat.properties` |

Le client Achat valide sa configuration. Le serveur Achat ouvre sa connexion JDBC et initialise ses sept DAO, puis ferme la connexion en fin de programme. La mise en écoute TCP viendra à l’étape réseau. Encodage ouvre la fenêtre Swing et utilise les délais indiqués en millisecondes.

Copier le fichier voulu sous un nom terminé par `.local.properties` dans `config`. Ces copies sont ignorées par Git. Remplacer l’hôte par celui de la VM, et renseigner les identifiants MySQL uniquement dans la copie du serveur Achat. Le port Achat d’exemple est 5001, à reporter dans les deux fichiers Achat. Dans IntelliJ, passer le chemin de la copie dans **Program arguments**.

Depuis la racine du projet, en PowerShell, après compilation :

```powershell
Copy-Item config/client-achat.properties config/client-achat.local.properties
java -cp target/classes org.example.achat.ClientAchat config/client-achat.local.properties
```

Changer `PORT_PAYMENT=5001` en `PORT_PAYMENT=5002` dans la copie, puis répéter uniquement la commande `java`. La trace affichera le nouveau port. Un fichier incomplet ou un port hors de 1 à 65535 entraîne un diagnostic sur la sortie d’erreur et un code de sortie 1.

## Vérifier les DAO

Après rechargement du projet Maven dans IntelliJ, exécuter `DaoTest` ou `mvn test`. Chaque test crée une base H2 privée en mémoire en mode MySQL, avec les sept tables de `src/test/resources/schema-v1.sql`. Les tests sont indépendants des paramètres JDBC locaux.

Pour vérifier la connexion au serveur MySQL, lancer `org.example.achat.ServeurAchat` avec `config/serveur-achat.local.properties`. Renseigner `JDBC_URL`, `JDBC_USER` et `JDBC_PASSWORD` dans cette copie. L’URL attendue a la forme `jdbc:mysql://adresse-de-la-vm:3306/PourStudent`.

Chaque DAO fournit `create` (retourne l’identifiant généré), `getById`, `load`, `update` et `delete`. Pour les recherches, un critère nul ou un texte vide laisse le champ libre. Les critères se combinent avec AND. Le prix maximum inclut la borne. Pour plusieurs écritures liées, utiliser `db.transaction(() -> { ... })` et lever une exception pour annuler l’ensemble.
