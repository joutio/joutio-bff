# AGENTS.md — joutio-bff

**Seule surface REST + STOMP** des clients Joutio. Le BFF relaie les ressources du catalogue et les lectures REST
(une requête chacune, sans composition ni cache), prépare et envoie les commandes, et pousse les ressources vivantes aux
clients connectés ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md), appliquée). Il
porte aussi les médias, le push, la télémétrie, l'administration et les liens universels. Package
`com.joutio.bff`, base `joutio_bff`, port local 8092 (8080 en prod).

Lire : `../../AGENTS.md`, puis **[`docs/api/`](../../docs/api/README.md)**, le contrat normatif
(conventions, sécurité, catalogue, WebSocket, une fiche par domaine). Toute route ajoutée ou modifiée
y est documentée dans le même commit.

## Structure

- `application/` (à plat) : préparations des commandes qui demandent une donnée (`RoomService` : salles, défis et
  revanches ; `Matchmakings` : ticket, couverture linguistique, blocages ; `ProfileEdits` : droit à l'avatar et titre
  débloqué ; `QuestionReportService`, `UserReportService`, `TopicAuthoringService` : créations de sujet et de question,
  limites du plan, staff pour un administrateur ; `AccountDeletionService`) ; `GameService` (parties en cours du joueur
  connecté, `found` : partie introuvable tant que game ne l'a pas projetée), `RoomService.rooms` (salles du joueur
  connecté, `GET /api/rooms`) ; `TopicReads` relaie aussi les listes de sujets lues une fois (`GET /api/topics/followed`,
  `/mine`, `/{id}/reported-questions`) ; `PlayerReads`, `TopicReads` et `AdminReads` (lectures REST non
  vivantes, chacune relais d'une seule requête) ; `Accounts` (compte des joueurs actifs : le record `UserAccount` de identity, tenu par ses événements ; `null` pour un compte inconnu) ; `SearchContents` (contenu d'une `SearchResponse` relue en records typés) ; `PresenceSessions` (sessions STOMP de présence comptées dans `presence_session` : la première d'un joueur, ou d'un joueur dans une salle, envoie l'entrée, la dernière la sortie ; renouvellement par pod, balayage des pods morts) ; règles
  `*Policy`/`*Guard` (`PremiumAccessPolicy`, qui interroge identity, `DuelLimitPolicy`, `DuelCreationGuard`,
  `TopicCreationLimitPolicy`, `AvatarEntitlementPolicy`) ; `TopicPlayability` (un départ exige un sujet publié) ;
  médias, push, partage, contenus illicites.
- `application/query` : le catalogue des requêtes ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md)).
  `QuerySource` (ce que relaie le pont : destination, règle d'accès locale, requête, messages `Outgoing` versionnés),
  dont la seule forme est :
  - `Query` : une ressource, déclarée en bean ([avenant du 2026-12-01](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-01)) :
    - valeur entière, `Query.of(nom, GetXQuery::new, X.class, X::version)` : `QueryValue` à l'ouverture et à chaque
      nouvelle valeur (seule `presence`, hors event store) ;
    - agrégat servi tel quel ([avenant du 2026-12-03](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-03--le-record-du-domaine-et-ses-événements)),
      `Query.events("game", GetGameQuery::new, Game.class, Game::version, GameEvent.class)` : le record du domaine, puis
      ses événements (`game`, `room`, `matchmaking`, `topic`, `topic-popularity`, `topic-moderation`, `topic-follow`,
      `question-report-thread`, `profile`, `profile-settings`, `player-popularity`, `player-follow`, `player-block`,
      `account`, `user-status`, `duel-progress`, `badge-progress`, `rewards`, `topic-progress`, `game-reward`,
      `notification-inbox`, `notification`).

  `Queries` résout une destination et lit une valeur (`GET /api/queries/<requête>/{clé}`).
- `application/command` : `Command.of(nom, Body.class, (user, body) -> commande)`, déclarée en bean, ou
  `Command.prepared(…)` quand la commande demande une donnée préparée sans bloquer (le Premium du demandeur dans le
  `Requester` de theme, une limite du plan) ; `Command.preparedFor(…)` reçoit le `Caller` (id et rôle `ADMIN` lu dans
  le jeton), `.admin()` réserve la commande aux administrateurs, `.then(…)` enchaîne une étape après l'envoi ;
  `Commands` lit et valide le corps, refuse une commande admin sans le rôle (`403`), prépare, envoie
  (`POST /api/commands/<nom>`), renvoie `CommandResult { id }` (l'agrégat créé, sinon `null` ; l'effet d'une commande se lit dans les événements des ressources qu'elle écrit) et compte les refus des services
  (`joutio.commands.refused{command,type}`). Toutes les écritures des joueurs et de la console y passent, sauf
  authentification, médias, push, télémétrie, contenus illicites et présence (STOMP).
- `application/problem` : `BffError`, le catalogue des erreurs du BFF (type, catégorie, statut, titre, détail par
  défaut), et `BffProblem`, l'exception unique qui le porte : `throw BffError.X.problem().with("clé", valeur)`.
- `infrastructure/in/api` : contrôleurs minces (lectures REST, médias, push, télémétrie), `*Request` ; `BffProblemExceptionHandler` (statut du
  catalogue, délai du bus en `503 urn:joutio:bff:upstream:timeout`), passé avant le gestionnaire du SDK.
- `infrastructure/in/websocket` : `PresenceChannelListener` (canaux de présence → commandes de
  salle et de ticket, via `PresenceSessions`), `PresenceSessionListener` (connexion, déconnexion après la grâce, renouvellement et balayage), abonnements `/topic/` à destination exacte
  (`TopicChannelConfiguration`) ;
  `QueryChannelConfiguration` (accès aux requêtes avant le broker, suivi des abonnements après lui),
  `QuerySubscriptions` (pont : un `subscriptionQuery` par destination et par pod, compté par références, fermé 5 s
  après le dernier départ, rejeu de la valeur et des événements suivants au nouvel abonné, rouvert après la perte des
  fournisseurs) et `QuerySender` (diffusion, ou envoi à un seul abonnement).
- `infrastructure/in/share` : pages `go.joutio.com`.
- `infrastructure/out/messaging` : publishers temps réel (présence, déblocages, inbox, push) et purge à la suppression d'un compte.
- `infrastructure/out/{media,push,persistence}` : MinIO, Web Push, Expo, tables propres.
- `infrastructure/config` : chaînes de sécurité (`ShareSecurityConfiguration` @Order 1,
  `PublicApiSecurityConfiguration` @Order 2, `AdminSecurityConfiguration`), quotas, push, médias.
- Aucune logique d'agrégat ; pas d'event store propre (seulement le token store Axon).

## Processing groups

| Groupe | Portée |
|---|---|
| `presence-events`, `follow-presence-events`, `achievement-events`, `notification-ws` | **instance-scopés** : chaque pod reçoit tout, en direct, par un seul consumer Kafka sans token (SDK) ; handlers non bloquants |
| `notification-push` | global : un seul envoi Web Push / Expo par événement, hors thread du processor |
| `account-deletion-bff` | global : purge des données du BFF à la suppression d'un compte |

## Données propres

Tables :
- `media_asset` : déclaration de droits, sha256, quota ;
- `push_subscription` ;
- `expo_push_subscription` et `expo_push_delivery` ;
- `content_notice` ;
- `presence_session` : sessions STOMP de présence (joueur, salle éventuelle, pod, dernier renouvellement).

Schéma dans `V1__init_bff.sql`, puis `V2__presence_session.sql`.

## Configuration

| Préfixe | Rôle |
|---|---|
| `joutio.duel.limits.*`, `joutio.creation.limits.*` | quotas gratuit / Premium ([parties](../../docs/api/parties.md#salles), [sujets](../../docs/api/sujets.md#atelier-écriture)) |
| `joutio.media.*` | bucket, quotas par joueur, `require-rights-declaration` |
| `joutio.push.vapid.*`, `JOUTIO_EXPO_PUSH_*` | Web Push (sans clés = désactivé), push Expo |
| `joutio.share.*` | liens universels (image par défaut, App Store, Android) |
| `joutio.room-presence.disconnect-grace` | grâce de déconnexion d'un salon (10 s) |
| `joutio.axon.instance-scoped-groups` | groupes de fan-out |

## Commandes

```bash
mvn -pl joutio-bff-infrastructure test     # avant tout commit
JOUTIO_EXPO_TEST_DB_URL=jdbc:postgresql://… mvn -pl joutio-bff-infrastructure test -Dtest=ExpoPushJdbcStoreTest
```

## Requêtes et commandes

- **Une ressource = un bean `Query`**, une commande = un bean `Command`, déclarés par contexte (`catalog/`). Ni
  contrôleur, ni publisher, ni handler d'événements, ni cache, ni mapping pour les servir : le pont, `Queries` et
  `Commands` font le reste. Contrat : [api](../../docs/api/README.md#catalogue-requêtes-et-commandes).
- Le BFF relaie le record et les événements du service sans les transformer ; il ne compose rien.
- La règle d'accès (`Access` : `AUTHENTICATED`, `SELF`, `VIEWER` pour une clé `lecteur:cible`, `PARTY` pour l'une des
  deux parties d'une clé `a:b`) est évaluée sur le
  thread entrant STOMP : règle locale, **sans I/O**. Une requête sans règle est fermée à tous.
- La fabrique de `Command.of` ne fait aucun I/O ; celle de `Command.prepared` renvoie un futur, sans jamais bloquer.
  Une préparation plus lourde garde un handler dédié.
- Les droits sur un sujet ou une question sont vérifiés par theme, depuis le `Requester` : le BFF ne fait que préparer
  le Premium (`TopicCatalog.requester`) ; pour un administrateur, `Requester.staff`, sans limite du plan.
- Administration ([avenant du 2026-12-02](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-02--administration)) :
  commandes au catalogue (`TopicModerationCatalog`, `UserModerationCatalog`), lectures relayées par `AdminReads`
  (`QuestionAdminController`, `UserModerationAdminController`). Le BFF ne compose aucune lecture admin : la console
  ajoute pseudonymes et noms de sujets depuis les ressources. Seuls médias et contenus illicites, données du BFF, gardent
  des services REST.
- Les déclarations du catalogue vivent dans `infrastructure/catalog` : `CatalogContractTest` y lit les beans et écrit
  `target/openapi.json`, jointe à chaque release (`release.yml`). Un type du contrat est un record sérialisable tel
  quel ; un `*EventResponse` est une interface scellée.
- Le pont ne relaie qu'une version supérieure à la dernière relayée ; une valeur complète de même version remplace
  seulement le rejeu.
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
