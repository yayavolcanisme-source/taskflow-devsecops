# Rapport de projet DevSecOps — TaskFlow

**Auteur :** Ibrahima  
**Projet :** TaskFlow — mini API de gestion de tâches  
**Dépôt :** https://github.com/yayavolcanisme-source/taskflow-devsecops  
**Image Docker :** https://hub.docker.com/r/ibrahima01/taskflow  
**Date :** 6 décembre 2026

---

## 1. Présentation du projet

TaskFlow est une application Spring Boot minimaliste qui expose une API REST de gestion de tâches en mémoire. Le projet a été réalisé dans la continuité des TP1 à TP4 de DevSecOps :

- versionnement Git et publication sur GitHub ;
- build Maven et tests automatisés ;
- image Docker multi-stage ;
- pipeline CI/CD GitHub Actions ;
- détection de secrets avec Gitleaks ;
- analyse de vulnérabilités de l'image avec Trivy ;
- analyse qualité et sécurité avec SonarCloud ;
- supervision avec Actuator, Prometheus et Grafana.

L'objectif n'est pas de développer une application complexe, mais de mettre en place une **chaîne DevSecOps complète et reproductible** autour d'une application simple.

---

## 2. Objectifs

- Mettre en pratique le cycle de vie DevSecOps : développement, build, test, conteneurisation, publication, supervision.
- Intégrer la sécurité le plus tôt possible dans le pipeline (*shift-left*).
- Automatiser les contrôles de sécurité et de qualité.
- Produire des preuves d'exécution (artifacts, rapports, captures).
- Documenter la démarche et les résultats.

---

## 3. Architecture

```text
Développeur
    │
    ▼
VS Code / Git local
    │  git push
    ▼
GitHub (dépôt public)
    │
    ▼
GitHub Actions
    ├── Gitleaks (secrets)
    ├── Maven build + tests
    ├── SonarCloud (qualité)
    ├── Docker build
    ├── Test du conteneur
    ├── Trivy (CVE image)
    └── Docker Hub (push si main)
            │
            ▼
    Docker Hub : ibrahima01/taskflow
            │
            ▼
    Exécution locale / serveur
            │
            ▼
    Prometheus → Grafana
```

### Choix techniques

| Choix | Justification |
|---|---|
| Spring Boot 3.5.16 | Stack vue en TP, compatible Java 21, Actuator/Micrometer intégrés |
| Java 21 | Version LTS installée sur la machine et utilisée dans la CI |
| Stockage en mémoire | Simplicité volontaire, pas de base de données à maintenir |
| Docker multi-stage | Image finale plus légère, build reproductible |
| Utilisateur non-root | Bonne pratique de sécurité des conteneurs |
| Alpine JRE | Surface d'attaque réduite par rapport à une image JDK complète |
| Tests MockMvc | Vérification rapide des endpoints sans serveur externe |
| JaCoCo | Couverture exploitable par SonarCloud |

---

## 4. TP1 — Socle Git, Maven, Docker et CI de base

### 4.1 Initialisation Git et dépôt GitHub

Commandes utilisées :

```bash
git init
git add .
git commit -m "feat: initial TaskFlow application"
git branch -M main
git remote add origin https://github.com/yayavolcanisme-source/taskflow-devsecops.git
git push -u origin main
```

Le dépôt GitHub est public, ce qui permet d'utiliser gratuitement SonarCloud.

### 4.2 Application Spring Boot

L'application expose :

- `GET /` : informations générales ;
- `GET /tasks` : liste des tâches ;
- `POST /tasks` : création d'une tâche ;
- `PATCH /tasks/{id}/done` : marquage comme terminée ;
- les endpoints Actuator.

### 4.3 Build Maven

```bash
mvn clean verify
```

Résultat attendu : `BUILD SUCCESS`, exécution des tests et génération du JAR dans `target/`.

> 📸 Capture à insérer : terminal avec `BUILD SUCCESS`.

### 4.4 Exécution locale

