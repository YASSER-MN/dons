# dons

Application web de dons d'objets entre particuliers : chacun publie des annonces, cherche un objet et écrit au donateur, par des pages HTML ou par une API hypermédia.

## Prérequis

- JDK 21 ou plus récent.
- Docker, seulement pour les tests sur PostgreSQL.
- Un accès à Internet au premier lancement de chaque commande : `./mvnw` télécharge Maven et les dépendances.

## Compiler et tester

Sous Windows, dans PowerShell, `.\mvnw.cmd` remplace `./mvnw` dans chaque commande.

```sh
./mvnw verify
```

Cette commande construit `target/dons.jar` et lance tous les tests, sauf ceux qui demandent Docker.
Pour lancer aussi ces derniers, et les tests de la base sur PostgreSQL au lieu de H2 :

```sh
./mvnw verify -Ppostgres
```

## Démarrer

Avec le JAR construit, ou directement avec Maven :

```sh
java -jar target/dons.jar
```

```sh
./mvnw spring-boot:run
```

L'application répond sur <http://localhost:8080/>.
Si le port 8080 est déjà utilisé, choisir un autre port :

```sh
java -jar target/dons.jar --server.port=8081
```

Le profil par défaut est `dev` : base H2 en mémoire, remise aux données de démonstration à chaque démarrage.
Ce profil sert à une démonstration locale : ses comptes et sa clé de signature sont publics.

| Compte | Mot de passe |
|---|---|
| `alice` | `alice-password` |
| `bob` | `bob-password` |

## API

```sh
curl -H 'Accept: application/prs.hal-forms+json' http://localhost:8080/
```

La racine est le seul point d'entrée : un client suit ensuite les liens des réponses, sans construire d'URL.

## Profil `prod`

```sh
SPRING_PROFILES_ACTIVE=prod java -jar target/dons.jar
```

Ce profil demande un serveur PostgreSQL et ces variables d'environnement. Il refuse de démarrer si l'une manque.

| Variable | Valeur |
|---|---|
| `DONS_DB_URL` | URL JDBC, par exemple `jdbc:postgresql://localhost:5432/dons` |
| `DONS_DB_USER` | utilisateur propriétaire de la base |
| `DONS_DB_PASSWORD` | son mot de passe |
| `DONS_AUTH_KEY` | clé secrète et aléatoire qui signe le cookie de connexion, 32 caractères au minimum |

## Documents

- Rapport : `docs/report/rapport.adoc`. Dans l'archive, le PDF `rapport.pdf` est déjà construit, à côté du dossier du projet.
- Contrat des ressources (URL, méthodes, types de média, statuts) : `docs/design/resources.yaml`
- Exigences : `docs/spec/requirements.md`

Pour reconstruire le PDF dans `target/report/rapport.pdf` :

```sh
./mvnw verify -Preport
```
