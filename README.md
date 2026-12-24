# TheVault

**Application mobile Kotlin Multiplatform, backend Go et back-office web pour gérer une collection de jeux vidéo, consoles et accessoires.**

## Structure du monorepo

| Dossier | Contenu |
|---|---|
| `androidApp/` | Point d'entrée Android (Activity, manifeste, icônes) |
| `composeApp/`, `shared/` | UI Compose et logique partagées (bibliothèques Kotlin Multiplatform) |
| `backend/` | API Go (PostgreSQL, scraping eBay, IGDB) — ex-TheVaultBO |
| `web/` | Back-office web React + Vite, servi par le backend en production |
| `design/stitch/` | Maquettes Stitch exportées |
| `docs/`, `scripts/` | Documentation et scripts d'import |

```bash
./gradlew :androidApp:assembleDebug   # app mobile (Android Studio : configuration « androidApp »)
task dev                  # backend (Air) + web (Vite)
task test                 # tests Go
task docker:release       # image Docker backend + web
```

L'app mobile lit la clé API du backend dans `local.properties` (non versionné) :

```properties
thevault.api.key=<API_KEY du backend>
# optionnel, par défaut https://thevault.bananaops.cloud/api/v1
thevault.api.baseUrl=http://10.0.2.2:8080/api/v1
```

### Version pour le Play Store

Le bundle est signé avec la clé d'envoi décrite par ces variables d'environnement (sans elles, il est produit non signé). La clé et ses mots de passe ne se versionnent jamais ; garde-en une copie hors du dépôt.

```bash
export ANDROID_KEYSTORE=/chemin/vers/upload.keystore ANDROID_KEY_ALIAS=upload
export ANDROID_KEYSTORE_PASSWORD=… ANDROID_KEY_PASSWORD=…
VERSION_NAME=1.0.0 ./gradlew :androidApp:bundleRelease   # androidApp/build/outputs/bundle/release/
```

## Back-office (admin)

Le back-office est dans l'app web, section **Back-office** de la sidebar (visible uniquement des admins) :

- **Données** (`/admin/data`) : catalogue partagé avec détection des problèmes (doublons, sans plateforme, sans jaquette, sans IGDB, sans prix), édition des jeux / consoles / accessoires, fusion des doublons, suppression, relance IGDB ou du prix d'un objet.
- **Synchronisations** (`/admin/sync`) : journal des envois de l'app mobile et du web, des corrections admin, et tâches eBay / IGDB.

Le rôle admin est porté par le compte utilisateur : listez les e-mails dans `ADMIN_EMAILS` (séparés par des virgules) côté backend, puis connectez-vous normalement. Les corrections sont durables : un objet corrigé n'est plus écrasé par les synchros, un objet fusionné est redirigé vers celui conservé, et un objet supprimé est refusé (HTTP 410) s'il revient d'une synchro.

## Sécurité

Variables d'environnement du backend (voir `.env.example`) :

| Variable | Rôle |
|---|---|
| `JWT_SECRET` | **Obligatoire**, ≥ 32 caractères (`openssl rand -hex 32`). Le serveur refuse de démarrer sinon. |
| `API_KEY` | Clé de l'app mobile, ≥ 16 caractères. Vide = synchro mobile désactivée. |
| `ADMIN_EMAILS` | Comptes ayant accès au back-office. |
| `TRUST_PROXY` | `true` uniquement si l'app n'est joignable que via le reverse proxy (Traefik) : active `X-Forwarded-For` pour la limitation de débit. |
| `CORS_ORIGINS` | Origines navigateur supplémentaires autorisées. Vide = même origine uniquement. |

Protections en place : en-têtes de sécurité (CSP, HSTS derrière HTTPS, nosniff, frame-ancestors), limitation de débit (connexion, recherche IGDB, écritures catalogue), taille maximale des requêtes, timeouts HTTP, validation des entrées et des URLs de jaquettes, type d'image détecté à l'upload, conteneur non-root. La CI exécute `govulncheck`, `gosec` et `npm audit`.

La clé `API_KEY` est embarquée dans l'APK et peut en être extraite : elle ne donne accès qu'à l'ajout au catalogue partagé et à la recherche IGDB, protégés par la limitation de débit et le back-office (correction, suppression définitive).

## Documentation Agent

Ce projet utilise des fichiers de configuration agent pour guider le développement assisté par IA :

- `.agent/AGENTS.md` — Contexte général, architecture, stack technique, règles de code
- `.agent/workflows/new_feature.md` — Implémenter une nouvelle feature (`/new_feature`)
- `.agent/workflows/init_project.md` — Initialiser le projet KMP (`/init_project`)
- `.agent/workflows/add_dependency.md` — Ajouter une dépendance KMP (`/add_dependency`)
- `.agent/workflows/check_quality.md` — Vérifier la qualité du code (`/check_quality`)

## Stack Technique

| Couche | Technologie |
|---|---|
| UI | Compose Multiplatform |
| Navigation | Decompose |
| DI | Koin |
| Async | Coroutines + Flow |
| BDD Locale | SQLDelight |
| Réseau | Ktor |
| Images | Coil 3 |
| Sérialisation | kotlinx.serialization |
| Date/Heure | kotlinx-datetime |
| Tests | kotlin.test, Turbine, MockK |
| Qualité | Detekt, Ktlint, Kover |

## Architecture

Le projet suit la **Clean Architecture** :

```
Domain → Data → Presentation
```

- **Domain** : Entities, UseCases, interfaces Repository (pur Kotlin)
- **Data** : RepositoryImpl, DataSources, DTOs, Mappers
- **Presentation** : ViewModels, UiState, UiEvent, Composables

## Design

Le design de l'application est défini dans **Stitch** (Google). Toujours consulter le MCP Stitch avant d'implémenter un écran.

## Qualité de code

- Ktlint pour le formatage
- Detekt pour l'analyse statique (config dans `config/detekt/detekt.yml`)
- Kover pour la couverture de tests (cible ≥ 80% sur domain + data)
- Conventional Commits pour les messages de commit

## Plateformes cibles

- **Android** : minSdk 24
- **iOS** : iOS 16+