```bash
java -jar target/taskflow-0.0.1-SNAPSHOT.jar
```

Puis ouvrir http://localhost:8080.

> 📸 Capture à insérer : navigateur sur `http://localhost:8080` et réponse JSON de TaskFlow.

### 4.5 Docker

Construction :

```bash
docker build -t ibrahima01/taskflow:latest .
```

Exécution :

```bash
docker run -p 8080:8080 ibrahima01/taskflow:latest
```

Publication :

```bash
docker login
docker push ibrahima01/taskflow:latest
```

Détails de l'image finale (publiée par la CI) :

- Nom : `ibrahima01/taskflow:latest`
- Taille : 99,6 Mo compressée
- Digest : `sha256:c0b8071425e4270af1d4d83bbf9ebbd5d590fd39d5ffc991ed543d899acfbf0c`

> 📸 Captures à insérer : build Docker, conteneur en cours d'exécution, image visible sur Docker Hub.

### 4.6 Pipeline de base

Le workflow `.github/workflows/ci.yml` est déclenché sur `push` et `pull_request` vers `main`.

Le pipeline complet (TP1 à TP4) est **vert** : run #6, 2 min 45 s.

[Voir le run GitHub Actions](https://github.com/yayavolcanisme-source/taskflow-devsecops/actions/runs/47706097241)

![Pipeline GitHub Actions](captures/pipeline-green.jpeg)

---

## 5. TP2 — Pipeline CI/CD sécurisé avec Gitleaks et Trivy

### 5.1 Gitleaks

Gitleaks analyse le code et l'historique Git à la recherche de secrets : tokens GitHub, clés API, mots de passe, identifiants cloud, etc.

Configuration utilisée :

```yaml
- name: Run Gitleaks scan
  uses: gitleaks/gitleaks-action@v3
  env:
    GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
    GITLEAKS_ENABLE_COMMENTS: 'false'
    GITLEAKS_ENABLE_UPLOAD_ARTIFACT: 'false'
```

Le rapport SARIF est ensuite sauvegardé comme artifact :

```yaml
- name: Upload Gitleaks report
  if: always()
  uses: actions/upload-artifact@v7
  with:
    name: gitleaks-report
    path: results.sarif
```

> 📸 Captures à insérer : artifact `gitleaks-report` et contenu du rapport.

### 5.2 Test avec un faux secret

Un faux token GitHub a été ajouté dans une branche jetable `demo/gitleaks-fake-secret`, dans le fichier `docs/DEMO_SECRET.md`, puis une Pull Request (#1) a été ouverte vers `main`. Le workflow `pull_request` a échoué à l'étape Gitleaks ; toutes les étapes suivantes ont été ignorées. La PR a été fermée et la branche supprimée pour ne pas polluer l'historique de `main`.

Le rapport Gitleaks a détecté :

- règle : `github-pat` ;
- fichier : `docs/DEMO_SECRET.md`, ligne 5 ;
- commit : `71d0b67` ;
- message : `github-pat has detected secret for file docs/DEMO_SECRET.md at commit 71d0b67...`.

[Voir le run en échec](https://github.com/yayavolcanisme-source/taskflow-devsecops/actions/runs/47706699318)

![Gitleaks bloque la PR](captures/gitleaks-failure.jpeg)

Faux secret utilisé (valeur volontairement masquée dans ce rapport) :

```text
Faux token : ghp_***REDACTED***
```

> Remarque : le token complet n'est pas reproduit ici pour ne pas être détecté à nouveau par Gitleaks. Le premier run du pipeline a justement échoué parce que ce rapport contenait le faux token ; l'historique Git a ensuite été nettoyé. C'est une démonstration concrète du fonctionnement de l'outil.

### 5.3 Questions

**Que fait Gitleaks ?**

Gitleaks est un outil SAST spécialisé dans la détection de secrets codés en dur. Il parcourt le code et l'historique Git, applique des règles (patterns de tokens, clés, mots de passe) et signale les correspondances.

**Pourquoi le pipeline a-t-il échoué ?**

Le faux token (format `ghp_` suivi de 36 caractères) correspond au pattern d'un Personal Access Token GitHub. Gitleaks l'a détecté et a retourné un code de sortie non nul, ce qui a fait échouer le job `Run Gitleaks scan`. Les étapes suivantes (tests, Sonar, Docker, Trivy, push) ont alors été ignorées.

**Quels types de problèmes Gitleaks empêche-t-il ?**

- fuite de tokens GitHub, GitLab, Docker Hub ;
- fuite de clés cloud (AWS, Azure, GCP) ;
- fuite de mots de passe et chaînes de connexion ;
- accès non autorisé à des dépôts, registries ou services ;
- compromission de comptes et coûts imprévus.

**Que montre le rapport ?**

Le rapport SARIF indique le fichier, la ligne, la règle déclenchée, la sévérité et des informations sur le commit. Dans la démo, il pointe `docs/DEMO_SECRET.md` ligne 5, règle `github-pat`, commit `71d0b67`. Il permet de localiser rapidement le secret et de documenter l'incident.

**Pourquoi est-il important d'analyser ce rapport ?**

Il fournit une preuve exploitable pour l'audit et permet de vérifier que le secret a bien été retiré. Il aide aussi à identifier les mauvaises pratiques et à prioriser la remédiation.

**Que faire si un secret est détecté ?**

1. Révoquer immédiatement le secret concerné.
2. Le remplacer par un secret GitHub / variable d'environnement.
3. Retirer le secret du code.
4. Si nécessaire, réécrire l'historique Git pour supprimer la fuite.
5. Relancer le pipeline et vérifier que Gitleaks passe.
6. Documenter l'incident.

### 5.4 Trivy

Trivy analyse l'image Docker à la recherche de vulnérabilités connues (CVE) dans les paquets OS et les bibliothèques.

Configuration utilisée :

```yaml
- name: Scan Docker image with Trivy
  uses: aquasecurity/trivy-action@v0.36.0
  with:
    image-ref: ${{ env.DOCKER_IMAGE_NAME }}
    format: 'sarif'
    output: 'trivy-results.sarif'
    exit-code: '1'
    ignore-unfixed: true
    vuln-type: 'os,library'
    severity: 'CRITICAL,HIGH'
```

**Explication des paramètres :**

| Paramètre | Rôle |
|---|---|
| `image-ref` | Image Docker à analyser |
| `format: sarif` | Rapport lisible par GitHub et les outils d'audit |
| `output` | Fichier de sortie |
| `exit-code: 1` | Le pipeline échoue si des vulnérabilités sont trouvées |
| `ignore-unfixed: true` | Ignore les CVE sans correctif disponible |
| `vuln-type: os,library` | Analyse l'OS et les bibliothèques applicatives |
| `severity: CRITICAL,HIGH` | Priorise les vulnérabilités critiques et hautes |
| `limit-severities-for-sarif: true` | Aligne le rapport SARIF sur les sévérités filtrées (sinon SARIF inclut tout) |

### 5.4.1 Résultats et remédiation

Le premier scan a détecté **22 vulnérabilités** : **7 CRITICAL** et **15 HIGH**.

> Le format SARIF inclut par défaut **toutes** les sévérités, même avec `severity: CRITICAL,HIGH`. Un second passage a donc révélé 2 MEDIUM : `CVE-2026-49844` (log4j-api 2.24.3, corrigée en 2.26.1) et `CVE-2026-59281` (spring-web 6.2.19, même contrainte Spring Boot 4, documentée dans `.trivyignore`). `limit-severities-for-sarif: true` aligne désormais le rapport SARIF sur le gate.

| Catégorie | Nombre | Remédiation |
|---|---|---|
| Alpine (openssl, busybox) | 9 | `apk upgrade --no-cache` dans le Dockerfile |
| Tomcat 10.1.55 | 6 | `<tomcat.version>10.1.59</tomcat.version>` |
| Jackson 2.21.4 | 5 | `<jackson-bom.version>2.21.7</jackson-bom.version>` |
| Spring WebMVC 6.2.19 | 2 | risque accepté, documenté dans `.trivyignore` |

Le premier run du pipeline a donc **échoué à l'étape Trivy** (`exit-code: 1`) : le gate de sécurité a joué son rôle.

Les 21 vulnérabilités corrigeables (dont log4j-api en MEDIUM) ont été corrigées. Les CVE Spring restantes sont des risques acceptés :

| CVE | Sévérité | Raison |
|---|---|---|
| CVE-2026-47884 | CRITICAL | RCE via `XsltView` ; TaskFlow n'expose que des endpoints REST JSON, sans XSLT |
| CVE-2026-47890 | CRITICAL | Corruption de flux SSE avec view fragments ; TaskFlow n'utilise pas SSE |
| CVE-2026-59281 | MEDIUM | spring-web 6.2.19 ; même contrainte de montée de version |

Ces CVE ne sont corrigées que dans **Spring Framework 7.0.9**, qui nécessite **Spring Boot 4.x**. Une montée de version majeure est planifiée dans les améliorations possibles. Elles sont donc documentées dans `.trivyignore`, avec justification, plutôt qu'ignorées silencieusement.

Après reconstruction, le scan local de la nouvelle image donne **0 vulnérabilité CRITICAL/HIGH** (hors les 2 CVE Spring critiques explicitement supprimées), et l'étape Trivy du run final de la CI passe :

```text
alpine 3.24.4 : 0
app/app.jar   : 0
```

> 📸 Captures à insérer : scan Trivy initial (échec), scan après remédiation, artifact `trivy-report`.

### 5.5 Test de l'image avant publication

Le pipeline démarre le conteneur et vérifie :

- `GET /actuator/health` ;
- `GET /`.

Cela permet de détecter une image cassée avant de la publier sur Docker Hub.

### 5.6 Publication sur Docker Hub

L'image est publiée uniquement sur un push vers `main`, après réussite des contrôles de sécurité.

```bash
docker pull ibrahima01/taskflow:latest
```

L'image finale a été publiée par la CI :

- Taille : 99,6 Mo compressée
- Digest : `sha256:c0b8071425e4270af1d4d83bbf9ebbd5d590fd39d5ffc991ed543d899acfbf0c`
- Dernière mise à jour : 6 décembre 2026, 21:59 UTC (digest au moment de la rédaction)

> 📸 Captures à insérer : étape Docker push, image sur Docker Hub, `docker pull` local.

---

## 6. TP3 — Analyse qualité avec SonarCloud

### 6.1 Configuration

Le projet SonarCloud est lié au dépôt GitHub public. Les secrets suivants sont configurés dans GitHub :

- `SONAR_TOKEN` ;
- `SONAR_ORGANIZATION` ;
- `SONAR_PROJECT_KEY`.

L'analyse est lancée après le build Maven, avec le rapport de couverture JaCoCo :

```yaml
- name: SonarCloud analysis
  env:
    SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
    SONAR_HOST_URL: https://sonarcloud.io
  run: >
    mvn -B sonar:sonar
    -Dsonar.organization=${{ secrets.SONAR_ORGANIZATION }}
    -Dsonar.projectKey=${{ secrets.SONAR_PROJECT_KEY }}
    -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
```

> Remarque : l'action `SonarSource/sonarqube-scan-action` du TP3 a d'abord été utilisée. L'analyse SonarCloud était bien créée côté serveur, mais le scanner échouait en post-traitement (`exit code 3`), un comportement connu sur les projets Maven. Sonar recommande dans ce cas le plugin Maven officiel ; c'est la solution retenue. L'analyse reste bien celle de SonarCloud.

> 📸 Captures à insérer : tableau de bord SonarCloud, Quality Gate, notes.

### 6.2 Résultats

| Catégorie | Note |
|---|---|
| Security | A (1.0) après correction — C (3.0) lors de la première analyse |
| Reliability | A (1.0) |
| Maintainability | A (1.0) |
| Coverage | 90,6 % global ; 92,9 % des lignes ; 75 % des branches |
| Duplications | 0,0 % |
| Bugs / Vulnérabilités / Code smells | 0 / 0 / 0 après correction |

**Vulnérabilités détectées puis corrigées :**

SonarCloud a signalé 5 vulnérabilités dans `.github/workflows/ci.yml` :

- 3 × **S7637** : actions référencées par tag au lieu d'un SHA complet (`actions/checkout`, `aquasecurity/trivy-action`, `docker/login-action`) ;
- 2 × **S7636** : secrets (`SONAR_ORGANIZATION`, `SONAR_PROJECT_KEY`) interpolés directement dans un bloc `run`.

Corrections appliquées :

- toutes les actions sont désormais épinglées par **SHA complet**, avec un commentaire de version ;
- les secrets Sonar sont passés par `env`, puis référencés comme variables shell (`$SONAR_ORGANIZATION`, `$SONAR_PROJECT_KEY`) dans le bloc `run`.

**Statut final :** Quality Gate **OK** ; couverture importée ; les 5 vulnérabilités du workflow ont été corrigées.

### 6.3 Questions

**Quel est le rôle de SonarQube / SonarCloud dans un pipeline DevSecOps ?**

SonarCloud réalise une analyse statique du code pour détecter les bugs, vulnérabilités, code smells et problèmes de maintenabilité. Il calcule aussi la couverture et la duplication, puis applique une Quality Gate qui peut bloquer la livraison.

**Quelles règles ajouterais-tu à la Quality Gate ?**

- 0 nouvelle vulnérabilité critique ou bloquante ;
- couverture des nouvelles lignes ≥ 80 % ;
- duplication ≤ 3 % ;
- note Reliability = A ;
- note Security = A ;
- 100 % des Security Hotspots revus ;
- dette technique maîtrisée sur le nouveau code.

**Quelle est la différence entre Trivy, Gitleaks et SonarCloud ?**

| Outil | Périmètre | Ce qu'il analyse |
|---|---|---|
| Gitleaks | Secrets | Code + historique Git |
| Trivy | Vulnérabilités | Image Docker : OS et bibliothèques |
| SonarCloud | Qualité / sécurité du code | Code source, bugs, code smells, couverture |

Les trois sont complémentaires : Gitleaks protège les credentials, Trivy protège la chaîne d'approvisionnement du conteneur, SonarCloud protège la qualité et la sécurité du code.

---

## 7. TP4 — Supervision avec Prometheus et Grafana

### 7.1 Actuator et Micrometer

Dépendances ajoutées :

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>

<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
```

Configuration :

```properties
management.endpoints.web.exposure.include=health,info,prometheus
management.endpoint.health.show-details=always
management.endpoint.prometheus.enabled=true
```

Endpoints :

- http://localhost:8080/actuator
- http://localhost:8080/actuator/health
- http://localhost:8080/actuator/prometheus

> 📸 Captures à insérer : `/actuator` et `/actuator/prometheus`.

### 7.2 Prometheus

Fichier `monitoring/prometheus.yml` :

```yaml
global:
  scrape_interval: 5s

scrape_configs:
  - job_name: 'prometheus'
    static_configs:
      - targets: ['localhost:9090']

  - job_name: 'taskflow'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['host.docker.internal:8080']
```

Lancement :

```bash
docker compose -f monitoring/docker-compose.yml up -d
```

La cible `taskflow` est bien vue comme **UP** :

![Cibles Prometheus](captures/prometheus-targets.jpeg)

### 7.3 Grafana

- URL : http://localhost:3001
- Identifiants : utilisateur `admin` — mot de passe défini localement (par défaut `admin`, changé après la première connexion pour des raisons de sécurité)
- Data source : `http://prometheus:9090`
- Dashboard importé : **11378** (Spring Boot)

Métriques observées :

- mémoire JVM ;
- utilisation CPU ;
- requêtes HTTP ;
- threads et classes chargées.

Lors de la capture : uptime d'environ 32 minutes et heap utilisé à 1,6 %.

![Dashboard Grafana 11378](captures/grafana-dashboard.jpeg)

---

## 8. Conclusion

Le projet TaskFlow met en place une chaîne DevSecOps complète autour d'une application volontairement simple :

- code versionné et publié sur GitHub ;
- build et tests automatisés avec Maven ;
- image Docker multi-stage, non-root ;
- pipeline CI/CD avec contrôles de sécurité bloquants ;
- publication automatisée sur Docker Hub ;
- analyse qualité avec SonarCloud ;
- supervision avec Prometheus et Grafana.

La chaîne a été validée par trois incidents contrôlés :

- **Gitleaks** a bloqué une Pull Request contenant un faux token GitHub ;
- **Trivy** a bloqué une image contenant 22 vulnérabilités CRITICAL/HIGH avant remédiation ;
- **SonarCloud** a détecté 5 vulnérabilités dans le workflow GitHub Actions, ensuite corrigées (actions épinglées par SHA, secrets passés par `env`).

Les principaux enseignements :

- la sécurité doit être intégrée dès le début du pipeline ;
- un pipeline doit échouer explicitement en cas de problème ;
- les rapports (SARIF, SonarCloud, Grafana) sont essentiels pour la traçabilité ;
- la simplicité de l'application permet de se concentrer sur la robustesse de la chaîne.

### Améliorations possibles

- ajouter une base de données PostgreSQL ;
- ajouter une authentification ;
- déployer sur Kubernetes ;
- ajouter des tests de charge ;
- utiliser des images Docker distroless ;
- ajouter un SBOM et la signature d'images (Cosign) ;
- migrer vers Spring Boot 4 / Spring Framework 7 pour supprimer les exceptions `.trivyignore`.

---

## 9. Annexes

### 9.1 Secrets GitHub (noms uniquement)

- `DOCKERHUB_USERNAME`
- `DOCKERHUB_TOKEN`
- `SONAR_TOKEN`
- `SONAR_ORGANIZATION`
- `SONAR_PROJECT_KEY`

### 9.2 Commandes utiles

```bash
# Build et tests
mvn clean verify

# Application locale
java -jar target/taskflow-0.0.1-SNAPSHOT.jar

# Docker
docker build -t ibrahima01/taskflow:latest .
docker run -p 8080:8080 ibrahima01/taskflow:latest
docker push ibrahima01/taskflow:latest

# Monitoring
docker compose -f monitoring/docker-compose.yml up -d
docker compose -f monitoring/docker-compose.yml down
```

### 9.3 Checklist des captures

- [ ] Structure du projet dans VS Code
- [ ] `mvn clean verify` → `BUILD SUCCESS`
- [ ] Application sur `http://localhost:8080`
- [ ] `GET /tasks` et `POST /tasks`
- [ ] Build Docker
- [ ] Conteneur Docker en cours d'exécution
- [ ] Image visible sur Docker Hub
- [x] Pipeline GitHub Actions réussi — `docs/captures/pipeline-green.jpeg`
- [ ] Artifact `gitleaks-report`
- [x] Pipeline en échec avec le faux secret — `docs/captures/gitleaks-failure.jpeg`
- [ ] Message d'erreur Gitleaks
- [ ] Artifact `trivy-report`
- [ ] Tableau de bord SonarCloud
- [ ] Quality Gate SonarCloud
- [ ] `/actuator` et `/actuator/prometheus`
- [x] Cible Prometheus `UP` — `docs/captures/prometheus-targets.jpeg`
- [x] Dashboard Grafana 11378 — `docs/captures/grafana-dashboard.jpeg`
- [ ] `docker pull` réussi
