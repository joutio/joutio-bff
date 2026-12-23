# AGENTS.md — joutio-bff

**Seule surface REST + STOMP** des clients Joutio. Le BFF ne juge aucune commande : il assemble des écrans, pousse des
signaux et reçoit des actions REST ([ADR 0005](../../docs/backend/decisions/0005-ecrans-assembles-par-le-bff.md)),
pour les apps comme pour la console ; il constate la présence sur les sessions STOMP. Il porte aussi les médias, la télémétrie, l'administration et les liens universels. Package
`com.joutio.bff`, base `joutio_bff`, port local 8092 (8080 en prod).

Lire : `../../AGENTS.md`, puis **[`docs/api/`](../../docs/api/README.md)**, le contrat normatif
(conventions, sécurité, WebSocket, une fiche par domaine). Toute route ajoutée ou modifiée
y est documentée dans le même commit.

## Structure

Un seul module Maven, en deux familles de paquets : **hexagonal quand le BFF possède une donnée, à plat quand il
compose.**

- **Contextes à données** (`account`, `media`, `notice`, `session`, `share`, `telemetry`, `report`, `shared`) :
  `com.joutio.bff.<contexte>.{domain,application,infrastructure}`, conventions ci-dessous.
- **Composition** (`action`, `admin`, `channel`, `feed`, `presence`, `screen`, `upstream`) : un dossier par fonctionnalité
  (`action/challenge/`), avec son contrôleur ou son écouteur, ses records et son service, **sans port, cas d'usage ni
  configuration dédiée** ; le contrôleur d'un écran se nomme `<Écran>ScreenController`, celui des actions
  `<Ressource>Controller` ; une classe concrète reçoit le `CommandGateway` ou une lecture d'`upstream`. Seul
  `upstream` parle au `QueryGateway`, une classe par service partagée par tous (`MatchmakingReads`) ; un écran
  n'envoie aucune commande, et ses paramètres sont un `<Écran>ScreenRequest` sans méthode, que son service lit (écrans
  des apps dans `screen`, de la console dans `admin`) ; la composition n'atteint un contexte à données que par son
  domaine ou ses cas d'usage, et `admin` compose aussi les briques communes des écrans (`screen/shared` : cartes,
  pages). Tests : la logique pure (canaux, refus, assemblage d'un écran) sans Spring, la classe
  avec ses dépendances simulées (Mockito), le contrôleur en MockMvc.

Types et stéréotypes jMolecules dans les contextes à données, **sans agrégat Axon**. Tout est vérifié par
`ArchitectureTest` (composition à plat, lectures par `upstream` seul, états et pièces des écrans lus par `channel` et `feed` seuls, règles jMolecules DDD, couches, domaine et application sans framework,
types par package, domaine et application sans framework ni infrastructure SDK hors API de recherche, agrégats au nom de leur concept (ni `*Aggregate` ni `*Snapshot`), entités internes dans `application/entity` nommées `*Entity` (`Entity<Agrégat, Identifiant>`), événements du domaine (`DomainEvent`), ports, adaptateurs, contextes sans cycle qui ne se rencontrent que par le domaine et les cas d'usage, aucun package `policy/`, erreurs métier levées dans le domaine ou un agrégat, adaptateurs
sortants nommés `XxxAdapter`, adaptateurs entrants sans port sortant (`primaryAdaptersUseNoSecondaryPort`), réponses REST typées, entrées
`XxxRequest` de premier niveau dans `request/`, nommées d'après ce qu'elles produisent et sans logique, déclarations
sans bus, `SecurityHelper` lu par les adaptateurs entrants de `account` seuls).

### Conventions d'un contexte

- `domain/` (ni Spring ni JPA) :
  - `identifier/XxxIdentifier` : record `Identifier` validé par `IdentifierProblems.requireValue(value,
    XxxIdentifier.class)` du SDK. Les identifiants des autres services (`UserIdentifier`, `TopicIdentifier`,
    `PlayerIdentifier`…) sont réutilisés tels quels ;
  - validation : un identifiant ou un value object qui porte une règle la vérifie dans son constructeur et lève un
    problème typé (`IdentifierProblems` du SDK, `BffError.X.problem(…)`), **jamais** `Objects.requireNonNull`,
    `IllegalArgumentException` ni `IllegalStateException`. Une commande, un événement ou un paramètre d'agrégat composé
    de types du domaine ne revérifie pas leur présence : ils sont valides par construction ;
  - `model/` : records `ValueObject` validés (erreur = `BffError.X.problem(…)`), interfaces scellées dont les
    variantes sont des records `ValueObject`, enums,
    `XxxRules` (constantes et fonctions pures), et `XxxQuery`, l'entrée typée d'une lecture du BFF
    (`BrowseTopicsQuery`, `ReadTopicLeaderboardQuery`, `SearchAdminUsersQuery`…), dont la fabrique `of(…)` porte
    les valeurs par défaut ;
  - `command/XxxCommand` (`@Command`) : l'entrée typée d'un cas d'usage d'écriture. Les commandes d'un agrégat
    enregistré sont les variantes d'une interface scellée `<Concept>Command` (`PlayerSessionsCommand.OpenSessionCommand`),
    qui portent l'identifiant de l'agrégat et les instants (aucune horloge dans l'agrégat) ;
  - `event/<Concept>Event` : interface scellée de l'agrégat enregistré, qui étend `DomainEvent` (jMolecules), et ses
    variantes, des records `XxxEvent` (`PlayerSessionsEvent.SessionOpenedEvent`). Un événement porte **tout ce qu'il
    faut pour muter l'agrégat** (l'agrégat doit pouvoir être rejoué de ses événements), puis les éléments factuels
    observés sur l'agrégat au moment de la décision, utiles aux autres contextes (`openSessions`, `stillHeld`), que
    la mutation n'utilise pas. Il ne parle que le vocabulaire de son contexte : ce que le fait change pour un autre
    contexte (présence, salle) se décide dans celui-ci ;
  - `query/` (`@QueryModel`) : ce que le BFF sert lui-même ; sa fabrique `of(…)` prend des types du domaine
    (value objects, identifiants), jamais l'agrégat, qui vit dans l'application : le service lui passe les parties de
    l'agrégat (`ContentNoticeEntry.of(…)`), ou une fonction pure d'`application/support` compose une lecture sur
    plusieurs agrégats (`MediaInventory`) ;
- `application/` (**sans framework** : ni Spring, ni Jackson, ni Axon, ni Jakarta, ni Micrometer ; JDK, jMolecules,
  slf4j, jspecify, `*-domain` des services et types du SDK seulement, `applicationIsFrameworkFree`) :
  - `port/in/XxxUseCase` (`@PrimaryPort`) : **une interface par cas d'usage, une seule méthode**, qui prend une
    commande pour une mutation (`enter(EnterRoomCommand)`, `purgeOrphans(PurgeMediaOrphansCommand)`) ou une requête
    `XxxQuery` pour une lecture, même par simple identifiant (`read(ReadContentNoticeQuery)`), jamais des paramètres
    à plat ; seule une lecture globale, sans aucun critère, n'a pas de paramètre (`summary()`, `stats()`,
    `orphans()`) ;
  - **aucune horloge dans l'application** : l'instant d'une commande du BFF ou d'une lecture qui en dépend
    (notification de contenu, dépôt d'image, page de partage) est posé par l'adaptateur entrant, qui injecte le bean `Clock` de
    `shared/infrastructure/config/ClockConfiguration` (`clock.instant()`), puis porté par la commande ou la requête ;
  - `port/out/XxxPort` (`@SecondaryPort`) : stockage, autre service… Les ports vivent dans
    l'application, comme dans les services : ils manipulent les éléments du domaine (value objects,
    identifiants, commandes, query models) et l'agrégat d'`application/aggregate`, de la même couche, directement ;
    jamais un type imbriqué dans un port. Le dépôt d'un agrégat enregistré porte le nom pluriel du concept et étend
    `org.jmolecules.ddd.types.Repository<Agrégat, Identifiant>` (`Sessions`, `ContentNotices`, `MediaAssets`) : il
    charge (`findById`) et enregistre (`save`) l'agrégat entier, en contrôlant la version que l'agrégat a été restauré
    avec ; un conflit de version est rendu en `BffError.AGGREGATE_VERSION_CONFLICT`. La publication des événements
    d'un contexte passe par son port `<Ctx>EventPort`. Chaque contexte possède ses ports sortants : jamais celui d'un
    autre contexte ;
  - `aggregate/<Concept>` : racine `AggregateRoot<Concept, XxxIdentifier>` qui porte **le nom de son concept**, sans
    suffixe `Aggregate` et **sans snapshot** (`aggregatesAreNamedAfterTheirConcept` : aucun type `*Aggregate` ni
    `*Snapshot` dans le BFF). Son état : value objects, identifiants, enums, `Instant`, `boolean`, collections de value
    objects et entités internes d'`application/entity`. Fabriques nommées (`receive`, `upload`, `open`…) et `restore(…)` pour l'état enregistré ou lu ;
    comportement métier dans des méthodes ; accesseurs sans préfixe `get` (sauf `getId()`). Un agrégat enregistré suit
    la mécanique des agrégats des services, sans Axon :
    - `handle(XxxCommand)` décide sans muter : ses contrôles `requireXxx(…)`, puis un ou plusieurs `apply(événement)` ;
      une commande sans effet (déjà faite, cible inconnue) ne produit aucun événement ;
    - `apply(événement)`, privé, passe l'événement à `on(événement)` et le garde dans `pendingEvents()` ;
    - `on(événement)`, privé, est **le seul endroit où l'état change** : un `switch` exhaustif sur l'interface scellée
      des événements ;
    - une création est une fabrique qui applique l'événement de création ; `restore(id, version, …)` relit l'état
      enregistré avec sa version ;
  - `entity/XxxEntity` : entité interne d'un agrégat, `org.jmolecules.ddd.types.Entity<Agrégat, XxxIdentifier>`, classe
    finale à identité stable (`equals`/`hashCode` sur l'identifiant, jamais un record à champs), jamais une racine
    (`entities`) ; elle vit dans `application/entity` parce que son type générique lie la racine d'`application/aggregate`
    et que `domain/` ne dépend pas de l'application ;
  - `service/XxxService` (`@Service` jMolecules, sans `@Component`) : **un service par concept**, qui implémente ses
    ports entrants d'écriture comme de lecture (pas de séparation `*CommandService`/`*QueryService`). Pour un agrégat
    enregistré, chaque commande suit la même boucle, commune à tous les contextes (`shared/application`) : charger
    (`findById`, ou la fabrique de création), `handle(commande)`, `save`, publier `pendingEvents()` par le port
    d'événements une fois l'enregistrement fait, rendre l'identifiant de l'agrégat ; sur
    `AGGREGATE_VERSION_CONFLICT`, la boucle recommence depuis le chargement, un nombre borné de fois. Le service
    n'orchestre que ça ;
  - `handler/event/<Source>EventHandler` : la réaction d'un contexte à données aux événements d'un autre contexte du
    BFF (la composition, elle, les écoute directement, comme `RoomPresence`) : une méthode `on(XxxEvent)` par événement
    (`@DomainEventHandler` jMolecules), qui lit les éléments factuels de l'événement et appelle les cas d'usage de son
    contexte. Elle ne relit pas l'état de l'émetteur quand l'événement peut porter le fait ;
  - `support/` : fonctions pures sur les agrégats que le domaine ne peut pas connaître (`MediaInventory` :
    orphelins, usage par joueur, lectures de la console) ;
  - aucune règle hors d'un agrégat ou d'un value object : pas de package `policy/` (`noPolicyPackage`). Une
    `BffError` (ou un `*Problem` d'un service) ne se lève que dans `domain/` ou `application/aggregate/`
    (`businessErrorsInDomain`) ; hors d'eux, seules les classes de `ArchitectureTest.TECHNICAL_RAISERS`, chacune avec
    sa justification : `404` de relais (ressource absente chez son propriétaire), lecture de l'entrée (corps, paramètres, fichier), dépendance indisponible (S3, références média, délai du
    bus), refus d'identity ou de matchmaking relayé, limite de débit des notifications de contenu, conflit de version
    d'un agrégat enregistré (adaptateur de persistance).
- Le BFF ne juge aucune commande d'un service : une commande porte la seule intention du joueur (son identifiant,
  l'identifiant d'une création, ce qu'il demande), et le service propriétaire juge sur ses faits recopiés côté
  commande ([décisions vers les services](../../backlog/items/bff-decisions-vers-services.md)).
- Agrégat de préparation (`Reporter`, dernier en place) : sans table ni version, il n'est pas enregistré. Il suit le
  même gabarit que l'agrégat enregistré, sans événement :
  - sa commande (`ReportPlayerCommand`) porte le joueur et l'instant ;
  - le port sortant le **charge pour la commande** (`ReporterPort.reporter(ReportPlayerCommand)`) : son adaptateur lit
    en parallèle, chez les propriétaires, ce que vise la commande, rendu en value objects (`ReportTargets` : joueurs,
    parties), et le rend construit par `restore(…)` dans un `CompletableFuture` ;
  - `handle(commande)`, synchrone, décide : il lève les `BffError` et les `404` d'une cible absente (compte, partie)
    et rend la commande d'identity, datée de l'instant de la commande ;
  - le service ne fait que `port.xxx(commande).thenApply(agrégat -> agrégat.handle(commande))`.
  Il disparaît avec le déplacement des signalements de joueurs vers player.
- `infrastructure/` :
  - `config/<Ctx>Configuration` (une par contexte) : câble les services de l'application par `@Bean` (`@Value`
    compris) ; les `XxxProperties` (`@ConfigurationProperties`) y vivent et
    construisent les value objects du domaine injectés dans les services (`MediaSettings`, `ShareDefaultImage`) ;
  - `in/` (`@PrimaryAdapter`) : contrôleurs, écouteurs STOMP, écouteurs d'événements Axon (`in/messaging/`). La lecture JSON et la validation (Jackson, Bean Validation, `DataBinder`) se font ici :
    le cas d'usage reçoit un objet déjà typé et validé. Ils n'injectent **que des
    ports entrants** (et, pour `in/event/<Source>EventListener`, le handler d'`application/handler/event` auquel
    l'`@EventListener` Spring transmet l'événement, sans rien d'autre). Un adaptateur entrant ne tient **ni règle ni
    état métier** : il traduit le transport (trame STOMP, minuterie, requête) en commande, avec ses identifiants et son
    instant ; un minuteur ou un scheduler ne fait que déclencher une commande que l'agrégat juge. Tout ce qui entre (corps d'une commande, paramètres d'URL d'une lecture) est un record
    `XxxRequest` **de premier niveau** dans le sous-package `request/` de son adaptateur
    (`in/declaration/<contexte>/request/`, `in/api/request/`), jamais imbriqué, **nommé d'après ce qu'il produit** :
    une seule méthode, `toCommand(…)` renvoyant `XxxCommand` ou `toQuery(…)` renvoyant `XxxQuery` (commande ou
    requête d'un service, ou du BFF), `Xxx` étant le nom exact de la commande ou de la requête
    (`RoomCommand.CancelRoomCommand` ← `CancelRoomRequest`, `GameQuery.GetPlayerHistoryQuery` ←
    `GetPlayerHistoryRequest`, `BrowseTopicsQuery` ← `BrowseTopicsRequest`) ; un Request par commande ou requête,
    sauf la route dont le corps porte la variante : son Request rend la famille scellée de ses commandes
    (`CreateRoomRequest` → `RoomCommand`), et ses règles de forme croisées sont des `@AssertTrue`/`@AssertFalse` ;
    aucun corps partagé, aucun `*Params`, aucun accesseur ajouté (la déclaration lit un champ du record si elle doit
    préparer avant de construire). Une partie d'un corps est un record `*Input` (`QuestionContentInput`). Une
    déclaration sans entrée client (`Void`, `NoParams`) n'a pas de Request. Leur nom simple est unique dans le BFF
    (c'est le nom du schéma du contrat). **Un Request n'a pas de logique** : Bean Validation, construction
    d'identifiants et de value objects, ni `if`, ni ternaire, ni `Optional`, ni `BffError`
    (`requestsHaveNoLogic`) ; un texte facultatif passe par `OptionalTextRules.of(texte, Vo::new)` (`shared`), un
    format se valide dans un value object (`SuspensionTerm`), une valeur par défaut
    vit dans le domaine (fabrique `of(…)` d'une requête du BFF, `XxxRules` qui compose une recherche, commande :
    `CreateBotRoomCommand` prend `NORMAL` sans difficulté). Une réponse REST est un record de `in/api/response` (ou un
    query model), **jamais une `Map`** ;
  - `out/` (`@SecondaryAdapter`, nommés `XxxAdapter`, `secondaryAdaptersAreNamedAdapter`) : seuls ces adaptateurs connaissent `QueryGateway`, `CommandGateway` et
    `QueryBus`, S3, ImageIO ou Jackson. Une transaction (`@Transactional`) se déclare dans
    l'adaptateur de persistance. Persistance : `out/persistence/{entity/XxxJpaEntity, mapper/XxxJpaEntityMapper
    (seule classe qui connaît agrégat et entité : `toEntity` remplit tous les champs, `toAggregate` passe par
    `restore`), repository/XxxJpaRepository, adapter/XxxRepositoryAdapter}`.
- Entre contextes : on n'utilise d'un autre contexte **que son domaine et ses cas d'usage** (`application/port/in` ;
  modèle, identifiants, commandes, query models), jamais ses ports sortants ni ses adaptateurs
  (`contextsMeetThroughTheirDomainOrUseCases`) : un contexte qui lit chez un service possède son propre port et son
  adaptateur (`PlayerReadPort` de topic, `LeaderboardReaderPort`). Un contexte ne porte que son
  concept : il ne connaît ni le vocabulaire ni les identifiants propres à un autre contexte, et un autre contexte
  apprend ce qui le concerne par ses cas d'usage et ses événements (`handler/event`). Pas de cycle. Le noyau
  `shared` est libre d'accès.
- Tous les contextes appliquent ces règles, `session` servant de référence.

### Contextes

| Contexte | Rôle | Agrégat |
|---|---|---|
| `shared` | `BffError`/`BffProblem` (statut HTTP de la catégorie par `ProblemHttpStatus` du SDK, sauf statut propre d'une entrée : `409` de conflit de version, `413`, `503`), chaînes de sécurité (`ShareSecurityConfiguration` @Order 1, `PublicApiSecurityConfiguration` @Order 2, `AdminSecurityConfiguration`, `AdminRole`), `BffProblemExceptionHandler` (ce que le BFF ajoute au gestionnaire du SDK : statut propre d'un `BffProblem`, cible supprimée, délai du bus en `503 urn:joutio:bff:upstream:timeout`), horloge, `SessionSubscriptions<K>` (abonnements STOMP des sessions à une clé, marque d'une session terminée ; fil, canal de jeu), `SharedStreams<K>` (flux partagés par clé sur le pod, comptés par références, fermés après un délai ; fil et canal de jeu) ; modèle commun aux contextes : `SearchRules` (recherche du SDK) | — |
| `report` | signalement d'un joueur, préparé pour `action/report` (`ReporterService` charge le `Reporter` pour `ReportPlayerCommand` par `ReporterPort` ; `ReporterAdapter` lit les cibles en `ReportTargets` : compte et profil chez identity et player, partie chez game ; l'instantané du joueur signalé ne garde que son pseudonyme) | `Reporter` (joueur connu et signalable, partie terminée qui les opposait) |
| `media` | dépôt d'images (normalisation, déclaration de droits, quotas) et administration du bucket (`MediaAssetService` : dépôt, relecture `ReadUploadedMediaQuery`, suppressions, purge des orphelins `PurgeMediaOrphansCommand`, lectures de la console par `MediaAdminController`, `/api/admin/media`) ; dépôt `MediaAssets`, inventaire du bucket par `MediaInventory` (`application/support`) ; purge des médias à la suppression d'un compte (`AccountDeletionMediaHandler`, groupe `account-deletion-bff`) | `MediaAsset` |
| `notice` | notifications de contenu illicite (formulaire public, limite par IP, champ piège) et décision motivée (`ContentNoticeService`) ; dépôt `ContentNotices` ; la file de la console sert `ContentNoticeEntry` (`SearchContentNoticesUseCase`, `ReadContentNoticeUseCase` avec `ReadContentNoticeQuery`, décompte `SummarizeContentNoticesUseCase`), par `ContentNoticeAdminController` (`/api/admin/content-notices`) | `ContentNotice` |
| `session` | les connexions STOMP et leurs abonnements aux canaux de présence, rien d'autre : agrégat enregistré `PlayerSessions` par joueur (version, `handle`/`apply`/`on`) et entité interne `SessionEntity` (`SessionIdentifier`, instance `HostIdentifier`, abonnements `SessionSubscription` = `SubscriptionIdentifier` STOMP + `SessionChannel`, instant de déconnexion) ; `SessionChannel` est la destination d'un canal de présence, l'écran d'un salon ou d'une recherche (`/user/queue/rooms/{id}`, `/user/queue/matchmakings/{id}`, `BffError.INVALID_SESSION_CHANNEL` sinon), sans savoir à qui il appartient ; `SessionRules` (préfixes, grâce de déconnexion de 10 s) ; commandes scellées `PlayerSessionsCommand` (`Open`, `SubscribeChannel`, `UnsubscribeChannel`, `Disconnect`, `Close`, `AbandonSessions`) et commandes de maintenance (`RenewHostLeaseCommand`, `AbandonHostCommand`, `AbandonExpiredHostsCommand`, une par cas d'usage : `RenewHostLeaseUseCase`, `AbandonHostUseCase`, `AbandonExpiredHostsUseCase`) ; événements scellés `PlayerSessionsEvent` (`SessionOpenedEvent` avec `openSessions`, `ChannelSubscribedEvent` avec `subscribedAt` et `heldBefore`, `ChannelUnsubscribedEvent` avec `unsubscribedAt` et `stillHeld`, `SessionDisconnectedEvent`, `SessionClosedEvent` avec `openSessions` et `releasedChannels`) ; `SessionService` suit la boucle commune (`AggregateCommandLoop`) sur le dépôt `Sessions` (`PlayerSessionsRepositoryAdapter` : version contrôlée, conflit en `AGGREGATE_VERSION_CONFLICT`) et publie par `SessionEventPort` (`SessionEventAdapter`, événements Spring) ; `SessionStompListener` traduit les trames en commandes (seuls les abonnements aux canaux de présence ; déconnexion puis `CloseSessionCommand` planifiée après la grâce, que l'agrégat juge) ; `SessionMaintenanceScheduler` déclenche le bail (`HostLeasePort`/`HostLeaseAdapter`, table `pod_lease`) et l'abandon des sessions d'une instance (la sienne au démarrage et à l'arrêt, celles des baux expirés) ; `CheckChannelSubscriptionUseCase` lu par la présence | `PlayerSessions` (`SessionEntity`) |
| `account` | le compte et le joueur connecté : `SessionPlayer` (value object du domaine : identifiant, rôle `ADMIN` du jeton, état du compte `SessionStanding`, suspension, Premium effectif), `SessionCredentials`, `ResolveSessionPlayerUseCase` (attend le compte) et `ReadCurrentSessionPlayerUseCase` (compte déjà reçu), tous deux dans `SessionPlayerService`, avec une requête datée par l'adaptateur (`ResolveSessionPlayerQuery`, `ReadCurrentSessionPlayerQuery`), construit depuis les `SessionCredentials` fournies par son adaptateur de sécurité (`SessionTokens`, seul lecteur de `SecurityHelper`) et le compte suivi (`ActiveAccountAdapter` : un abonnement `GetUserQuery` par joueur actif, port `ActiveAccountPort`) ; `CurrentUserExistsFilter`/`SessionPlayerArgumentResolver` (`in/security`, câblés par `AccountWebConfiguration`) sont les adaptateurs entrants de sécurité ; `AccountChannelConfiguration` (`in/websocket`) abandonne le `SUBSCRIBE` STOMP d'un compte non autorisé (au `CONNECT`, le joueur n'est pas encore posé : l'intercepteur d'authentification du SDK passe après ceux du BFF) ; suppression du compte (`AccountDeletionService` : code par e-mail, puis `DeleteAccountUseCase` vérifie le code et supprime ; `IdentityAccountAdapter.delete` répond une fois la suppression projetée, abonnement à `GetUserQuery` ouvert avant la commande, 5 s au plus) ; le handler de purge des médias à la suppression (`AccountDeletionMediaHandler`, groupe `account-deletion-bff`) vit dans `media` | — |
| `share` | pages `go.joutio.com` (`SharePageService` : `ReadProfileSharePageUseCase`, `ReadTopicSharePageUseCase`, `ReadRoomSharePageUseCase`, requêtes `Read*SharePageQuery`, celle du profil datée par `ShareLinkController` ; le query model `SharePage` juge ce qui est public) et fichiers `.well-known` | — |
| `telemetry` | erreurs client (types bornés, débit par joueur), compteur Micrometer `joutio.client.errors` et journal `client_error` | — |

### Composition

| Paquet | Rôle |
|---|---|
| `action/challenge` | défis nominatifs et revanches ([parties](../../docs/api/parties.md#défis)) : `ChallengeController` (`/api/challenges` : `POST` lance, `201 { challengeId }` ; `PUT /{id}/acceptance`, `PUT /{id}/refusal`, `POST /{id}/reminders`, `DELETE /{id}`, `204`) envoie les `ChallengeCommand` de matchmaking par le `CommandGateway`. Le BFF nomme le défi lancé ; le défi accepté attend son salon, ouvert par matchmaking, et l'écran Défis le suit (`accepted`). Matchmaking juge le reste, et son refus est traduit par le SDK (`404`, `409`, `429`) |
| `action/room` | salons ([parties](../../docs/api/parties.md#salles)) : `RoomController` (`/api/rooms` : `POST { topicId, type: SHARED\|BOT, difficulty? }`, `201 { roomId }` et `Location` = l'écran, `CreateRoomRequest` rend la famille scellée `RoomCommand` ; `DELETE /{id}`, `POST /{id}/reminders`, `204`) |
| `action/matchmaking` | recherche d'adversaire : `MatchmakingController` (`/api/matchmakings` : `POST { topicId }`, `201 { matchmakingId }` et `Location` = l'écran ; `DELETE /{id}`, `204`) |
| `action/game` | duel : `GameController` (`/api/games` : `PUT /{gameId}/rounds/{round}/answer { choice, clientElapsedMs? }`, `round` de 1 à 7 ; `PUT /{gameId}/forfeit` ; `204`) |
| `action/profile` | profil public ([joueurs](../../docs/api/joueurs.md#profil)) : `ProfileController` (`PUT /api/me/profile/pseudonym` ; `PUT` · `DELETE /api/me/profile/{bio,country,banner}`, `DELETE` envoie une valeur nulle ; `204`), un `UpdatePlayer*Request` par commande ; `GET /api/pseudonyms/{pseudonym}/availability` relaie `PseudonymAvailability` |
| `action/locker` | casier ([joueurs](../../docs/api/joueurs.md#casier)) : `LockerController` (`PUT` · `DELETE /api/me/locker/{avatar,title}`, `204`), `WearAvatarRequest`, `WearTitleRequest` ; player juge l'accès d'un style et le titre atteint |
| `action/relation` | suivis et blocages ([joueurs](../../docs/api/joueurs.md#suivis-et-blocages)) : `RelationController` (`PUT` · `DELETE /api/me/following/{playerId}` et `/api/me/blocks/{playerId}`, `204`) |
| `action/topic` | suivi d'un sujet ([sujets](../../docs/api/sujets.md#suivre-un-sujet)) : `TopicFollowController` (`PUT` · `DELETE /api/me/followed-topics/{topicId}`, `204`) ; player rend le suivi idempotent |
| `action/account` | compte ([compte](../../docs/api/compte.md#compte-et-réglages)) : `AccountController` (`PUT /api/me/account/birth-date`, `UpdateBirthDateRequest` ; `POST /api/me/deletion { code }`, `ConfirmAccountDeletionRequest`, par `DeleteAccountUseCase` du contexte `account` ; `204`) |
| `action/settings` | réglages privés : `SettingsController` (`PUT /api/me/settings/{language,auto-train}`, un `UpdatePlayer*Request` par commande ; `204`) |
| `action/notification` | boîte, catégories et appareils push ([compte](../../docs/api/compte.md#notifications)) : `NotificationController` (`PUT /api/me/notifications/{id}/read`, `PUT /api/me/notifications/read`, `DELETE /api/me/notifications/{id}`, `DELETE /api/me/notifications` ; `PUT` · `DELETE /api/me/notification-categories/{category}` ; `PUT /api/me/push-devices/{installationId}` (`RegisterPushDeviceRequest`) · `DELETE` ; `204`). `PushInstallation` lie l'installation du chemin et en valide la forme (`400`) ; notification juge le reste |
| `action/workshop` | atelier ([sujets](../../docs/api/sujets.md)) : `TopicWorkshopController` (`/api/topics` : `POST`, `201 { topicId }` et `Location` = Mon sujet, répondu une fois le sujet projeté dans l'atelier du créateur (`TopicReads.createdWorkshopTopic`, `ProjectionWatch` ouvert avant la commande) ; un champ par ressource, `PUT` · `DELETE` pour effacer description, bannière, pictogramme ; `PUT` · `DELETE /{id}/publication` ; `DELETE /{id}` ; membres) et `QuestionWorkshopController` (`POST /api/topics/{id}/questions`, `201 { questionId }` ; `/api/questions/{id}/…` : contenus par langue, bonne réponse, image, `approval`, `rejection`, `resubmission`, `reinstatement`, `archive` ; signalement `POST …/reports` ; `PUT …/reports/closure` clôt tous les signalements ouverts). Un `XxxRequest` par commande ; les corps indexés par enum (langue → contenu, choix → réponse) rendent un doublon impossible, sans règle de forme au BFF. Theme juge tout (droits, gel, plafonds, « Officiel » pour un administrateur) |
| `admin` | écrans et actions de la console ([admin](../../docs/api/admin.md)), sous `@PreAuthorize("hasRole('ADMIN')")` : `admin/user` (`AdminUserController`, `AdminUserService` : comptes cherchés par e-mail, id exact ou pseudonyme — 50 joueurs suggérés par player, puis leurs comptes —, file des signalés, dossier `AdminUserDossier` avec profil et cartes des signalants, suspension en heures, Premium en jours, résolution d'un signalement), `admin/question` (`AdminQuestionController`, `AdminQuestionService` : catalogue complet et file des signalées, lignes `AdminQuestionRow` avec le nom français du sujet, dossier avec les cartes des signalants, sujets des filtres, suspension manuelle), `admin/topic` (`AdminTopicController` : « Officiel », fermeture et réouverture). Paramètres de liste en `Admin…ScreenRequest` ; l'édition des questions passe par les actions de l'atelier, que theme ouvre au staff |
| `action/report` | signalement d'un joueur ([joueurs](../../docs/api/joueurs.md#signalement-dun-joueur)) : `ReportPlayerController` (`POST /api/players/{playerId}/reports`, `204`) fait préparer la commande d'identity par `ReportPlayerUseCase` (contexte `report`), puis l'envoie |
| `channel` | ce que déclenche l'abonnement à l'écran d'une partie ([parties](../../docs/api/parties.md#websocket)) : `ScreenChannel` (scellé : `Room`, `Matchmaking`, `Duel`) lit la destination `/user/queue/{rooms,matchmakings,games}/{id}`. `ScreenChannels` ouvre, par pod, par joueur et par écran, la requête d'abonnement du record chez son service (`upstream`) quand une session du joueur s'y abonne (événements de session Spring, `SessionSubscriptions` et `SharedStreams` de `shared`, sans délai de fermeture), et pousse l'état de l'écran (`RoomState`, `MatchmakingState` à son seul joueur, `DuelState` masqué, à ses deux joueurs, dans sa langue) par `convertAndSendToUser` ; un suivi qui perd ses fournisseurs se rouvre à délais croissants (1 s à 30 s). `RoomPresence` écoute les événements de session (`ChannelSubscribedEvent` sans `heldBefore` = entrée, `ChannelUnsubscribedEvent` sans `stillHeld` = sortie `LEFT` ou annulation `PLAYER_LEFT` d'une recherche, `releasedChannels` de `SessionClosedEvent` = sortie `OFFLINE`). L'entrée envoie `EnterRoomCommand(roomId, playerId)`, que matchmaking juge ; la salle est lue d'abord, attendue le temps de sa projection (`MatchmakingReads.projectedRoom` : celle d'un défi accepté naît après coup) ; un joueur qui a quitté l'écran entre-temps (`CheckChannelSubscriptionUseCase` de session) n'entre plus ; tout refus (`RoomRefusal`, relu des détails du bus) est poussé sur `/user/queue/room-presence`. Une salle ou une recherche purgées ne reçoivent pas de sortie. Avec `feed`, seul paquet de composition qui lit `screen` (les états des écrans) |
| `feed` | files personnelles du joueur. `PersonalQueue` : une file `/user/queue/<nom>` ouverte, par pod et par joueur, quand une de ses sessions sur ce pod s'y abonne (événements de session Spring : rien n'est rejoué au nouvel abonné), comptée par références (`SessionSubscriptions` et `SharedStreams` de `shared`), fermée 5 s après le dernier départ (désabonnement, `DISCONNECT`, fermeture abrupte), chaque valeur envoyée au joueur (`convertAndSendToUser`) ; `Reopening` rouvre une requête d'abonnement qui perd ses fournisseurs, à délais croissants (1 s à 30 s). `FeedSubscriptions` : le fil `/user/queue/feed` ([API](../../docs/api/README.md#fil-personnel--userqueuefeed)), des `FeedSignal { type, ids }` ; `FeedSources` fusionne les requêtes d'abonnement du joueur lues par `upstream` (compte, défis, salles, boîte, profil, réglages et préférences de notification, duel, activité, badges, titres, casier, suivis et blocages dont il est une partie (l'autre joueur en id), sujets suivis, parties, récompenses des parties, sujets de son atelier), chacune rouverte seule. `NotificationToasts` : les toasts `/user/queue/notifications`, chaque notification créée (`WatchNotificationsQuery`) assemblée en `NotificationItem` (`NotificationItems` de `screen/shared`) ; une notification qui ne s'assemble pas n'a pas de toast. Seuls `channel` et `feed` lisent `screen` (états et pièces poussés) |
| `presence` | `OnlinePresence` passe le joueur en ligne à sa première session (`openSessions` à 1) et hors ligne à la fermeture de la dernière (à 0), commande retentée tant que le routage du bus ne connaît pas player |
| `screen` | écrans assemblés ([écrans](../../docs/api/ecrans.md)), un dossier par écran : contrôleur `GET /api/screens/…`, service qui lance ses lectures en parallèle (une seconde vague, par lot, pour les joueurs et sujets affichés), record `<Écran>Screen` et son assemblage pur `of(…)`. `shell` (`ShellScreen` : non lues, pastille Défis, revanche reçue, parties en cours), `home` (`HomeScreen`, et `FollowedTopicsScreen` de l'onglet Suivis), `challenges` (`ChallengesScreen`, page suivante des reçus), `room` (`RoomScreen`, `RoomState`), `matchmaking` (`MatchmakingScreen`, `MatchmakingState`, lisible par son seul joueur), `duel` (`DuelScreen`, `DuelState`, `DuelRound` masquée selon le lecteur), `result` (`ResultScreen`, `ReviewRound`, `ResultParts` ; progression lue pour un duel entre humains seulement), `profile` (`ProfileScreen` et son donut `TopicsDonut`, `ProfileEditScreen`, page `PlayedTopicItem`), `avatar` (`AvatarScreen`), `streak` (`StreakScreen`, fenêtre `ActivityWindow`), `history` (`HistoryScreen`, recherche `HistorySearch`, `HistorySort`), `titles` (`TitlesScreen`, `TitleSort`), `player` (`PlayerScreen`, fiche vue par le lecteur), `social` (`SocialScreen`, `SocialTab`), `search` (`SearchScreen`), `topics` (`TopicsScreen`, recherche `TopicsSearch`, `TopicsScope`, `TopicsSort`), `topic` (`TopicScreen`, `TopicTitleItem` ; un sujet absent ou non publié : `404 urn:joutio:topic:notFound`), `leaderboard` (`LeaderboardScreen`, `LeaderboardHorizon` ; portée jugée par leaderboard, mois courant en UTC), `session` (`SessionScreen` : carte du joueur, `null` avant son profil, langue, Premium effectif ; service `SessionScreenService`, `SessionService` étant celui du contexte `session`), `notifications` (`NotificationsScreen`), `settings` (`SettingsScreen`, compte absent : `404 urn:joutio:user:notFound` ; `BlockedPlayersScreen`), `workshop` (atelier : `WorkshopScreen`, `NewTopicScreen`, `WorkshopTopicScreen`, `TeamScreen`, `TeamCandidatesScreen`, `WorkshopQuestionsScreen`, `QuestionEditorScreen`, `ModerationScreen`, `QuestionReportsScreen` ; trois services, `WorkshopService`, `WorkshopQuestionsService`, `QuestionReportsService` ; droits, actions, gel et plafonds servis par theme ; signalement inconnu : `404 urn:joutio:question:reportNotFound`). Un joueur sans profil sur la fiche ou l'édition : `404 urn:joutio:profile:notFound`. Les records poussés sur le canal de jeu (`…State`) sont assemblés du seul record du service. `shared` : `PlayerCard`, `DuelPlayerCard` (carte, Elo, pays ; le bot sans Elo) et `DuelPlayers` (cartes d'un écran de duel, profils par lot et duels des humains), `GameSeats` (places d'une partie vues par un joueur, `404 game:notFound` pour qui n'y joue pas), `QuestionView` (question dans la langue du joueur, repli FR), `AnswerView`, `TopicItem` (nom dans la langue du joueur, repli FR), `PlayerRooms` (salons du joueur qui attendent leurs joueurs), `ChallengeSearches` (recherches de défis des écrans : reçus en attente, envoyés, dernière revanche), `ScreenPages` (page demandée, en `PageRequest` du SDK ; `withContent` garde le total du service), `MatchItem` et `MatchRows` (lignes d'historique vues par le joueur : sujet, adversaire, issue, scores, XP et Elo gagnés), `TitleItem`, `EquippedTitleItem`, `PlayerRowItem` et `PlayerRows` (carte et présence, par lot), `MicahRewardItem` (badge qui débloque Micah, récompense, style porté), `MasteryItem` (maîtrise dans un sujet, aussi tirée par le Résultat), `LeaderboardRowItem` et `LeaderboardRows` (rang, carte et XP, profils par lot), `PremiumItem` (Premium effectif et échéance), `NotificationItem` et `NotificationItems` (acteurs, sujets et langue lus par lot ; boîte et toast). Une liste paginée se lit page par page chez son service (recherche du SDK), jamais découpée en mémoire |
| `upstream` | lectures chez les services, une classe par service, partagées par la composition : `PlayerReads` (profil, profils par lot, réglages, sujets suivis, suivi d'un sujet, popularité, présence et présences par lot, suivi, blocage, page de suivis, joueurs suggérés, casier, disponibilité d'un pseudonyme), `ProgressionReads` (duel, activité, récompense d'une partie, progression dans un sujet, badges, page de titres, page de sujets joués, XP des parties, récompenses), `TopicReads` (sujet, compteurs d'un sujet, tendances, page de cartes avec saisie libre, cartes par lot, carte d'un sujet, recommandés, facettes ; atelier vu par le lecteur : page de ses sujets, sujets à traiter, sujet, plafonds, nom déjà pris, page et détail des questions, questions signalées, fil et signalement ; veille de l'atelier sur la recherche « Mes sujets »), `MatchmakingReads` (recherche de défis, salles du joueur, salle, recherche d'adversaire), `GameReads` (partie, parties en cours, historique filtré, complétion d'un sujet, face-à-face), `LeaderboardReads` (page classée et rang du lecteur, portée jugée par leaderboard), `NotificationReads` (boîte, page de notifications, préférences ; veilles de la boîte, des préférences et des créations), `AccountReads` (compte chez identity, nul s'il n'existe pas ; veille du compte ; console : page des comptes, dossier, compteurs des signalements). `TopicReads` sert aussi la console : catalogue complet des questions, dossier d'une question, sujets du staff, compteurs des signalements. Les lectures par abonnement du fil et du canal de jeu (`watch…`) rendent un `Flux` des mises à jour sans la valeur initiale (`SubscriptionQueries.updates` : abonnement ouvert à la souscription, fermé à sa fin, perte des fournisseurs en erreur). Un identifiant venu d'un autre service passe par sa valeur ; le joueur connecté, par son `UserIdentifier` |

### Divers

- Le push mobile vit dans `joutio-notification`. Pas d'event store propre (seulement le token store Axon).

## Processing groups

| Groupe | Portée |
|---|---|
| `account-deletion-bff` | global : purge des médias à la suppression d'un compte (`AccountDeletionMediaHandler`, dans `media`) |

Seule consommation d'événements du BFF ([architecture](../../docs/architecture.md)). Les toasts suivent la requête
d'abonnement `WatchNotificationsQuery` du service notification (`feed/NotificationToasts`).

## Données propres

Tables :
- `media_asset` : déclaration de droits, sha256, quota, version optimiste ;
- `content_notice` : version optimiste ;
- `player_sessions` : racine des sessions d'un joueur (`player_id`, `version` optimiste, `updated_at`) ;
- `player_session` : une ligne par connexion STOMP (`session_id`, `player_id`, `host`, `disconnected_at`) ;
- `session_subscription` : abonnements d'une session à un canal de présence (`session_id`, `subscription_id`,
  `channel`) ;
- `pod_lease` : bail de vivacité d'une instance du BFF (`pod`, `last_seen_at`).

Schéma dans `V1__init_bff.sql` (migrations compressées à la remise à zéro de la prod du 2026-12-23).

## Configuration

| Préfixe | Rôle |
|---|---|
| `joutio.media.*` | bucket, quotas par joueur, `require-rights-declaration` |
| `joutio.share.*` | liens universels (image par défaut, App Store, Android) |
| `joutio.projection-grace` | attente de la projection d'une salle, d'une recherche ou d'une partie tout juste créée, par requête d'abonnement, avant le `404` de son écran ou le refus de l'entrée, et d'un sujet créé avant la réponse de sa création (5 s) |
| `joutio.session.renew-interval` | cadence de renouvellement du bail d'une instance (30 s) |
| `joutio.session.lease-expiry` | un bail non renouvelé depuis ce délai désigne un pod mort (90 s) : ses sessions sont fermées |

## Commandes

```bash
mvn -pl joutio-bff-infrastructure test     # avant tout commit (ArchitectureTest compris)
```

## Écrans, actions et contrats

- Un écran est un record du BFF assemblé par son service de composition, jamais un relais brut : le BFF désérialise
  les records `@QueryModel` des services et les compose (cartes de joueur, noms de sujets, langue du lecteur).
- Une action est une route REST dont le `*Request` produit la commande (`toCommand`) ; le service propriétaire juge.
  Aucune commande ne porte d'instant : le handler du service le fixe.
- Les droits sur un sujet ou une question, les plafonds du plan et le rôle d'administrateur sont jugés par theme
  depuis le seul `requesterId` : le BFF ne prépare ni Premium ni plafond. Une création demande « Officiel » quand le
  jeton porte le rôle `ADMIN` ; theme le refuse à qui n'est pas staff.
- Contrats springdoc, dans `src/test/.../contract` : `ApiContractTest` écrit `target/openapi.json`, jointe à chaque
  release (`release.yml`) : contrôleurs appelés par les apps joueur (`ClientApiControllers` : paquets `screen` et
  `action`, médias, code de suppression, notification de contenu, horloge, télémétrie), plus les records poussés par
  STOMP qu'aucune route ne décrit (`FeedSignal`, `RoomPresence.Refusal`, `PushedRecords`). `AdminApiContractTest`
  écrit `target/openapi-admin.json`, jointe aussi, pour la console (`AdminApiControllers` : paquet `admin`, `MediaAdminController`,
  `ContentNoticeAdminController`). Configuration commune `OpenApiContract` (`@OpenApiSlice`) : dépendances des
  contrôleurs simulées sans liste (`ControllerDependencyMocks`), règles de schéma (`SingleValueConverter`,
  `EnumKeyMapConverter` : une map à clés d'enum décrite par ses clés, `SchemaNames`, `RecordNullability`).

## Pièges

- Pins des `*-domain` : les releases des fournisseurs passent avant le bump ici
  ([contrats](../../docs/backend/contrats-et-build.md#versions-et-releases)) ; une valeur d'enum inconnue arrive en
  `null`.
- Les réponses `401`/`403` de `CurrentUserExistsFilter` doivent porter les en-têtes CORS.
- Aucun `.get()` ni `.join()` bloquant sur un thread HTTP : chaîner les futurs. `CurrentUserExistsFilter` résout le
  joueur par `ResolveSessionPlayerUseCase` (un abonnement `GetUserQuery` par joueur actif, fermé après 10 min
  sans requête) et suspend la première requête d'un joueur (servlet async) jusqu'à la valeur initiale ; ensuite,
  `ReadCurrentSessionPlayerUseCase` (contrôleurs, STOMP) ne lit que le compte déjà reçu, sans attendre (non vérifié :
  sans Premium).
- Le joueur connecté ne se lit jamais par `SecurityHelper` hors de `account/infrastructure/in`
  (`securityHelperOnlyInAccount`) : un contrôleur prend un paramètre `SessionPlayer`, un adaptateur STOMP passe par
  `ReadCurrentSessionPlayerUseCase`. Le Premium du joueur connecté vient de `SessionPlayer` ; celui d'un autre joueur
  ne s'affiche que par son profil public (`PlayerCard`) et ne se juge jamais dans le BFF (les services le recopient
  côté commande).
- Une nouvelle erreur du BFF est une entrée de `BffError`, jamais une classe d'exception, levée par un value object
  ou un agrégat ; une nouvelle exception technique s'ajoute à `TECHNICAL_RAISERS` avec sa justification.
- Aucun cache de lecture : une préparation interroge le service propriétaire (en parallèle, `thenCombine`). Seul
  `ActiveAccountAdapter` (contexte `account`) tient le compte des joueurs actifs.
- Écarts connus avec les règles : `make backlog REPO=joutio-bff TYPE=dette`.
