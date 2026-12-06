# TaskFlow — Projet DevSecOps

![CI/CD](https://github.com/yayavolcanisme-source/taskflow-devsecops/actions/workflows/ci.yml/badge.svg)
![Docker Pulls](https://img.shields.io/docker/pulls/ibrahima01/taskflow)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-green)

TaskFlow est une mini API de gestion de tâches, développée avec **Spring Boot**, dans le cadre d'un projet **DevSecOps**. Le projet reprend la logique des TP1 à TP4 : versionnement Git/GitHub, build Maven, image Docker, pipeline CI/CD sécurisé, analyse SonarCloud et supervision Prometheus/Grafana.

L'application est volontairement simple : les tâches sont stockées **en mémoire**, sans base de données. L'objectif principal est la chaîne DevSecOps, pas la complexité métier.

---

## Stack technique

| Composant | Version / outil |
|---|---|
| Langage | Java 21 |
| Framework | Spring Boot 3.5.16 |
| Build | Maven 3.10 |
| Conteneur | Docker, image `eclipse-temurin:21-jre-alpine` |
| CI/CD | GitHub Actions |
| Sécurité | Gitleaks, Trivy |
| Qualité | SonarCloud + JaCoCo |
| Monitoring | Spring Boot Actuator, Micrometer, Prometheus, Grafana |

---

## API

| Méthode | Endpoint | Description | Exemple de réponse |
|---|---|---|---|
| `GET` | `/` | Informations sur l'application | `{"application":"TaskFlow","version":"0.0.1","status":"running"}` |
| `GET` | `/tasks` | Liste des tâches | `[{"id":1,"title":"...","done":false}]` |
| `POST` | `/tasks` | Créer une tâche | `201 Created` + tâche créée |
| `PATCH` | `/tasks/{id}/done` | Marquer une tâche comme terminée | tâche mise à jour |
| `GET` | `/actuator/health` | État de santé | `{"status":"UP"}` |
| `GET` | `/actuator/prometheus` | Métriques Prometheus | métriques JVM/HTTP |

### Exemples

```bash
curl http://localhost:8080/

curl -X POST http://localhost:8080/tasks \
  -H "Content-Type: application/json" \
  -d '{"title":"Préparer la soutenance"}'

curl http://localhost:8080/tasks

curl -X PATCH http://localhost:8080/tasks/1/done
```

> Les données sont perdues à l'arrêt de l'application : c'est volontaire pour rester minimaliste.

---

## Structure du projet

```text
taskflow-devsecops/
├── .github/
│   └── workflows/
│       └── ci.yml
├── docs/
│   └── RAPPORT.md
├── monitoring/
│   ├── docker-compose.yml
│   └── prometheus.yml
├── src/
│   ├── main/
│   │   ├── java/com/example/taskflow/
│   │   │   ├── TaskflowApplication.java
│   │   │   ├── Task.java
│   │   │   ├── TaskService.java
│   │   │   └── TaskController.java
│   │   └── resources/
│   │       └── application.properties
│   └── test/
│       └── java/com/example/taskflow/
│           └── TaskControllerTest.java
├── .dockerignore
├── .gitignore
├── Dockerfile
├── pom.xml
└── README.md
```

---

## Prérequis

- Java 21
- Maven 3.9+
- Docker Desktop
- Git
- Un compte GitHub
- Un compte Docker Hub
- Un compte SonarCloud (gratuit pour les dépôts publics)

---

## Lancer l'application en local

```bash
mvn clean verify
java -jar target/taskflow-0.0.1-SNAPSHOT.jar
```

Ouvrir ensuite :

- Application : http://localhost:8080
- Actuator : http://localhost:8080/actuator
- Santé : http://localhost:8080/actuator/health
- Métriques Prometheus : http://localhost:8080/actuator/prometheus

---

## Tests

```bash
mvn test
```

Le projet contient des tests MockMvc pour :

- l'endpoint d'accueil ;
- la création d'une tâche ;
- la liste des tâches ;
- le passage d'une tâche à `done` ;
- le rejet d'un titre vide ;
- le retour `404` pour une tâche inconnue.

Le rapport de couverture JaCoCo est généré dans `target/site/jacoco/index.html`.

---

## Docker

### Construire l'image

```bash
docker build -t ibrahima01/taskflow:latest .
```

### Lancer le conteneur

```bash
docker run -p 8080:8080 ibrahima01/taskflow:latest
```

L'image est basée sur `eclipse-temurin:21-jre-alpine` et s'exécute avec un utilisateur non-root (`spring`).

### Publier sur Docker Hub

```bash
docker login
docker push ibrahima01/taskflow:latest
```

Vérification :

```bash
docker run --pull always -p 8080:8080 ibrahima01/taskflow:latest
```

Image publique : https://hub.docker.com/r/ibrahima01/taskflow

---

## Pipeline CI/CD

Le workflow est défini dans `.github/workflows/ci.yml` et se déclenche sur :

- `push` vers `main` ;
- `pull_request` vers `main`.

### Étapes

| # | Étape | Rôle |
|---|---|---|
| 1 | Checkout | Récupérer le code et tout l'historique Git |
| 2 | Gitleaks | Détecter les secrets dans le code et l'historique |
| 3 | Upload Gitleaks | Sauvegarder `results.sarif` comme artifact |
| 4 | JDK 21 | Installer Java 21 |
| 5 | Maven | Compiler, tester et générer JaCoCo |
| 6 | Verify JaCoCo | Vérifier la présence du rapport de couverture |
| 7 | SonarCloud | Analyse qualité et sécurité du code |
| 8 | Docker build | Construire l'image |
| 9 | Docker test | Démarrer le conteneur et vérifier `/actuator/health` |
| 10 | Trivy | Scanner l'image (CRITICAL/HIGH, bloquant) |
| 11 | Upload Trivy | Sauvegarder `trivy-results.sarif` |
| 12 | Docker login | Connexion à Docker Hub (main uniquement) |
| 13 | Docker push | Publier l'image (main uniquement) |
| 14 | Cleanup | Supprimer le conteneur de test |

> Toutes les actions GitHub sont épinglées par **SHA complet** (bonne pratique de sécurité, corrigée après analyse SonarCloud).

### Secrets GitHub à configurer

Dans **Settings → Secrets and variables → Actions** :

| Secret | Valeur |
|---|---|
| `DOCKERHUB_USERNAME` | `ibrahima01` |
| `DOCKERHUB_TOKEN` | Token Docker Hub avec droits **Read & Write** |
| `SONAR_TOKEN` | Token généré depuis SonarCloud |
| `SONAR_ORGANIZATION` | Clé de l'organisation SonarCloud |
| `SONAR_PROJECT_KEY` | Clé du projet SonarCloud |

> Ne jamais committer ces valeurs. Gitleaks est justement là pour détecter ce type de fuite.

---

## Outils de sécurité

| Outil | Cible | Ce qu'il détecte |
|---|---|---|
| **Gitleaks** | Code source + historique Git | Secrets : tokens, clés API, mots de passe |
| **Trivy** | Image Docker | Vulnérabilités CVE dans l'OS et les bibliothèques |
| **SonarCloud** | Code source | Bugs, vulnérabilités, code smells, dette technique, couverture |

Le pipeline est **bloquant** : si Gitleaks ou Trivy détecte un problème, le job échoue et l'image n'est pas publiée.

> Deux CVE Spring Framework sont documentées dans `.trivyignore` : elles concernent XSLT et SSE, non utilisés par TaskFlow, et leur correctif impose Spring Boot 4. Voir [`docs/RAPPORT.md`](docs/RAPPORT.md) pour la justification.

---

## Monitoring

### 1. Lancer l'application

```bash
java -jar target/taskflow-0.0.1-SNAPSHOT.jar
```

### 2. Lancer Prometheus et Grafana

```bash
docker compose -f monitoring/docker-compose.yml up -d
```

### 3. Accéder aux interfaces

- Prometheus : http://localhost:9090
- Cibles Prometheus : http://localhost:9090/targets
- Grafana : http://localhost:3001

Utilisateur Grafana : `admin`. Le mot de passe est celui défini à la première connexion (par défaut `admin`, à changer). Le nom d'utilisateur reste `admin` après le changement de mot de passe.

### 4. Configurer Grafana

1. **Connections → Data Sources → Prometheus**
2. URL : `http://prometheus:9090`
3. **Save & Test**
4. **Dashboards → New → Import**
5. Importer le dashboard **11378** (Spring Boot)
6. Sélectionner la source Prometheus

### 5. Générer du trafic

```powershell
1..50 | ForEach-Object {
  Invoke-RestMethod -Uri "http://localhost:8080/tasks"
}
```

Les métriques JVM, CPU et HTTP apparaissent dans Grafana.

---

## Rapport

Le rapport détaillé, avec les questions des TP et la checklist des captures, est disponible dans [`docs/RAPPORT.md`](docs/RAPPORT.md).

---

## Auteur

**Ibrahima** — Projet DevSecOps 2026.
