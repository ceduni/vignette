# Import Glottolog

Ce document explique comment le catalogue de langues de l'application est rempli et tenu à jour à
partir de [Glottolog](https://glottolog.org) : qui fait quoi, comment le worker décide s'il y a du
travail, ce qui se passe pendant un import, et comment le lancer ou le tester en local.

## 1. Vue d'ensemble

L'import est fait par un **worker Python** (`backend/scripts/glottolog_worker/`) qui écrit
directement dans PostgreSQL. Java ne télécharge rien et n'importe rien : il gère seulement les
réglages de l'admin et dépose les demandes en base. Les deux communiquent **uniquement par la
base de données**.

```
Admin (dashboard)
   │  PUT  /api/admin/glottolog/settings         → glottolog_admin_settings
   │  POST /api/admin/glottolog/update/request   → glottolog_update_request (PENDING)
   ▼
Java (Spring)  ── écrit en base ──►  trigger PostgreSQL  ── NOTIFY glottolog_wake ──┐
                                                                                    ▼
                                                              Worker Python (glottolog_worker)
                                                                 │ 1. empreinte Zenodo
                                                                 │ 2. téléchargement + transformation
                                                                 │ 3. validation
                                                                 │ 4. import (upsert) dans `language`
                                                                 ▼
                                    glottolog_pipeline_state · glottolog_update_history · glottolog_notification
                                                                 │
Java relit ces tables pour le dashboard (historique, statut, emails envoyés) ◄─────┘
```

| Composant | Rôle |
|-----------|------|
| `GlottologAdminService.java` | Réglages admin (auto-update, fréquence en jours, email de notification), dépôt des demandes manuelles, lecture de l'historique et des notifications. |
| `GlottologPythonBootstrapService.java` | Au démarrage de Java, si la table `language` est vide et que l'import de démarrage est activé, lance `python3 -m glottolog_worker --bootstrap` (voir §6). |
| `glottolog_worker/worker.py` | Boucle principale : décide s'il y a du travail, prend le verrou, lance le pipeline, gère les erreurs et les relances. |
| `glottolog_worker/pipeline.py` | Les étapes d'un import : empreinte Zenodo, téléchargement, transformation, validation, écriture en base. |
| `glottolog_worker/db.py` | Tout le SQL du worker (état, verrou, demandes, historique, upsert des langues). |
| `glottolog_worker/notify.py` | Email envoyé à l'admin après chaque exécution. |
| `scripts/download_glottolog_languoid.py` | Fonctions réutilisées par le pipeline : API Zenodo, téléchargement, lecture du CLDF, normalisation des noms, sélection des langues. |

## 2. Les tables

| Table | Écrite par | Contenu |
|-------|-----------|---------|
| `glottolog_admin_settings` (ligne `id = 1`) | Java | `auto_update_enabled`, `frequency_days`, `notification_email`. |
| `glottolog_update_request` | Java (création), worker (suivi) | Une ligne par clic sur **Update** : `PENDING` → `CLAIMED` → `RUNNING` → `SUCCEEDED` / `FAILED`. |
| `glottolog_pipeline_state` (ligne `id = 1`) | Worker | État courant : statut, `next_run_at`, `last_imported_checksum`, nombre d'essais, `next_retry_at`, verrou. |
| `glottolog_update_history` | Worker | Une ligne par exécution : déclencheur, durée, lignes lues/retenues, insertions, erreur éventuelle. |
| `glottolog_notification` | Worker | Une ligne par email envoyé (ou échoué). |
| `language` | Worker | Le catalogue lui-même. |

Un trigger (migration `V2`) envoie `NOTIFY glottolog_wake` quand une demande passe à `PENDING`
(`manual_request`) ou quand les réglages changent (`config_changed`). C'est ce qui réveille le worker
immédiatement.

## 3. Quand le worker travaille-t-il ?

Le worker **ne vérifie pas en boucle** toutes les 30 secondes. Il calcule combien de temps dormir,
puis se réveille sur le premier de ces événements :

- un `NOTIFY glottolog_wake` (demande manuelle ou réglages modifiés) ;
- `next_run_at` atteint (mise à jour automatique) ;
- `next_retry_at` atteint (relance après une erreur) ;
- le contrôle de secours, toutes les **6 h** par défaut (`GLOTTOLOG_SAFETY_CHECK_SECONDS`), au cas où
  un `NOTIFY` aurait été perdu ;
- son propre redémarrage : tout ce qui est déjà dû est exécuté tout de suite.

À chaque réveil, il choisit le travail dans cet ordre de priorité :

1. **Manuel** : une demande `PENDING`, ou une demande bloquée dont le worker ne donne plus de
   nouvelles depuis 5 min (`GLOTTOLOG_REQUEST_STALE_SECONDS`).
2. **Relance** : une exécution précédente a échoué et `next_retry_at` est passé.
3. **Automatique** : l'auto-update est activé et `next_run_at` est passé.

Quand l'admin change la fréquence, le worker le voit (via `config_changed`) et recalcule
`next_run_at = maintenant + frequency_days`. Après chaque exécution réussie, `next_run_at` est
repoussé de `frequency_days`.

### Un seul import à la fois

Avant de travailler, le worker prend un **verrou** dans `glottolog_pipeline_state` (`lock_owner`,
`lock_expires_at`, 10 min par défaut). Pendant l'import, il le renouvelle toutes les 30 s
(heartbeat). Si un worker plante, le verrou expire et un autre peut reprendre. Deux workers branchés
sur la même base ne lancent donc jamais deux imports en même temps.

## 4. Le déroulement d'un import

Le statut courant (`current_status`) est mis à jour à chaque étape, ce qui permet de suivre
l'avancement depuis le dashboard.

| Étape | Statut | Ce qui se passe |
|-------|--------|-----------------|
| 1 | `CHECKING_REMOTE` | Lecture de la fiche Zenodo de la version demandée (`GLOTTOLOG_VERSION`, défaut `5.3`) : quelques Ko de JSON, pas le zip. On y lit le checksum MD5 du zip CLDF. |
| 2 | `NO_CHANGE` *(fin)* | Si ce checksum est égal à `last_imported_checksum` : la release n'a pas changé, **rien n'est téléchargé ni écrit**. |
| 3 | `DOWNLOADING` | Téléchargement du zip CLDF (~200 Mo) dans `backend/data/glottolog-cache/`, sauf s'il y est déjà, puis décompression. |
| 4 | `TRANSFORMING` | Lecture des CSV CLDF, construction d'une ligne par languoid, normalisation des noms (§5.1), sélection des langues à garder (§5.2). |
| 5 | `VALIDATING` | La sélection ne doit pas être vide, et chaque ligne doit avoir `id`, `name` et `level`. Sinon l'import s'arrête **avant** d'écrire en base. |
| 6 | `IMPORTING` | Upsert par lots de 500 dans `language`, **dans une seule transaction**. Les langues absentes de la nouvelle sélection ne sont pas supprimées : elles passent à `present_in_latest_glottolog = false`. |
| 7 | `COMPLETED` *(fin)* | `last_imported_checksum` prend la valeur du checksum Zenodo, la ligne d'historique est complétée, et l'admin reçoit un email s'il en a configuré un. |

Pourquoi c'est rapide quand rien n'a changé : la comparaison porte sur **deux courtes chaînes** (le
checksum publié par Zenodo et celui du dernier import réussi, gardé en base). Zenodo a déjà calculé
l'empreinte du zip, le worker n'a qu'à la lire.

À l'étape 4, le worker écrit aussi `backend/data/glottolog/languoid.csv` et son fichier
`.zenodo.fingerprint`. Ces deux fichiers servent seulement au débogage : la décision « importer ou
pas » ne dépend que de la base.

## 5. Ce qui est importé

### 5.1 Normalisation des noms

Glottolog écrit certains caractères en ASCII. Ils sont remplacés par les bons caractères Unicode
(`normalize_language_name`) :

- **clics khoïsan** : `//` → `ǁ` (ex. `//Xegwi` → `ǁXegwi`), `/` → `ǀ`, `=/` → `ǂ`, `!` → `ǃ` ;
- **coup de glotte** : l'apostrophe `'` devient le saltillo `ꞌ` (ex. `'Are'are` → `ꞌAreꞌare`), sans
  toucher aux possessifs anglais (`Bird's`) ni aux élisions françaises (`d'Ivoire`).

### 5.2 Sélection

Tout Glottolog n'est pas importé (`select_for_import`). On garde :

- les **langues et dialectes rattachés à au moins un pays** ;
- **toutes leurs familles ancêtres** (en remontant `family_id` et `parent_id`), pour pouvoir les
  regrouper sur la carte et dans le catalogue.

Le reste (dialectes sans pays, familles sans aucune langue retenue…) est ignoré.

## 6. Les trois façons de déclencher un import

| Déclencheur | Comment | `trigger_type` |
|-------------|---------|----------------|
| **Manuel** | Admin → Glottolog → **Update**. Java crée une demande `PENDING`, le trigger réveille le worker. | `MANUAL` |
| **Automatique** | Admin → **Schedule** : activer l'auto-update et choisir une fréquence en jours. | `AUTO` |
| **Démarrage** | Java démarre sur une base sans aucune langue, avec `APP_GLOTTOLOG_BOOTSTRAP_IMPORT` à `true` (valeur par défaut en profil `dev`, `false` en `prod`). Java lance `python3 -m glottolog_worker --bootstrap` et attend jusqu'à 45 min. | `AUTO` (par `system:startup-bootstrap`) |

## 7. Erreurs et relances

Chaque étape a son propre statut d'échec : `FAILED_FETCH` (Zenodo ou téléchargement),
`FAILED_TRANSFORM`, `FAILED_VALIDATION`, `FAILED_IMPORT`. En cas d'échec :

- l'import en base est annulé (rollback) : le catalogue reste dans son état précédent ;
- l'historique et la demande éventuelle passent à `FAILED`, avec le message d'erreur ;
- une **relance** est planifiée avec un délai qui double à chaque essai : 1 min, 2 min, 4 min…,
  plafonné à 1 h (`GLOTTOLOG_RETRY_BASE_SECONDS`, `GLOTTOLOG_RETRY_MAX_SECONDS`) ;
- l'admin reçoit un email si une adresse est configurée.

Le compteur d'essais revient à 0 au premier succès.

## 8. Emails de notification

Après chaque exécution, le worker écrit à l'adresse saisie dans Admin → Schedule →
**Notification email**. L'envoi passe :

- par **Gmail** si `GLOTTOLOG_SMTP_USER` et `GLOTTOLOG_SMTP_PASSWORD` (un mot de passe
  d'application Google) sont définis dans `backend/scripts/glottolog_worker/.env` ;
- sinon par un serveur SMTP local sur `127.0.0.1:1025` (`python3 run_mail_catcher.py` depuis
  `backend/scripts/` enregistre les emails dans `backend/data/glottolog/mail-catcher/`).

Un email qui n'a pas pu partir est gardé dans `backend/data/glottolog/outbox/`. Chaque tentative est
tracée dans `glottolog_notification`.

## 9. Lancer et tester en local

Depuis `backend/` :

```bash
pip3 install -r scripts/glottolog_worker/requirements.txt
cp scripts/glottolog_worker/.env.example scripts/glottolog_worker/.env   # emails, optionnel
cd scripts
python3 -m glottolog_worker              # boucle normale (Ctrl+C pour arrêter)
python3 -m glottolog_worker --once       # un seul cycle, puis s'arrête
python3 -m glottolog_worker --bootstrap  # force un import complet
```

Le worker se connecte avec `DATABASE_URL`, ou à défaut `PGHOST` / `PGPORT` / `PGDATABASE` / `PGUSER` /
`PGPASSWORD` (par défaut : la base locale `vignette`). Java doit avoir démarré au moins une fois pour
que la ligne `glottolog_admin_settings` existe.

Pour tester sans attendre :

| Besoin | Commande (depuis `backend/scripts/`, worker lancé à côté) |
|--------|----------------------------------------------------------|
| Déclencher l'auto-update maintenant | `python3 -m glottolog_worker.force_auto --due-now` |
| …dans 15 s | `python3 -m glottolog_worker.force_auto --due-in 15` |
| Forcer un vrai téléchargement + import | `python3 -m glottolog_worker.force_auto --due-now --simulate-change` |
| Tester l'envoi d'email | `python3 -m glottolog_worker.send_test_email --to toi@example.com` |
| Tests unitaires du worker | `python3 -m unittest glottolog_worker.test_validate glottolog_worker.test_wait` |

`--simulate-change` modifie `last_imported_checksum`, ce qui oblige le prochain cycle à tout refaire.
C'est aussi la marche à suivre après une modification de la normalisation ou de la sélection : comme
la release Zenodo n'a pas changé, le worker répondrait sinon `NO_CHANGE`.

## 10. Réglages du worker

Toutes ces variables sont facultatives. Elles se mettent dans l'environnement ou dans
`backend/scripts/glottolog_worker/.env`.

| Variable | Défaut | Rôle |
|----------|--------|------|
| `DATABASE_URL` | — | Connexion PostgreSQL (prioritaire sur les `PG*`). Pour Supabase : le *session pooler*, port 5432 (le *transaction pooler* casse `LISTEN/NOTIFY`). |
| `GLOTTOLOG_VERSION` | `5.3` | Version de Glottolog à importer. |
| `GLOTTOLOG_SAFETY_CHECK_SECONDS` | `21600` (6 h) | Réveil de secours. |
| `GLOTTOLOG_LOCK_TTL_SECONDS` | `600` | Durée de vie du verrou sans heartbeat. |
| `GLOTTOLOG_HEARTBEAT_INTERVAL_SECONDS` | `30` | Fréquence de renouvellement du verrou. |
| `GLOTTOLOG_REQUEST_STALE_SECONDS` | `300` | Délai après lequel une demande abandonnée est reprise. |
| `GLOTTOLOG_RETRY_BASE_SECONDS` / `GLOTTOLOG_RETRY_MAX_SECONDS` | `60` / `3600` | Délai de la première relance / délai maximum. |
| `GLOTTOLOG_CACHE_DIR` / `GLOTTOLOG_DATA_DIR` | `data/glottolog-cache` / `data/glottolog` | Dossiers du zip et du CSV (relatifs à `backend/`). |
| `GLOTTOLOG_SMTP_*` | — | Envoi des emails (voir §8 et `.env.example`). |

## 11. Fichiers de référence

| Fichier | Rôle |
|---------|------|
| `backend/scripts/glottolog_worker/worker.py` | Boucle, choix du travail, verrou, relances. |
| `backend/scripts/glottolog_worker/pipeline.py` | Étapes de l'import. |
| `backend/scripts/glottolog_worker/db.py` | Accès PostgreSQL. |
| `backend/scripts/glottolog_worker/config.py` | Lecture des réglages et des `.env`. |
| `backend/scripts/glottolog_worker/notify.py` | Emails à l'admin. |
| `backend/scripts/download_glottolog_languoid.py` | Zenodo, CLDF, normalisation, sélection. |
| `backend/src/main/java/org/titiplex/service/GlottologAdminService.java` | Réglages, demandes, historique côté Java. |
| `backend/src/main/java/org/titiplex/service/GlottologPythonBootstrapService.java` | Import au démarrage. |
| `backend/src/main/resources/db/migration/V2__indexes_and_glottolog_wake_trigger.sql` | Trigger `glottolog_wake`. |
