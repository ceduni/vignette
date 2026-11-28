# Modèle de données de l'API (DTO)

Ce document décrit les objets JSON échangés entre le frontend Vue et l'API Spring : ce que chaque DTO contient, et comment les DTO se relient entre eux. Il s'adresse aux personnes qui reprennent le projet et doivent ajouter un endpoint, modifier un écran ou comprendre une réponse de l'API.

Les DTO sont dans [`src/main/java/org/titiplex/api/dto/`](../src/main/java/org/titiplex/api/dto/). Le détail de chaque champ (description, exemple, valeurs possibles) est dans les annotations `@Schema`, visibles dans Swagger (`/api/docs`) et dans la documentation publiée de l'API. Ce document donne la vue d'ensemble que Swagger ne montre pas.

## Conventions

- Tous les DTO sont des `record` Java. Les entités JPA ne sont jamais renvoyées directement.
- `*Request` / `*RequestBody` : corps JSON envoyé par le client.
- `*Dto` / `*RowDto` / `*Response` : JSON renvoyé par l'API. Un `*RowDto` est une version allégée, prévue pour les listes.
- Les DTO ne s'imbriquent presque jamais : ils se référencent **par identifiant** (`scenarioId`, `languageId`, `thumbnailId`…). Le frontend charge les objets liés par des appels séparés, par exemple `GET /api/scenarios/{id}` puis `GET /api/scenarios/{id}/thumbnails`. La seule exception est `ScenarioDto.location`, qui embarque un `ScenarioLocationDto`.
- Plusieurs statuts sont transmis comme `String` alors qu'ils correspondent à un enum côté serveur (`role`, `status`, `visibilityStatus`…). Les valeurs possibles sont listées dans la description `@Schema` du champ.
- Toute erreur renvoie un `ApiError` (`timestamp`, `status`, `error`, `message`, `path`).

## Vue d'ensemble

Le diagramme ci-dessous montre seulement les liens entre les DTO de réponse. Les flèches pleines suivent un identifiant ou une route imbriquée (par exemple `/api/scenarios/{id}/thumbnails`) ; la flèche en losange indique un objet embarqué.

```mermaid
classDiagram
    direction LR
    ScenarioDto "*" --> "1" LanguageDto : languageId
    ScenarioDto *-- "0..1" ScenarioLocationDto : location
    ScenarioDto "*" --> "0..1" ScenarioDto : parentScenarioId (copie)
    ScenarioDto "1" --> "*" ThumbnailRowDto : /thumbnails
    ScenarioDto "1" --> "*" ScenarioBackgroundAudioDto : /background-audios
    ScenarioDto "1" --> "*" ScenarioHistoryEntryDto : /history
    ScenarioDto "1" --> "*" ScenarioCollaboratorDto : /collaborators
    ScenarioDto "1" --> "*" ScenarioInviteLinkDto : /invite-links
    ScenarioDto "1" --> "1" ScenarioInteractionStatusDto : /interactions
    ThumbnailRowDto "1" --> "*" AudioRowDto : /audios
    ThumbnailRowDto "1" --> "0..1" VignetteDto : /vignette
    LanguageDto "1" --> "0..1" LanguagePreviewAudioDto : /preview-audio
    DiscussionMessageDto "*" --> "1" ScenarioDto : targetType = SCENARIO
    DiscussionMessageDto "*" --> "1" AudioRowDto : targetType = AUDIO
    DiscussionMessageDto "*" --> "1" LanguageDto : targetType = LANGUAGE
    DiscussionMessageDto "*" --> "0..1" DiscussionMessageDto : parentMessageId
    AccreditationRequestDto ..> ScenarioDto : targetId
    CommunityAccreditationDto ..> LanguageDto : targetId
    GlottologUpdateRequestDto "*" --> "0..1" GlottologUpdateHistoryRowDto : historyId
    GlottologNotificationRowDto "*" --> "0..1" GlottologUpdateHistoryRowDto : historyId
```

Les flèches en pointillés indiquent une cible variable : `targetId` désigne un scénario, une langue ou une famille selon `scopeType`.

## Scénarios et contenu

Un scénario contient des scènes (`ThumbnailRowDto`), chaque scène contient des prises audio (`AudioRowDto`), et le scénario peut avoir des ambiances (`ScenarioBackgroundAudioDto`). Une scène dessinée avec le Vignette Maker a en plus un `VignetteDto` qui contient le dessin modifiable. `VignetteSceneDto` est différent : c'est un dessin rangé dans la bibliothèque personnelle de l'utilisateur, rattaché à aucun scénario.

