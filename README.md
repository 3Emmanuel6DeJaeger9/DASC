# DASC

## Démarrer depuis IntelliJ IDEA

Ouvrir le `pom.xml` avec le JDK 21 et garder la racine du projet comme répertoire de travail. Dans la fenêtre Maven, exécuter `Lifecycle → package`. En terminal avec Maven et le JDK 21 dans le PATH, la commande équivalente est `mvn package`.

| Programme | Classe principale | Fichier externe par défaut |
|---|---|---|
| Client Encodage Swing | `org.example.Main` | `config/client-encodage.properties` |
| Serveur Achat | `org.example.achat.ServeurAchat` | `config/serveur-achat.properties` |
| Client Achat Swing | `org.example.achat.ClientAchat` | `config/client-achat.properties` |

## Remise et démonstration en réseau (JDK 21)

À la racine du projet, `mvn clean package` exécute aussi `ObepTest` (simulation TCP des sept commandes V1) et `ConfigurationTest`. Le JAR principal démarre l’encodage par défaut. Le JAR `target/ClientBookEncoderJava-1.0-SNAPSHOT-tcp.jar` ne contient que le package générique. Le script écho ci-dessous refait une compilation indépendante dans des dossiers neufs et vérifie que `jdeps` retourne uniquement `java.base`.

### A · VM Linux

1. Dans le dossier `ServeurEncodage` de la V1, vérifier le port `PORT_ENCODING` dans `ServeurEncodage.conf` et le pool. Démarrer MySQL avec un schéma de démonstration V1 déjà initialisé et un employé de test. Utiliser le même schéma côté C (`OBEP_DB_NAME`, par défaut `PourStudent`) et dans `JDBC_URL`. Ne pas relancer `CreationBD` sur les données existantes.
2. Exécuter `./Serveur ServeurEncodage.conf` (si nécessaire, compiler avec `sh Compile.sh`). Attendre la trace `Serveur OBEP : port 5000` avec la configuration fournie.
3. Dans un second terminal, depuis le dossier de démonstration extrait, copier `config/serveur-achat.properties` en `config/serveur-achat.local.properties`. Mettre l’adresse LAN de la VM dans `IP_ECOUTE`, régler `PORT_PAYMENT`, `NB_THREADS_POOL`, `JDBC_URL`, `JDBC_USER` et `JDBC_PASSWORD`. Garder le mot de passe sur la VM. Lancer la commande suivante et attendre `BSPP en écoute`.

```sh
java -cp "application.jar:lib/*" org.example.achat.ServeurAchat config/serveur-achat.local.properties
```

En cas de reconstruction manuelle, `application.jar` est une copie de `target/ClientBookEncoderJava-1.0-SNAPSHOT.jar`. Placer dans `lib/` les dépendances d’exécution Maven `mysql-connector-j-8.0.32.jar` et `protobuf-java-3.21.9.jar`. Le JAR générique est déjà inclus sous forme de classes dans l’application.

### B · Windows

Copier `application.jar` et les deux exemples client. Créer leurs copies `.local.properties`. Renseigner `IP_SERVEUR` avec l’adresse LAN de A et faire correspondre les ports TCP (5000 pour Encodage et 5001 pour Achat dans les exemples). Seuls ces ports applicatifs doivent être accessibles depuis B. Lancer les clients depuis deux terminaux ou utiliser les classes principales dans IntelliJ.

```powershell
java -jar application.jar config/client-encodage.local.properties
java -cp application.jar org.example.achat.ClientAchat config/client-achat.local.properties
```

