# AGENTS.md — joutio-bff

**Seule surface REST + STOMP** des clients Joutio. Le BFF relaie les lectures et les ressources du catalogue
(une requête chacune, sans composition ni cache), prépare et envoie les commandes, et pousse les ressources vivantes aux
clients connectés ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md), appliquée). Il
porte aussi les médias, la télémétrie, l'administration et les liens universels. Package
`com.joutio.bff`, base `joutio_bff`, port local 8092 (8080 en prod).

Lire : `../../AGENTS.md`, puis **[`docs/api/`](../../docs/api/README.md)**, le contrat normatif
(conventions, sécurité, catalogue, WebSocket, une fiche par domaine). Toute route ajoutée ou modifiée
y est documentée dans le même commit.

## Structure

Un seul module Maven, des couches séparées par packages (hexagonal, types jMolecules, sans agrégat Axon) ; vérifié par
`ArchitectureTest` (`JoutioArchitectureRules.all()` du SDK).

- `domain/` : ce que le BFF possède en propre.
  - `model/` : value objects (`MediaAsset`, `MediaImage`, `MediaObject`, `MediaRightsDeclaration`, `ContentNotice`,
    `ReportLocation`, `LeaderboardScope`, `UploaderUsage`…) et `GameRules.found` (partie introuvable tant que game ne
    l'a pas projetée) ;
  - `query/` (`@QueryModel`) : réponses propres au BFF (`UploadedMedia`, `AdminMedia*`, `AdminPage`,
    `LeaderboardBoard`, `Suggestions`, `TopicFacets`) ;
  - `exception/` : `BffError`, le catalogue des erreurs du BFF (type, catégorie, statut, titre, détail par défaut), et
    `BffProblem`, l'exception unique qui le porte : `throw BffError.X.problem().with("clé", valeur)` ;
  - `port/out/` (`@SecondaryPort`) : `MediaAssetRepositoryPort`, `MediaStoragePort`, `ContentNoticeRepositoryPort`,
    `PresenceSessionRepositoryPort`, `IdentityAuthPort` (code de suppression du compte).
- `application/service/<contexte>/` (`@Service` jMolecules) : préparations des commandes qui demandent une donnée et
  règles du BFF, par contexte :
  - `game` : `RoomService` (salles, défis, revanches), `Matchmakings` (ticket, couverture linguistique, blocages) ;
  - `player` : `ProfileEdits` (droit à l'avatar, titre débloqué), `UserReportService`, `UserBlockService` ;
  - `topic` : `TopicAuthoringService` (créations de sujet et de question, limites du plan, staff pour un
    administrateur), `QuestionReportService`, `Requesters` ;
  - `account` : `AccountDeletionService`, `Accounts` (compte des joueurs actifs : le record `UserAccount` de identity,
    poussé entier ; `null` pour un compte inconnu) ;
  - `presence` : `PresenceSessions` (sessions STOMP comptées dans `presence_session` : la première d'un joueur, ou d'un
    joueur dans une salle, envoie l'entrée, la dernière la sortie ; renouvellement par pod, balayage des pods morts) ;
  - `leaderboard` (portée d'un classement), `media` (dépôt, normalisation, administration, références), `notice`
    (contenus illicites), `share` (pages `go.joutio.com`), `telemetry`.
- `application/policy/` : règles `*Policy`/`*Guard` (`PremiumAccessPolicy`, qui interroge identity,
  `DuelLimitPolicy`, `DuelCreationGuard`, `TopicCreationLimitPolicy`, `AvatarEntitlementPolicy`) et
  `TopicPlayability` (un départ exige un sujet publié).
- `application/config/` : propriétés typées (`MediaProperties`, `ShareProperties`, `DuelLimitsProperties`,
  `CreationLimitsProperties`) ; `application/request/` : corps de création de sujet et de question.
- `application/handler/event/` : `AccountDeletionHandler` (purge des médias du compte supprimé).
- `application/query` : le catalogue des requêtes ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md)).
  `Query` : une ressource, déclarée en bean, `Query.of("game", GetGameQuery::new, Game.class, Game::version)` : le
  record du domaine, puis le record entier à chaque changement ([avenant du 2026-12-10](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-10--la-valeur-entière-partout))
  (`game`, `room`, `matchmaking`, `topic`, `topic-popularity`, `topic-moderation`, `topic-follow`,
  `question-report-thread`, `profile`, `profile-settings`, `player-popularity`, `player-follow`, `player-block`,
  `account`, `user-status`, `presence`, `duel-progress`, `badge-progress`, `rewards`, `topic-progress`,
  `game-reward`, `notification-inbox`, `notification`).

  `Queries` résout une destination et lit une valeur (`GET /api/queries/<requête>/{clé}`). Les valeurs et mises à jour
  sont demandées par le `QueryBus` avec le record de contrat pour type de réponse, comme tout appelant Axon ; le BFF en
  relaie le JSON reçu du service (`BusSerializer#payloadJson` du SDK, `RawValue` Jackson), sans désérialiser ni
  resérialiser le record ; seule la `version` est lue en flux (`RawJsonVersion`).
  `Read` : une lecture ponctuelle, `Read.one|list|page(nom, Params.class, Type.class)` puis `.query((user, params) -> requête)`
  (un relais) ou `.prepared(…)` (préparation sans bloquer), `.admin()` ; `Reads` lie les paramètres de l'URL au record,
  le valide et envoie (`GET /api/queries/<nom>?…`).
- `application/command` : `Command.of(nom, Body.class, (user, body) -> commande)`, déclarée en bean, ou
  `Command.prepared(…)` quand la commande demande une donnée préparée sans bloquer (le Premium du demandeur dans le
  `Requester` de theme, une limite du plan) ; `Command.preparedFor(…)` reçoit le `Caller` (id et rôle `ADMIN` lu dans
  le jeton), `.admin()` réserve la commande aux administrateurs, `.then(…)` enchaîne une étape après l'envoi ;
  `Commands` lit et valide le corps, refuse une commande admin sans le rôle (`403`), prépare, envoie
  (`POST /api/commands/<nom>`), renvoie `CommandResult { id }` (l'agrégat créé, sinon `null` ; l'effet d'une commande se lit dans les ressources qu'elle écrit) et compte les refus des services
  (`joutio.commands.refused{command,type}`). Toutes les écritures des joueurs et de la console y passent (appareils push
  compris), sauf authentification, médias, télémétrie, contenus illicites et présence (STOMP).
- `infrastructure/catalog` : déclarations du catalogue, une classe par contexte.
- `infrastructure/in/` (`@PrimaryAdapter`) :
  - `api` : contrôleurs minces (catalogue, horloge, médias, télémétrie, contenus illicites), `request/`, `response/` ;
    `problem/BffProblemExceptionHandler` (statut du catalogue, délai du bus en `503 urn:joutio:bff:upstream:timeout`),
    passé avant le gestionnaire du SDK ;
  - `websocket` : `PresenceChannelListener` (canaux de présence → commandes de salle et de ticket, via
    `PresenceSessions`), `PresenceSessionListener` (connexion, déconnexion après la grâce, renouvellement et
    balayage), abonnements `/topic/` à destination exacte (`TopicChannelConfiguration`) ;
    `QueryChannelConfiguration` (accès aux requêtes avant le broker, suivi des abonnements après lui),
    `QuerySubscriptions` (pont : un `subscriptionQuery` par destination et par pod, compté par références, fermé 5 s
    après le dernier départ, dernière valeur renvoyée au nouvel abonné, valeur vide à la suppression, rouvert après la perte des
    fournisseurs ; les relais d'une session sont libérés au `DISCONNECT` **et** au `SessionDisconnectEvent` d'une fermeture
    de socket abrupte ; les trames d'une session sont traitées dans l'ordre (`preserveReceiveOrder`) et une session
    terminée garde une marque 1 min (`SessionSubscriptions`) pour qu'un `SUBSCRIBE` encore en file n'ouvre aucun relais ; gauges `joutio_bff_live_relays` / `joutio_bff_stomp_sessions`, timer `joutio_bff_live_relay_seconds`),
    `NotificationToasts` (même modèle pour `/topic/notifications/{userId}`, abonné à `WatchNotificationsQuery`, acteur
    retiré pour `QUESTION_REPORTED`, destinataire seul autorisé) et `QuerySender` (diffusion, ou envoi à un seul abonnement) ;
  - `security` : filtres (`CurrentUserExistsFilter`) ; `share` : pages `go.joutio.com`.
- `infrastructure/out/` (`@SecondaryAdapter`) : `media` (MinIO), `identity` (`IdentityAuthAdapter`),
  `persistence/{adapter,entity,repository}` (tables propres).
- `infrastructure/config` : chaînes de sécurité (`ShareSecurityConfiguration` @Order 1,
  `PublicApiSecurityConfiguration` @Order 2, `AdminSecurityConfiguration`, `AdminRole`), quotas, médias.
- Aucune logique d'agrégat ; pas d'event store propre (seulement le token store Axon). Le push mobile vit dans
  `joutio-notification`.

## Processing groups

| Groupe | Portée |
|---|---|
| `account-deletion-bff` | global : purge des médias à la suppression d'un compte |

Seule consommation d'événements du BFF ([architecture](../../docs/architecture.md)). Le toast
`/topic/notifications/{userId}` est relayé par `NotificationToasts` depuis la requête vivante `WatchNotificationsQuery`
du service notification.

## Données propres

Tables :
- `media_asset` : déclaration de droits, sha256, quota ;
- `content_notice` ;
- `presence_session` : sessions STOMP de présence (joueur, salle éventuelle, pod, dernier renouvellement).

Schéma dans `V1__init_bff.sql`, `V2__presence_session.sql`, puis `V3__drop_push.sql` (retrait des tables du push).

## Configuration

| Préfixe | Rôle |
|---|---|
| `joutio.duel.limits.*`, `joutio.creation.limits.*` | quotas gratuit / Premium ([parties](../../docs/api/parties.md#salles), [sujets](../../docs/api/sujets.md#atelier-écriture)) |
| `joutio.media.*` | bucket, quotas par joueur, `require-rights-declaration` |
| `joutio.share.*` | liens universels (image par défaut, App Store, Android) |
| `joutio.room-presence.disconnect-grace` | grâce de déconnexion d'un salon (10 s) |

## Commandes

```bash
mvn -pl joutio-bff-infrastructure test     # avant tout commit (ArchitectureTest compris)
```

## Requêtes et commandes

- **Une ressource = un bean `Query`**, une lecture = un bean `Read`, une commande = un bean `Command`, déclarés par
  contexte (`catalog/`). Ni contrôleur, ni service relais, ni publisher, ni handler d'événements, ni cache, ni mapping pour les servir : le pont, `Queries` et
  `Commands` font le reste. Contrat : [api](../../docs/api/README.md#catalogue-requêtes-et-commandes).
- Le BFF relaie le record du service sans le transformer ; il ne compose rien.
- Un service d'`application/` porte une règle ou une donnée du BFF ; s'il ne fait que relayer, c'est une déclaration du
  catalogue.
- La règle d'accès (`Access` : `AUTHENTICATED`, `SELF`, `VIEWER` pour une clé `lecteur:cible`, `PARTY` pour l'une des
  deux parties d'une clé `a:b`) est évaluée sur le
  thread entrant STOMP : règle locale, **sans I/O**. Une requête sans règle est fermée à tous.
- La fabrique de `Command.of` ne fait aucun I/O ; celle de `Command.prepared` renvoie un futur, sans jamais bloquer.
  Une préparation plus lourde garde un handler dédié.
- Les droits sur un sujet ou une question sont vérifiés par theme, depuis le `Requester` : le BFF ne fait que préparer
  le Premium (`TopicCatalog.requester`) ; pour un administrateur, `Requester.staff`, sans limite du plan.
- Administration ([avenant du 2026-12-02](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-02--administration)) :
  lectures `.admin()` et commandes dans `TopicModerationCatalog` et `UserModerationCatalog`. Le BFF ne compose aucune lecture admin : la console
  ajoute pseudonymes et noms de sujets depuis les ressources. Seuls médias et contenus illicites, données du BFF, gardent
  des services REST.
- `CatalogContractTest` lit les beans de `infrastructure/catalog` et écrit
  `target/openapi.json`, jointe à chaque release (`release.yml`). Un type du contrat est un record sérialisable tel
  quel.
- Le pont ne relaie qu'une version supérieure à la dernière relayée.
- Les abonnements sont suivis **après** leur traitement par le broker (`ExecutorChannelInterceptor`), pas par les
  `Session*Event` : ces événements partent avant que le broker n'ait inscrit l'abonné, qui manquerait alors le rejeu.

## Pièges

- Pins des `*-domain` : les releases des fournisseurs passent avant le bump ici
  ([contrats](../../docs/backend/contrats-et-build.md#versions-et-releases)) ; une valeur d'enum inconnue arrive en
  `null`.
- Les réponses `401`/`403` de `CurrentUserExistsFilter` doivent porter les en-têtes CORS.
- Aucun `.get()` ni `.join()` bloquant sur un thread HTTP : chaîner les futurs. `CurrentUserExistsFilter` lit le compte
  dans `Accounts` (un abonnement `GetUserQuery` par joueur actif, fermé après 10 min sans requête) et suspend la
  première requête d'un joueur (servlet async) jusqu'à la valeur initiale.
- Une nouvelle erreur du BFF est une entrée de `BffError`, jamais une classe d'exception.
- Aucun cache de lecture : une préparation interroge le service propriétaire (en parallèle, `thenCombine`). Seul
  `Accounts` tient le compte des joueurs actifs.
- Écarts connus avec les règles : `make backlog REPO=joutio-bff TYPE=dette`.