```mermaid
classDiagram
    direction TB
    class ScenarioDto {
        Long id
        String title
        String description
        String languageId
        String authorUsername
        Instant createdAt
        String visibilityStatus
        Instant publishedAt
        String storyboardLayoutMode
        String storyboardPreset
        Integer storyboardColumns
        List~String~ tags
        Long parentScenarioId
        String reviewStatus
        String reviewedByUsername
        Instant reviewedAt
        String reviewComment
        boolean canEdit
        ScenarioLocationDto location
    }
    class ScenarioLocationDto {
        String name
        Double latitude
        Double longitude
    }
    class ThumbnailRowDto {
        Long id
        String title
        Integer idx
        Integer gridColumn
        Integer gridRow
        Integer gridColumnSpan
        Integer gridRowSpan
        Integer imageWidth
        Integer imageHeight
        boolean vignette
    }
    class VignetteDto {
        Long thumbnailId
        Long scenarioId
        String title
        Integer idx
        String sceneJson
    }
    class AudioRowDto {
        Long id
        String title
        Integer idx
        String mime
        Double markerX
        Double markerY
        String markerLabel
        String transcription
        String gloss
        String freeTranslation
    }
    class ScenarioBackgroundAudioDto {
        Long id
        String title
        Integer idx
        String mime
        String contentUrl
        String sourceLabel
        String sourceUrl
        boolean active
        Integer volume
        Boolean loop
    }
    class ScenarioHistoryEntryDto {
        Long id
        String actorUsername
        String action
        String summary
        Instant createdAt
    }
    class VignetteSceneDto {
        Long id
        String name
        String sceneJson
        Instant createdAt
        Instant updatedAt
    }
    class ScenarioTagSuggestionDto {
        Long id
        String name
        String normalizedName
    }
    ScenarioDto *-- ScenarioLocationDto
    ScenarioDto "1" --> "*" ThumbnailRowDto
    ScenarioDto "1" --> "*" ScenarioBackgroundAudioDto
    ScenarioDto "1" --> "*" ScenarioHistoryEntryDto
    ThumbnailRowDto "1" --> "*" AudioRowDto
    ThumbnailRowDto "1" --> "0..1" VignetteDto : si vignette = true
```

Le contenu binaire (images, fichiers audio) ne passe jamais dans un DTO. Il est servi par des routes dédiées comme `GET /api/thumbnails/{id}/content` ou `GET /api/audios/{id}/content` (`ScenarioBackgroundAudioDto.contentUrl` contient directement cette URL).

## Collaboration et interactions

```mermaid
classDiagram
    direction LR
    class ScenarioCollaboratorDto {
        Long id
        Long scenarioId
        String scenarioTitle
        Long userId
        String username
        String displayName
        String role
        String status
        String invitedByUsername
        Instant invitedAt
        Instant respondedAt
        Instant expiresAt
    }
    class ScenarioInviteLinkDto {
        Long id
        Long scenarioId
        String token
        String role
        String createdByUsername
        Instant createdAt
        Instant expiresAt
        boolean active
        Integer maxUses
        int useCount
    }
    class ScenarioInteractionStatusDto {
        boolean liked
        boolean bookmarked
        long likeCount
    }
    class MyScenarioInteractionsDto {
        List~Long~ likedScenarioIds
        List~Long~ bookmarkedScenarioIds
    }
    class UserSearchResultDto {
        Long id
        String username
        String displayName
    }
    ScenarioInviteLinkDto ..> ScenarioCollaboratorDto : rejoindre via le lien crée
    UserSearchResultDto ..> ScenarioCollaboratorDto : choisi pour une invitation
```

- `role` vaut `OWNER`, `EDITOR` ou `VIEWER`. Un lien d'invitation ne peut pas donner `OWNER`.
- `status` vaut `PENDING`, `ACCEPTED`, `DECLINED` ou `EXPIRED`. Une invitation ou un lien expire 7 jours après sa création.
- `ScenarioInteractionStatusDto` est renvoyé par chaque route like/bookmark d'un scénario. `MyScenarioInteractionsDto` donne en une fois tous les scénarios aimés ou mis en favori, pour initialiser l'état du frontend.

## Communauté

```mermaid
classDiagram
    direction LR
    class DiscussionMessageDto {
        Long id
        DiscussionTargetType targetType
        String targetId
        Long parentMessageId
        Long authorId
        String authorUsername
        ContributionType contributionType
        String content
        Instant createdAt
    }
    class AccreditationRequestDto {
        Long id
        Long requestedByUserId
        String requestedByUsername
        AccreditationPermissionType permissionType
        AccreditationScopeType scopeType
        String targetId
        String motivation
        AccreditationRequestStatus status
        Long reviewedByUserId
        String reviewNote
        Instant createdAt
        Instant reviewedAt
    }
    class CommunityAccreditationDto {
        Long id
        Long userId
        String username
        AccreditationPermissionType permissionType
        AccreditationScopeType scopeType
        String targetId
        Long grantedByUserId
        Instant grantedAt
        String note
    }
    DiscussionMessageDto --> DiscussionMessageDto : parentMessageId (réponse)
    AccreditationRequestDto ..> CommunityAccreditationDto : approuvée, donne
```