1. Se connecter avec un employé, vérifier les listes automatiques, ajouter un auteur avec sa date de naissance, un sujet puis un livre distinct à 10 € et stock 3. Noter son ID puis quitter la session. Le client trace `LOGIN`, `GET_AUTHORS`, `GET_SUBJECTS`, les ajouts et `LOGOUT`.
2. Dans Achat, créer un client puis rechercher le livre. Noter le numéro du client. Ajouter 2 (stock 1, total 20 €), redemander 2 (refus sans changement), retirer 1 (stock 2, total 10 €), vider (stock 3, total 0 €, même client), ajouter 1 et annuler (stock 3, panier supprimé, accueil).
3. Reprendre ce client sans cocher Nouveau, ajouter 1 puis payer. Le stock reste à 2, le panier de 10 € est payé et la fenêtre revient à l’accueil. Suivre `[Connexion-…]` puis `[Pool-…]` et le résultat. Vérifier après chaque clic dans MySQL en remplaçant les deux numéros d’exemple.

```sql
SET @livre = 123, @client = 45;
SELECT id, title, stock_quantity, price FROM books WHERE id = @livre;
SELECT c.id, c.clientId, c.amount, c.payed, i.bookId, i.quantity
FROM caddies c LEFT JOIN caddy_items i ON i.caddyId = c.id
WHERE c.clientId = @client ORDER BY c.id DESC, i.id;
```

### Valeurs conservées dans le code

- Le format OBEP V1 fixe les quatre chiffres ASCII (1 à 9999 octets), UTF-8, les séparateurs et échappements, les champs des listes, les réponses et le prix à six décimales. Le passage ISO-8859-1 conserve chaque octet avant le décodage des échappements. Le serveur réel exige aussi la date dans ADD_AUTHOR (AAAA-MM-JJ, année dès 1000), en complément du tableau p. 6.
- Les limites de 20, 100 et 255 octets sont contrôlées par les fonctions C V1. Pour CLIENT, les colonnes MySQL des noms ont 20 caractères. Les bornes de saisie (2000 pages, pas de 10, stock 1000, année 1900 à 2100, prix de 0 à 999,99) et les contrôles des chiffres reproduisent le formulaire Qt V1. Les dimensions, couleurs et formats monétaires français sont des choix d’affichage.
- Les noms et les champs BSPP relèvent du contrat des pages 8 et 9. Une quantité commence à 1. Le nombre d’exemplaires est un entier Java et SQL. Le montant reste décimal. Les prix proviennent de books car caddy_items ne stocke aucun prix unitaire.
- Les bornes de port 1 à 65535 valident TCP. Le port 0 demande au système un port de test libre. Le 0 du second argument de ServerSocket laisse le système choisir la longueur de sa file de connexions. Les délais et données fictives des tests sont des garde-fous et des scénarios reproductibles. Les paramètres des applications et de la démonstration écho sont dans config. Les traces courtes sont systématiques, sans option de niveau.

## Essayer BSPP

Dans IntelliJ, lancer `BsppTest` ou exécuter `mvn -Dtest=BsppTest test` pour ouvrir deux sockets locales et utiliser les DAO sur une base H2 temporaire. Le test utilise des clients et livres fictifs. Les traces identifient chaque connexion par son port local.

Pour un essai manuel, copier les deux fichiers Achat sous les noms `config/serveur-achat.local.properties` et `config/client-achat.local.properties`. Ces copies sont ignorées par Git. Passer chaque chemin dans **Program arguments** du programme correspondant. Si les copies datent des premières étapes, ajouter les clés d’écoute et de délai des exemples actuels.

