# Home Student

Application desktop de gestion d'une résidence étudiante en Java 17, JavaFX, FXML, JDBC et MySQL/MariaDB.

## Prérequis

- JDK 17 ou supérieur
- Maven 3.9 ou supérieur
- WampServer démarré avec MySQL ou MariaDB activé

## Préparer WAMP

1. Démarrez le service MySQL/MariaDB dans WampServer.
2. Ouvrez phpMyAdmin et créez une base `home_student` avec le classement `utf8mb4_unicode_ci`.
3. Sélectionnez cette base, puis importez `src/main/resources/db/schema.sql`.
4. Si votre compte WAMP n'est pas `root` sans mot de passe, configurez les variables d'environnement décrites ci-dessous.

Le fichier SQL crée les tables, les contraintes, les déclencheurs et les données de démonstration. Au démarrage, l'application vérifie/applique le schéma et nécessite les droits de création/suppression de déclencheurs.

## Lancement

Depuis la racine du projet :

```powershell
# Facultatif : adaptez ces valeurs à votre configuration WAMP.
$env:HOME_STUDENT_DB_USERNAME = "root"
$env:HOME_STUDENT_DB_PASSWORD = ""
mvn clean javafx:run
```

L'URL par défaut est `jdbc:mysql://127.0.0.1:3306/home_student`. Pour MariaDB, utilisez par exemple `jdbc:mariadb://127.0.0.1:3306/home_student`; pour un autre port ou hôte, définissez `HOME_STUDENT_DB_URL`. Le nom d'utilisateur et le mot de passe peuvent être fournis via `HOME_STUDENT_DB_USERNAME` et `HOME_STUDENT_DB_PASSWORD`; ils ne sont pas à committer dans le dépôt.

## Comptes de démonstration

| Rôle | Adresse | Mot de passe |
|---|---|---|
| Gestionnaire | `gestionnaire@home-student.fr` | `password` |
| Étudiant approuvé | `etudiant@home-student.fr` | `password` |

Ces comptes sont exclusivement destinés au développement local. Changez leurs mots de passe et retirez les données de démonstration avant tout déploiement.

Une inscription crée un compte étudiant en attente de validation. Le gestionnaire peut approuver ou refuser les inscriptions depuis l'espace Résidents.

## Fonctions disponibles

- **Gestionnaire** : tableau de bord actualisé depuis MySQL (cartes et graphiques par bâtiment/catégorie), chambres (création, modification, suppression protégée, recherche et filtres), réservations (filtres, acceptation, refus motivé, annulation), incidents (priorité, détails, statut, assignation à un technicien, commentaires), résidents (validation et activation des comptes), paiements, bâtiments, techniciens, annonces, registre des visiteurs et export CSV.
- **Étudiant** : tableau de bord personnel, disponibilité des chambres par période, demandes et annulation de réservation, signalements d'incidents, consultation des paiements et annonces, enregistrement et sortie des visiteurs.
- Les accès JDBC utilisent des requêtes préparées. Les opérations de lecture/écriture des écrans sont exécutées en tâche de fond pour ne pas bloquer JavaFX.
- Les exports PDF, le stockage de photos, les visiteurs et la gestion complète des annonces/inventaires ne sont pas encore configurés dans cette version.

## Vérification manuelle

1. Démarrez WAMP, puis lancez `mvn clean javafx:run`.
2. Connectez-vous comme gestionnaire. Vérifiez le tableau de bord et les graphes, ouvrez **Chambres**, filtrez, ajoutez/modifiez une chambre, puis tentez de supprimer la chambre qui a une réservation active (le refus doit être explicite).
3. Ouvrez **Réservations** : acceptez une demande en attente, refusez-en une autre avec un motif, puis vérifiez les statuts. Confirmez que les conflits de dates sont rejetés.
4. Ouvrez **Incidents** : consultez le détail, ajoutez un commentaire, assignez le technicien et changez le statut. Les incidents critiques doivent être en tête et en rouge.
5. Ouvrez **Étudiants** : approuvez/refusez une demande en attente, puis activez/désactivez un compte.
6. Dans **Paiements**, sélectionnez une ligne, enregistrez un montant partiel puis le solde et vérifiez le statut. Essayez l'export CSV depuis plusieurs tableaux.
7. Ouvrez **Bâtiments**, **Techniciens**, **Annonces** et **Visiteurs** : créez les enregistrements de test, publiez une annonce et clôturez une visite.
8. Déconnectez-vous et connectez-vous comme étudiant. Recherchez des chambres sur des dates, envoyez une demande, annulez-la, signalez un incident depuis une réservation courante, consultez les paiements/annonces et enregistrez un visiteur.

Les tests automatisés actuels couvrent l'authentification et plusieurs validations métier. Le test manuel avec WAMP reste nécessaire pour valider les requêtes MySQL et les déclencheurs.

## Architecture

```text
src/main/java/fr/homestudent/
  HomeStudentApplication.java
  config/       Configuration et assemblage des dépendances
  controller/   Contrôleurs JavaFX
  dao/          Interfaces et accès MySQL
  model/        Modèles et énumérations
  service/      Authentification, inscription et règles métier
  util/         Base de données, navigation, tâches asynchrones et session
src/main/resources/
  application.properties
  css/app.css
  db/schema.sql
  fxml/
src/test/java/fr/homestudent/
```

La récupération par courriel n'est pas activée : aucun service d'envoi d'e-mail n'est configuré. L'écran de connexion indique de contacter le gestionnaire.