| Enum | Valeurs |
|---|---|
| `DiscussionTargetType` | `LANGUAGE`, `AUDIO`, `SCENARIO` |
| `ContributionType` | `GENERAL`, `TRANSCRIPTION`, `TRANSLATION`, `GLOSS`, `INTERPRETATION` |
| `AccreditationPermissionType` | `COMMUNITY_REVIEW`, `LANGUAGE_EDIT`, `SCENARIO_EDIT`, `SCENARIO_MODERATE` |
| `AccreditationScopeType` | `GLOBAL`, `SCENARIO`, `LANGUAGE`, `LANGUAGE_FAMILY` |
| `AccreditationRequestStatus` | `PENDING`, `APPROVED`, `REJECTED` |

Ces enums sont envoyés tels quels en JSON (contrairement aux statuts de collaboration, transmis en `String`).

## Langues

Les langues viennent de Glottolog. Il en existe trois vues, de la plus légère à la plus complète :

```mermaid
classDiagram
    direction LR
    class LanguageOptionDto {
        String id
        String name
    }
    class LanguageRowDto {
        String id
        String name
        String level
        String countryIds
        String family
        String parent
        Float latitude
        Float longitude
    }
    class LanguageDto {
        String id
        String name
        String level
        Boolean bookkeeping
        String iso639P3code
        Float latitude
        Float longitude
        String countryIds
        String description
        String markupDescription
        String familyId
        String familyName
        String parentId
        String parentName
    }
    class LanguagePreviewAudioDto {
        Long id
        String title
        String mime
        String contentUrl
        Long scenarioId
        String scenarioTitle
        Long thumbnailId
        String languageId
        Integer idx
        Integer durationSeconds
    }
    class LanguagePermissionsDto {
        boolean canEdit
    }
    class CountryAtCoordinatesDto {
        String isoA3
        String name
        double latitude
        double longitude
    }
    LanguageDto --> LanguagePreviewAudioDto : un extrait audio d'un scénario publié
    LanguageDto --> LanguagePermissionsDto : droits de l'utilisateur courant
```

- `LanguageOptionDto` sert aux listes déroulantes, `LanguageRowDto` aux listes et à la carte, `LanguageDto` à la fiche d'une langue.
- `level` vaut `language`, `dialect` ou `family`. `countryIds` contient des codes ISO séparés par des espaces (`"MA DZ"`).
- Attention : `LanguageRowDto.family` et `.parent` contiennent des **noms**, alors que `LanguageDto` sépare `familyId`/`familyName` et `parentId`/`parentName`.

## Utilisateurs et authentification

```mermaid
classDiagram
    direction LR
    class MeResponse {
        Long id
        String username
        List~String~ roles
    }
    class UserProfileResponse {
        Long id
        String username
        String email
        String displayName
        String bio
        String institution
        String researchInterests
        boolean profilePublic
        Set~String~ roles
        Set~String~ academyAffiliations
    }
    class PublicUserProfileResponse {
        Long id
        String username
        String displayName
        String bio
        String institution
        String researchInterests
        Set~String~ roles
        Set~String~ academyAffiliations
    }
    class AdminUserRowDto {
        Long id
        String username
        String email
        String displayName
        Set~String~ roles
        boolean profilePublic
    }
    class LoginResponse {
        String accessToken
        long expiresInSeconds
    }
    class RegisterResponse {
        Long id
        String username
    }
```

Un même utilisateur a quatre vues selon qui demande : `MeResponse` (session courante), `UserProfileResponse` (son propre profil, avec l'email), `PublicUserProfileResponse` (profil vu par les autres, sans email ni `profilePublic`) et `AdminUserRowDto` (liste d'administration).

## Administration et Glottolog

```mermaid
classDiagram
    direction LR
    class AdminOverviewDto {
        long userCount
        long scenarioCount
        long publishedScenarioCount
        long draftScenarioCount
    }
    class GlottologAdminSettingsDto {
        boolean autoUpdateEnabled
        Integer frequencyDays
        String updateFrequency
        String glottologVersion
        Instant nextScheduledUpdateAt
        Instant lastCheckAt
        Instant lastSuccessAt
        String pipelineStatus
        String lastError
        String notificationEmail
    }
    class GlottologUpdateRequestDto {
        Long id
        String requestedByUsername
        Instant requestedAt
        String status
        String claimedBy
        Instant heartbeatAt
        Long historyId
        String errorMessage
    }
    class GlottologUpdateHistoryRowDto {
        Long id
        String status
        String triggerType
        String pipelineStatus
        Integer inserted
        Integer updated
        Integer unchanged
        String errorMessage
    }
    class GlottologNotificationRowDto {
        Long id
        String toEmail
        String subject
        String deliveryStatus
        Long historyId
    }
    class GlottologImportPreviewDto {
        long databaseCount
    }
    GlottologUpdateRequestDto --> GlottologUpdateHistoryRowDto : historyId
    GlottologNotificationRowDto --> GlottologUpdateHistoryRowDto : historyId
```