1. Renseigner les paramètres JDBC de la base MySQL de test. Lancer `ServeurAchat` puis attendre la trace du port d’écoute. Pour un essai distant, utiliser l’adresse LAN du serveur pour `IP_ECOUTE` et `IP_SERVEUR`. Garder le même `PORT_PAYMENT` des deux côtés.
2. Lancer `ClientAchat`. Renseigner le nom et le prénom puis cliquer sur **Accueillir**. Cocher **Nouveau client** pour autoriser la création de la fiche. Une fiche unique déjà présente est réutilisée.
3. Filtrer le catalogue, sélectionner une ligne et choisir la quantité. Après chaque ajout ou retrait, le client relance la dernière recherche pour afficher le stock du serveur. Le prix maximum accepte la virgule ou le point.
4. **Vider le panier** envoie un `DEL_CADDY_ITEM` par ligne et conserve la session. Si un retrait échoue, les retraits confirmés restent visibles dans le résultat et la séquence s’arrête. **Annuler la session** envoie `CANCEL_CADDY`. Avant tout ajout, le serveur répond faux faute de panier et le client ferme alors la connexion. **Valider le paiement** envoie `PAY_CADDY` une fois le règlement effectué. La fenêtre revient à l’accueil après paiement ou annulation.
5. Pour vérifier le parcours Swing par TCP sur H2, lancer `ClientAchatTest` ou `mvn -Dtest=ClientAchatTest test`. Pour les transactions seules, lancer `PanierTest`.

Le panier affiché suit les opérations confirmées sur ce poste. Les six commandes BSPP ne permettent pas de relire un panier déjà ouvert. Le serveur réserve chaque numéro de client à une seule connexion. Si deux vendeurs demandent le même client, un seul est accepté, même en cochant **Nouveau client**. L’autre reste à l’accueil avec un message de refus. Vider le panier conserve cette réservation. Le paiement, l’annulation réussie ou la déconnexion détectée par le serveur libèrent le numéro. Après une coupure, vérifier la vente en base avant de la reprendre, surtout si la réponse au paiement manque.

## Vérifier les DAO

Après rechargement du projet Maven dans IntelliJ, exécuter `DaoTest` ou `mvn test`. Chaque test crée une base H2 privée en mémoire en mode MySQL, avec les sept tables de `src/test/resources/schema-v1.sql`. Les tests sont indépendants des paramètres JDBC locaux.

Pour vérifier la connexion au serveur MySQL, lancer `org.example.achat.ServeurAchat` avec `config/serveur-achat.local.properties`. Renseigner `JDBC_URL`, `JDBC_USER` et `JDBC_PASSWORD` dans cette copie. L’URL attendue a la forme `jdbc:mysql://adresse-de-la-vm:3306/PourStudent`.

Chaque DAO fournit `create` (retourne l’identifiant généré), `getById`, `load`, `update` et `delete`. Pour les recherches, un critère nul ou un texte vide laisse le champ libre. Les critères se combinent avec AND. Le prix maximum inclut la borne. Pour plusieurs écritures liées, utiliser `db.transaction(() -> { ... })` et lever une exception pour annuler l’ensemble.

## Serveur TCP générique et vérification écho

Depuis PowerShell à la racine du projet, exécuter `./verifier-echo.ps1 -Jdk 'C:\Program Files\Java\jdk-21.0.10'` en adaptant le chemin. Avec `JAVA_HOME` déjà réglé sur le JDK 21, `./verifier-echo.ps1` suffit. Le script compile le package seul, produit `target/ServeurGeneriqueTCP.jar`, affiche ses dépendances avec `jdeps`, puis compile et lance le programme écho avec ce seul JAR. Dans IntelliJ, la classe `echo.VerificationEcho` permet aussi de rejouer le scénario avec les classes du projet.

Le fichier `config/echo.properties` règle la démonstration. Le port 0 demande un port libre au système. Avec un seul thread de traitement, A reçoit A1, reste connecté, B reçoit B1 et A reçoit A2 sur la même socket. B envoie ensuite B2 et B3 avant de lire les deux réponses dans cet ordre. Une commande de fin vérifie la dernière réponse puis la fermeture.

Chaque connexion dispose d’un thread virtuel Java 21 pour les flux objets. Il dépose une tâche dans la file FIFO et attend le résultat avant de lire la requête suivante. Les threads du pool exécutent uniquement le traitement du protocole. Pour réutiliser le JAR, fournir les implémentations de `Requete`, `Reponse`, `Protocole` et `Logger` dans le projet consommateur. Créer le serveur dans un bloc try-with-resources et partager un protocole compatible avec les appels concurrents. Le serveur possède les flux et les sockets.