Une demande manuelle (`GlottologUpdateRequestDto`) est déposée par un admin puis prise en charge par le worker Python. Chaque exécution, manuelle ou automatique, produit une ligne d'historique (`GlottologUpdateHistoryRowDto`), et chaque email envoyé à l'admin est tracé dans `GlottologNotificationRowDto`. Ces diagrammes ne montrent que les champs principaux ; la liste complète est dans Swagger. Le fonctionnement complet est décrit dans [glottolog-import.md](glottolog-import.md).

## Corps de requête

| Requête | Endpoint | Réponse |
|---|---|---|
| `LoginRequest` | `POST /api/auth/login` | `LoginResponse` |
| `RegisterRequest` | `POST /api/auth/register` | `RegisterResponse` |
| `UpdateUserProfileRequest` | `PUT /api/users/me/profile` | `UserProfileResponse` |
| `CreateScenarioRequest` | `POST /api/scenarios` | `CreateScenarioResponse` |
| `ForkScenarioRequest` | `POST /api/scenarios/{id}/fork` | `CreateScenarioResponse` |
| `UpdateScenarioMetadataRequest` | `PATCH /api/scenarios/{id}/metadata` | `ScenarioDto` |
| `UpdateScenarioStoryboardRequest` | `PATCH /api/scenarios/{id}/storyboard` | `ScenarioDto` |
| `UpdateThumbnailTitleRequest` | `PATCH /api/thumbnails/{id}/title` | `ThumbnailRowDto` |
| `UpdateThumbnailLayoutRequest` | `PATCH /api/thumbnails/{id}/layout` | `ThumbnailRowDto` |
| `UpdateMarkerRequest` | `PATCH /api/audios/{audioId}/marker` | — |
| `UpdateAudioGlossRequest` | `PATCH /api/audios/{audioId}/gloss` | — |
| `UpdateAmbienceRequest` | `PATCH /api/audios/{audioId}/ambience` | — |
| `SelectScenarioBackgroundAudioRequest` | `PATCH /api/scenarios/{scenarioId}/background-audio` | — |
| `InviteCollaboratorRequest` | `POST /api/scenarios/{scenarioId}/collaborators/invite` | `ScenarioCollaboratorDto` |
| `ChangeCollaboratorRoleRequest` | `PATCH /api/scenarios/{scenarioId}/collaborators/{userId}/role` | `ScenarioCollaboratorDto` |
| `CreateInviteLinkRequest` | `POST /api/scenarios/{scenarioId}/invite-links` | `ScenarioInviteLinkDto` |
| `CreateDiscussionMessageRequest` | `POST /api/community/discussions` | `DiscussionMessageDto` |
| `CreateAccreditationRequestBody` | `POST /api/community/accreditation-requests` | `AccreditationRequestDto` |
| `ReviewAccreditationRequestBody` | `POST /api/community/accreditation-requests/{requestId}/review` | `AccreditationRequestDto` |
| `GrantAccreditationBody` | `POST /api/community/accreditations` | `CommunityAccreditationDto` |
| `UpdateLanguageRequest` | `PUT /api/languages/{id}` | `LanguageDto` |
| `UpdateUserRolesRequest` | `PATCH /api/admin/users/{id}/roles` | `AdminUserRowDto` |
| `UpdateScenarioVisibilityRequest` | `PATCH /api/admin/scenarios/{id}/visibility` | `ScenarioDto` |
| `UpdateGlottologAdminSettingsRequest` | `PUT /api/admin/glottolog/settings` | `GlottologAdminSettingsDto` |

Les uploads de fichiers (images de scène, audio, vignettes) n'ont pas de DTO de requête : ils passent en `multipart/form-data` et renvoient `UploadResponse`, `CreateAudioResponse` ou `VignetteDto`.

`UpdateLanguageRequest` est une mise à jour partielle : un champ `null` est ignoré, un champ texte vide efface la valeur.

## Ajouter un DTO

1. Créer un `record` dans `api/dto/`, nommé selon les conventions ci-dessus.
2. Ajouter `@Schema(name = ..., description = ...)` sur le record (nom sans le suffixe `Dto`) et un `@Schema` sur chaque champ, avec un exemple et la liste des valeurs possibles s'il s'agit d'un statut.
3. Référencer les autres objets par identifiant plutôt que de les imbriquer.
4. Mettre à jour ce document si le DTO introduit un nouveau lien.
