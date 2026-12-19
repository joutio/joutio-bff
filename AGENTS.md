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

Un seul module Maven, découpé par **contexte propre au BFF** :
`com.joutio.bff.<contexte>.{domain,application,infrastructure}`. Types et stéréotypes jMolecules, **sans agrégat
Axon**. Tout est vérifié par `ArchitectureTest` (règles jMolecules DDD, couches, domaine et application sans framework,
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
    variantes sont des records `ValueObject` (`PresenceChannel` de room : `RoomChannel`, `MatchmakingChannel`), enums,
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
    `orphans()`). Le catalogue en est exempté : ses ports (`ReadQueryUseCase`, `SendCommandUseCase`…) résolvent une
    déclaration par son nom ;
  - **aucune horloge dans l'application** : l'instant d'une commande ou d'une lecture qui en dépend (suspension d'un
    compte, page de partage) est posé par l'adaptateur entrant, qui injecte le bean `Clock` de
    `shared/infrastructure/config/ClockConfiguration` (`clock.instant()`), puis porté par la commande ou la requête ;
  - `port/out/XxxPort` (`@SecondaryPort`) : stockage, autre service… Les ports vivent dans
    l'application (le BFF ouvre la voie ; les services suivront) : ils manipulent les éléments du domaine (value objects,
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
  - `handler/event/<Source>EventHandler` : la réaction d'un contexte aux événements d'un autre contexte du BFF
    (`room/application/handler/event/SessionEventHandler`) : une méthode `on(XxxEvent)` par événement
    (`@DomainEventHandler` jMolecules), qui lit les éléments factuels de l'événement et appelle les cas d'usage de son
    contexte. Elle ne relit pas l'état de l'émetteur quand l'événement peut porter le fait ;
  - `support/` : fonctions pures sur les agrégats que le domaine ne peut pas connaître (`MediaInventory` :
    orphelins, usage par joueur, lectures de la console) ;
  - aucune règle hors d'un agrégat ou d'un value object : pas de package `policy/` (`noPolicyPackage`). Une
    `BffError` (ou un `*Problem` d'un service) ne se lève que dans `domain/` ou `application/aggregate/`
    (`businessErrorsInDomain`) ; hors d'eux, seules les classes de `ArchitectureTest.TECHNICAL_RAISERS`, chacune avec
    sa justification : `404` de relais (ressource absente chez son propriétaire), mécanique du catalogue (inconnu,
    `403`), lecture de l'entrée (corps, paramètres, fichier), dépendance indisponible (S3, références média, délai du
    bus), refus d'identity ou de matchmaking relayé, limite de débit des notifications de contenu, conflit de version
    d'un agrégat enregistré (adaptateur de persistance).
- Agrégat de préparation (`Duelist`, `RoomEntrant`, `Author`, `ProfileCustomization`, `Reporter`) : sans table ni
  version, il n'est pas enregistré. Il suit le même gabarit que l'agrégat enregistré, sans événement :
  - ses commandes sont les variantes d'une interface scellée `<Concept>Command` (`DuelistCommand`, `AuthorCommand`,
    `ProfileCustomizationCommand`, `ReporterCommand` ; `RoomEntrant` juge `EnterRoomCommand`), qui portent le joueur
    et l'instant ;
  - le port sortant le **charge pour la commande** (`DuelistPort.duelist(DuelistCommand)`,
    `RoomEntrantPort.entrant(EnterRoomCommand)`, `AuthorPort.author(AuthorCommand)`,
    `ProfileCustomizationPort.customization(…)`, `ReporterPort.reporter(ReporterCommand)`) : son adaptateur lit en
    parallèle, chez les propriétaires, son état et ce que vise la commande, rendu en value objects (`DuelTargets` :
    sujets, adversaires, parties d'origine, couvertures ; `EnteredRoom` ; `TopicPlan` et `TopicQuestions` ;
    `ReportTargets` : questions, joueurs, parties), et le rend construit par `restore(…)` dans un `CompletableFuture` ;
  - `handle(commande)`, synchrone, décide : il lève les `BffError` et les `404` d'une cible absente (adversaire sans
    profil, salle, question, compte, partie) et rend la commande du service propriétaire, datée de l'instant de la
    commande (ou le `Requester` de theme) ;
  - le service ne fait que `port.xxx(commande).thenApply(agrégat -> agrégat.handle(commande))`.
- `infrastructure/` :
  - `config/<Ctx>Configuration` (une par contexte) : câble les services de l'application par `@Bean` (`@Value`
    compris) ; les `XxxProperties` (`@ConfigurationProperties`) y vivent et
    construisent les value objects du domaine injectés dans les services (`DuelLimits`, `CreationLimits`,
    `MediaSettings`, `ShareDefaultImage`) ;
  - `in/` (`@PrimaryAdapter`) : contrôleurs, écouteurs STOMP, écouteurs d'événements Axon (`in/messaging/`),
    déclarations du catalogue. La lecture JSON et la validation (Jackson, Bean Validation, `DataBinder`) se font ici :
    le cas d'usage reçoit un objet déjà typé et validé. Ils n'injectent **que des
    ports entrants** (et, pour `in/event/<Source>EventListener`, le handler d'`application/handler/event` auquel
    l'`@EventListener` Spring transmet l'événement, sans rien d'autre). Un adaptateur entrant ne tient **ni règle ni
    état métier** : il traduit le transport (trame STOMP, minuterie, requête) en commande, avec ses identifiants et son
    instant ; un minuteur ou un scheduler ne fait que déclencher une commande que l'agrégat juge. Tout ce qui entre (corps d'une commande, paramètres d'URL d'une lecture) est un record
    `XxxRequest` **de premier niveau** dans le sous-package `request/` de son adaptateur
    (`in/declaration/<contexte>/request/`, `in/api/request/`), jamais imbriqué, **nommé d'après ce qu'il produit** :
    une seule méthode, `toCommand(…)` renvoyant `XxxCommand` ou `toQuery(…)` renvoyant `XxxQuery` (commande ou
    requête d'un service, ou du BFF), `Xxx` étant le nom exact de la commande ou de la requête
    (`RoomCommand.AcceptRoomInvitationCommand` ← `AcceptRoomInvitationRequest`, `GameQuery.GetPlayerHistoryQuery` ←
    `GetPlayerHistoryRequest`, `BrowseTopicsQuery` ← `BrowseTopicsRequest`) ; un Request par commande ou requête,
    aucun corps partagé, aucun `*Params`, aucun accesseur ajouté (la déclaration lit un champ du record si elle doit
    préparer avant de construire). Une partie d'un corps est un record `*Input` (`QuestionContentInput`). Une
    déclaration sans entrée client (`Void`, `NoParams`) n'a pas de Request. Leur nom simple est unique dans le BFF
    (c'est le nom du schéma du contrat). **Un Request n'a pas de logique** : Bean Validation, construction
    d'identifiants et de value objects, ni `if`, ni ternaire, ni `Optional`, ni `BffError`
    (`requestsHaveNoLogic`) ; un texte facultatif passe par `OptionalTextRules.of(texte, Vo::new)` (`shared`), un
    format se valide dans un value object (`TitleKey`, `ActivityWindow`, `SuspensionTerm`), une valeur par défaut
    vit dans le domaine (fabrique `of(…)` d'une requête du BFF, `XxxRules` qui compose une recherche, commande :
    `CreateBotRoomCommand` prend `NORMAL` sans difficulté). Une réponse REST est un record de `in/api/response` (ou un
    query model), **jamais une `Map`** ;
  - `out/` (`@SecondaryAdapter`, nommés `XxxAdapter`, `secondaryAdaptersAreNamedAdapter`) : seuls ces adaptateurs connaissent `QueryGateway`, `CommandGateway` et
    `QueryBus`, S3, ImageIO ou Jackson (`ProfileCustomizationAdapter`). Une transaction (`@Transactional`) se déclare dans
    l'adaptateur de persistance. Persistance : `out/persistence/{entity/XxxJpaEntity, mapper/XxxJpaEntityMapper
    (seule classe qui connaît agrégat et entité : `toEntity` remplit tous les champs, `toAggregate` passe par
    `restore`), repository/XxxJpaRepository, adapter/XxxRepositoryAdapter}`.
- Entre contextes : on n'utilise d'un autre contexte **que son domaine et ses cas d'usage** (`application/port/in` ;
  modèle, identifiants, commandes, query models), jamais ses ports sortants ni ses adaptateurs
  (`contextsMeetThroughTheirDomainOrUseCases`) : un contexte qui lit chez un service possède son propre port et son
  adaptateur (`RoomEntrantPort`, `PlayerReadPort` de topic, `LeaderboardReaderPort`). Un contexte ne porte que son
  concept : il ne connaît ni le vocabulaire ni les identifiants propres à un autre contexte, et un autre contexte
  apprend ce qui le concerne par ses cas d'usage et ses événements (`handler/event`). Pas de cycle. Le noyau
  `shared` est libre d'accès.
- Tous les contextes appliquent ces règles, `session` servant de référence. Le catalogue en est exempté : ses
  déclarations sont du câblage (nom, type d'entrée, fabrique), dont la mauvaise forme est une erreur de programmation
  refusée au démarrage par une exception standard, et ses ports entrants résolvent une déclaration par son nom.

### Contextes

| Contexte | Rôle | Agrégat |
|---|---|---|
| `shared` | `BffError`/`BffProblem`, chaînes de sécurité (`ShareSecurityConfiguration` @Order 1, `PublicApiSecurityConfiguration` @Order 2, `AdminSecurityConfiguration`, `AdminRole`), `BffProblemExceptionHandler` (délai du bus en `503 urn:joutio:bff:upstream:timeout`), horloge, `TopicChannelConfiguration` ; modèle commun aux contextes : `SearchRules` (recherche du SDK), `GameRules` (partie introuvable) | — |
| `catalog` | **relais et validation d'entrée seulement** : déclarations pures des requêtes, lectures et commandes (sans Axon ni Jackson ; `catalog/domain/declaration` et `in/declaration/**` avec leurs `request/`), `QueryService`/`ReadService`/`CommandService`, `CatalogBusPort`, contrôleurs `/api/queries` et `/api/commands`, pont STOMP. Aucune règle métier : une préparation appelle le port entrant d'un contexte de fonctionnalité (`catalogForwardsOnly`) | — (aucun état persistant) |
| `room` | salles et appariement : `DuelistService` (`create-challenge`, `create-room`, `create-bot-room`, `enter-matchmaking`) charge le `Duelist` pour sa commande scellée `DuelistCommand` par `DuelistPort` (`DuelistAdapter` : player, progression, theme, identity, matchmaking et game, cibles en `DuelTargets`), gardes et quotas de duels (`joutio.duel.limits.*`) ; présence (`RoomPresenceService` : `EnterRoomUseCase`, `LeaveRoomUseCase`, `CancelMatchmakingUseCase`, commandes datées par l'appelant) depuis les événements de session (`SessionEventHandler`, `application/handler/event`, appelé par `SessionEventListener` de `in/event` : `ChannelSubscribedEvent` sans `heldBefore` = entrée, `ChannelUnsubscribedEvent` sans `stillHeld` = sortie `LEFT`, `releasedChannels` de `SessionClosedEvent` = sortie `OFFLINE` ; annulation `PLAYER_LEFT` pour une recherche ; instants repris des événements ; room reconnaît ses canaux dans les `SessionChannel` par `PresenceChannel.of` (`RoomChannel(RoomIdentifier)`, `MatchmakingChannel(MatchmakingIdentifier)`, `domain/model`) ; l'entrée est une commande idempotente côté matchmaking) ; l'entrée charge le `RoomEntrant` par `RoomEntrantPort` (`RoomEntrantAdapter` : salle chez matchmaking, puis en parallèle sujet chez theme, blocages, profil et réglages chez player, Elo et XP du sujet chez progression) ; salle encore inconnue réessayée à délais croissants (`RoomRules.entryRetryDelays`, de 150 ms à 1 s) pendant `joutio.room-presence.not-found-grace` (5 s, `CompletableFuture.delayedExecutor`) tant que le joueur reste sur l'écran (`CheckChannelSubscriptionUseCase` de session, avec le canal du `RoomChannel`), puis refus `RoomRefusal` poussé sur `/user/queue/room-presence` par `RoomRefusalPort`, `RoomRefusalAdapter` ; un refus de matchmaking revient du bus rétabli en problème par `MatchmakingCommandAdapter` | `Duelist` (défi, revanche, salon partagé, salle bot, recherche ; seul juge du blocage d'un défi), `RoomEntrant` (entrée : salle connue, sujet jouable sauf partie lancée, aucun blocage avec qui a partagé le salon, profil) |
| `topic` | sujets et atelier : `AuthorService` charge l'`Author` pour sa commande scellée `AuthorCommand` (`CreateTopicCommand`, `CreateQuestionCommand`, `PublishTopicCommand`, `EditTopicCommand`, `EditQuestionCommand`, `ReturnQuestionCommand`) par `AuthorPort` (`AuthorAdapter` : plan du sujet visé et ses questions) et rend la commande de theme ou le `Requester` signé ; plafonds du plan du créateur et gel (`joutio.creation.limits.*`) ; demandeur seul (`ReadRequesterUseCase`, `ReadRequesterQuery`) ; Premium d'un autre joueur (`MemberPremiumService`, `ReadMemberPremiumQuery`, `MemberPremiumPort`/`MemberPremiumAdapter`, `GetUserEntitlementsQuery`) ; lectures préparées `topics`, `topic-facets` (`TopicBrowsingService`), `suggestions` (`SuggestionService`), `editor-questions` (`EditorQuestionService`) ; joueurs suggérés et sujets suivis lus par son `PlayerReadPort` (`PlayerReadAdapter`) | `Author` (demandeur, créations, publication, modifications, plafonds) |
| `player` | profil : avatar et titre porté (`ProfileCustomizationService` charge la `ProfileCustomization` pour sa commande scellée `ProfileCustomizationCommand` par `ProfileCustomizationPort` ; `ProfileCustomizationAdapter` lit récompenses et titres chez progression et le style nommé dans les options JSON de l'avatar ; clé de titre validée par `TitleKey`) ; garde de blocage `CheckPlayerBlockUseCase` (`PlayerBlockService`, relations lues par `PlayerBlockPort`, jugées par le value object `BlockRelations`) pour `follow-player`, que player ne refuse pas lui-même en cas de blocage ; présence : `SessionEventHandler` (`application/handler/event`, appelé par `SessionEventListener` de `in/event`) lit le nombre de sessions des événements de session (`openSessions` à 1 dans `SessionOpenedEvent` = en ligne, à 0 dans `SessionClosedEvent` = hors ligne) et appelle `MarkPlayerOnlineUseCase`/`MarkPlayerOfflineUseCase` (`PlayerPresenceService`), qui envoient `MarkPlayerOnlineCommand`/`MarkPlayerOfflineCommand` à `joutio-player` via `PlayerPresencePort`/`PlayerPresenceAdapter` | `ProfileCustomization` (droit à l'avatar, titres) |
| `leaderboard` | classements : portée résolue pour le lecteur (`LeaderboardScopeService`, abonnements et pays lus par `LeaderboardReaderPort`), `topic-leaderboard` et `topic-rank` (`TopicLeaderboardService`) | — |
| `report` | signalements de question et de joueur (`ReporterService` charge le `Reporter` pour sa commande scellée `ReporterCommand` par `ReporterPort` ; `ReporterAdapter` lit les cibles en `ReportTargets` : question et sujet chez theme, compte et profil chez identity et player, partie chez game), emplacement d'un signalement de question (`LocateQuestionReportUseCase`) et lecture d'un signalement pour son traitement (`ReadQuestionReportUseCase`, `ReadQuestionReportQuery`, appelé par `TopicModerationCatalog`), tous deux dans `QuestionReportService` | `Reporter` (cible connue et permise, partie terminée et jouée par le signalant) |
| `moderation` | adaptateurs de la console : `TopicModerationCatalog`, `UserModerationCatalog`, `MediaAdminController`, `ContentNoticeAdminController` ; ils appellent les ports entrants des contextes concernés. Files et catalogues de la console en requêtes du BFF (`SearchQuestionsQuery`, `SearchQuestionReportsQuery`, `SearchUserReportsQuery`, qui composent la recherche relayée), catalogue des comptes (`SearchAdminUsersUseCase` : une sélection d'ids vide répond une page vide sans lire identity, `AdminUserPort`), durée d'une suspension (`SuspensionTerm`) | — |
| `media` | dépôt d'images (normalisation, déclaration de droits, quotas) et administration du bucket (`MediaAssetService` : dépôt, relecture `ReadUploadedMediaQuery`, suppressions, purge des orphelins `PurgeMediaOrphansCommand`, lectures de la console) ; dépôt `MediaAssets`, inventaire du bucket par `MediaInventory` (`application/support`) ; purge des médias à la suppression d'un compte (`AccountDeletionMediaHandler`, groupe `account-deletion-bff`) | `MediaAsset` |
| `notice` | notifications de contenu illicite (formulaire public, limite par IP, champ piège) et décision motivée (`ContentNoticeService`) ; dépôt `ContentNotices` ; la file de la console sert `ContentNoticeEntry` (`SearchContentNoticesUseCase`, `ReadContentNoticeUseCase` avec `ReadContentNoticeQuery`, décompte `SummarizeContentNoticesUseCase`) | `ContentNotice` |
| `session` | les connexions STOMP et leurs abonnements aux canaux de présence, rien d'autre : agrégat enregistré `PlayerSessions` par joueur (version, `handle`/`apply`/`on`) et entité interne `SessionEntity` (`SessionIdentifier`, instance `HostIdentifier`, abonnements `SessionSubscription` = `SubscriptionIdentifier` STOMP + `SessionChannel`, instant de déconnexion) ; `SessionChannel` est le nom d'un canal de présence (suffixe `/presence`, `BffError.INVALID_SESSION_CHANNEL` sinon), sans savoir à qui il appartient ; `SessionRules` (suffixe, grâce de déconnexion de 10 s) ; commandes scellées `PlayerSessionsCommand` (`Open`, `SubscribeChannel`, `UnsubscribeChannel`, `Disconnect`, `Close`, `AbandonSessions`) et commandes de maintenance (`RenewHostLeaseCommand`, `AbandonHostCommand`, `AbandonExpiredHostsCommand`, une par cas d'usage : `RenewHostLeaseUseCase`, `AbandonHostUseCase`, `AbandonExpiredHostsUseCase`) ; événements scellés `PlayerSessionsEvent` (`SessionOpenedEvent` avec `openSessions`, `ChannelSubscribedEvent` avec `subscribedAt` et `heldBefore`, `ChannelUnsubscribedEvent` avec `unsubscribedAt` et `stillHeld`, `SessionDisconnectedEvent`, `SessionClosedEvent` avec `openSessions` et `releasedChannels`) ; `SessionService` suit la boucle commune (`AggregateCommandLoop`) sur le dépôt `Sessions` (`PlayerSessionsRepositoryAdapter` : version contrôlée, conflit en `AGGREGATE_VERSION_CONFLICT`) et publie par `SessionEventPort` (`SessionEventAdapter`, événements Spring) ; `SessionStompListener` traduit les trames en commandes (seuls les abonnements aux canaux de présence ; déconnexion puis `CloseSessionCommand` planifiée après la grâce, que l'agrégat juge) ; `SessionMaintenanceScheduler` déclenche le bail (`HostLeasePort`/`HostLeaseAdapter`, table `pod_lease`) et l'abandon des sessions d'une instance (la sienne au démarrage et à l'arrêt, celles des baux expirés) ; `CheckChannelSubscriptionUseCase` lu par room | `PlayerSessions` (`SessionEntity`) |
| `account` | le compte et le joueur connecté : `SessionPlayer` (value object du domaine : identifiant, rôle `ADMIN` du jeton, état du compte `SessionStanding`, suspension, Premium effectif), `SessionCredentials`, `ResolveSessionPlayerUseCase` (attend le compte) et `ReadCurrentSessionPlayerUseCase` (compte déjà reçu), tous deux dans `SessionPlayerService`, avec une requête datée par l'adaptateur (`ResolveSessionPlayerQuery`, `ReadCurrentSessionPlayerQuery`), construit depuis les `SessionCredentials` fournies par son adaptateur de sécurité (`SessionTokens`, seul lecteur de `SecurityHelper`) et le compte suivi (`ActiveAccountAdapter` : un abonnement `GetUserQuery` par joueur actif, port `ActiveAccountPort`) ; `CurrentUserExistsFilter`/`SessionPlayerArgumentResolver` (`in/security`, câblés par `AccountWebConfiguration`) sont les adaptateurs entrants de sécurité ; `AccountChannelConfiguration` (`in/websocket`) abandonne le `SUBSCRIBE` STOMP d'un compte non autorisé (au `CONNECT`, le joueur n'est pas encore posé : l'intercepteur d'authentification du SDK passe après ceux du BFF) ; suppression du compte (`AccountDeletionService` : code par e-mail, confirmation datée par l'appelant, attente bornée de la projection `AwaitAccountDeletionUseCase`) ; le handler de purge des médias à la suppression (`AccountDeletionMediaHandler`, groupe `account-deletion-bff`) vit dans `media` | — |
| `share` | pages `go.joutio.com` (`SharePageService` : `ReadProfileSharePageUseCase`, `ReadTopicSharePageUseCase`, `ReadRoomSharePageUseCase`, requêtes `Read*SharePageQuery`, celle du profil datée par `ShareLinkController` ; le query model `SharePage` juge ce qui est public) et fichiers `.well-known` | — |
| `telemetry` | événements produit et erreurs client (allowlist, débit), compteurs Micrometer | — |

### Mécanique du catalogue (`catalog`)

- Requêtes : le catalogue des requêtes ([ADR 0002](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md)).
  `SubscribableQueryDeclaration` : une ressource, déclarée en bean,
  `SubscribableQueryDeclaration.of("game", key -> new GetGameQuery(…), Game.class)` : le
  record du domaine, puis le record entier à chaque changement ([avenant du 2026-12-10](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-10--la-valeur-entière-partout))
  (`game`, `room`, `matchmaking`, `topic`, `topic-popularity`, `topic-moderation`, `topic-follow`,
  `question-report-thread`, `profile`, `profile-settings`, `player-popularity`, `player-follow`, `player-block`,
  `account`, `user-status`, `presence`, `duel-progress`, `badge-progress`, `rewards`, `topic-progress`,
  `game-reward`, `notification-inbox`, `notification`). La déclaration ne connaît ni bus ni JSON : `CatalogBusAdapter`
  construit les types Axon et lit la version, les adaptateurs REST/STOMP écrivent le JSON brut.

  `QueryService` (`ResolveQueryUseCase`, `ReadQueryUseCase`) résout une destination et lit une valeur (`GET /api/queries/<requête>/{clé}`), avec `QueryValue<String>` dont le payload est le JSON brut. Les valeurs et mises à jour
  sont demandées par le `QueryBus` avec le record de contrat pour type de réponse, comme tout appelant Axon ; le BFF en
  relaie le JSON reçu du service (`BusSerializer#payloadJson` du SDK), sans désérialiser ni resérialiser le record ; la
  version est lue en flux par l'infrastructure (`RawJsonVersion`) et le JSON brut n'est enveloppé dans `RawValue` que
  dans les adaptateurs REST/STOMP (`QueryValueResponse`, `QuerySubscriptions`).
  `QueryDeclaration` : une lecture ponctuelle, `QueryDeclaration.one|list|page(nom, XxxRequest.class, Type.class)` puis
  `.query((session, params) -> params.toQuery(…))`
  (un relais) ou `.prepared(…)` (appel d'un port entrant d'un contexte de fonctionnalité, sans bloquer), `.admin()` ;
  `QueryController` lie les paramètres de l'URL au record et les valide (`ReadParamsBinder`), puis `ReadService`
  (`RunReadUseCase`) trouve la lecture (`404`/`403`) et l'envoie (`GET /api/queries/<nom>?…`).
- Commandes : `CommandDeclaration.of(nom, XxxRequest.class, (session, body) -> body.toCommand(session))`, déclarée en
  bean, ou `CommandDeclaration.prepared(…)` quand la commande demande une donnée préparée sans bloquer (le Premium du demandeur dans le
  `Requester` de theme, une limite du plan) ; toute fabrique reçoit le `SessionPlayer` (id, rôle `ADMIN`, Premium),
  `.admin()` réserve la commande aux administrateurs, `.then(…)` enchaîne une étape après l'envoi ;
  `CommandService` (`SendCommandUseCase`) trouve la commande et refuse une commande admin sans le rôle (`403`) ;
  `CommandController` lit et valide le corps (`CommandBodyReader`) ; le service prépare, envoie
  (`POST /api/commands/<nom>`) et renvoie `CommandResult { id }` (l'agrégat créé, sinon `null` ; l'effet d'une
  commande se lit dans les ressources qu'elle écrit). `CatalogBusAdapter` compte les refus des services
  (`joutio.commands.refused{command,type}`). Toutes les écritures des joueurs et de la console y passent (appareils push
  compris), sauf authentification, médias, télémétrie, contenus illicites et présence (STOMP).
- Déclarations : `catalog/infrastructure/in/declaration/<contexte>` (et `report`, `moderation`), une classe par
  contexte, ses `XxxRequest` dans son sous-package `request/` ; la déclaration ne fait qu'appeler
  `body.toCommand(session)` ou `params.toQuery(session)` (le `SessionPlayer`, ou un identifiant qui en est tiré),
  puis, pour une préparation, le port entrant du contexte concerné ;
  elle ne connaît jamais `QueryGateway`, `CommandGateway` ni `QueryBus` (`declarationsUseNoBus`, `catalog`, `report`
  et `moderation`). Le nom d'un schéma du contrat est le nom simple du record (`CreateChallengeRequest`).
- STOMP : `QueryChannelConfiguration` (accès aux requêtes avant le broker, suivi des abonnements après lui),
    `QuerySubscriptions` (pont : un `subscriptionQuery` par destination et par pod, compté par références, fermé 5 s
    après le dernier départ, dernière valeur renvoyée au nouvel abonné, valeur vide à la suppression, rouvert après la perte des
    fournisseurs ; les relais d'une session sont libérés au `DISCONNECT` **et** au `SessionDisconnectEvent` d'une fermeture
    de socket abrupte ; les trames d'une session sont traitées dans l'ordre (`preserveReceiveOrder`) et une session
    terminée garde une marque 1 min (`SessionSubscriptions`) pour qu'un `SUBSCRIBE` encore en file n'ouvre aucun relais ; gauges `joutio_bff_live_relays` / `joutio_bff_stomp_sessions`, timer `joutio_bff_live_relay_seconds`),
    `NotificationToasts` (même modèle pour `/topic/notifications/{userId}`, abonné à `WatchNotificationsQuery`, acteur
    retiré pour `QUESTION_REPORTED`, destinataire seul autorisé) et `QuerySender` (diffusion, ou envoi à un seul abonnement) ;
- Le push mobile vit dans `joutio-notification`. Pas d'event store propre (seulement le token store Axon).

## Processing groups

| Groupe | Portée |
|---|---|
| `account-deletion-bff` | global : purge des médias à la suppression d'un compte (`AccountDeletionMediaHandler`, dans `media`) |

Seule consommation d'événements du BFF ([architecture](../../docs/architecture.md)). Le toast
`/topic/notifications/{userId}` est relayé par `NotificationToasts` depuis la requête vivante `WatchNotificationsQuery`
du service notification.

## Données propres

Tables :
- `media_asset` : déclaration de droits, sha256, quota, version optimiste ;
- `content_notice` : version optimiste ;
- `player_sessions` : racine des sessions d'un joueur (`player_id`, `version` optimiste, `updated_at`) ;
- `player_session` : une ligne par connexion STOMP (`session_id`, `player_id`, `host`, `disconnected_at`) ;
- `session_subscription` : abonnements d'une session à un canal de présence (`session_id`, `subscription_id`,
  `channel`) ;
- `pod_lease` : bail de vivacité d'une instance du BFF (`pod`, `last_seen_at`).

Schéma dans `V1__init_bff.sql`, `V2__presence_session.sql`, `V3__drop_push.sql`, `V4__player_session.sql`,
`V5__session_channel.sql`, `V6__player_sessions.sql` (racine `player_sessions` et bail de pod), puis
`V7__session_subscriptions.sql` (instance et déconnexion portées par la session, abonnements `session_subscription` ;
`session_channel` et `session_owner` supprimées), puis `V8__aggregate_versions.sql` (version optimiste de
`content_notice` et `media_asset`).

## Configuration

| Préfixe | Rôle |
|---|---|
| `joutio.duel.limits.*`, `joutio.creation.limits.*` | quotas gratuit / Premium ([parties](../../docs/api/parties.md#salles), [sujets](../../docs/api/sujets.md#atelier-écriture)) |
| `joutio.media.*` | bucket, quotas par joueur, `require-rights-declaration` |
| `joutio.share.*` | liens universels (image par défaut, App Store, Android) |
| `joutio.room-presence.not-found-grace` | réessai de l'entrée dans une salle pas encore projetée (5 s) |
| `joutio.session.renew-interval` | cadence de renouvellement du bail d'une instance (30 s) |
| `joutio.session.lease-expiry` | un bail non renouvelé depuis ce délai désigne un pod mort (90 s) : ses sessions sont fermées |

## Commandes

```bash
mvn -pl joutio-bff-infrastructure test     # avant tout commit (ArchitectureTest compris)
```

## Requêtes et commandes

- **Une ressource = un bean `SubscribableQueryDeclaration`**, une lecture = un bean `QueryDeclaration`, une commande =
  un bean `CommandDeclaration`, déclarés par
  contexte (`infrastructure/in/declaration/`). Ni contrôleur, ni service relais, ni publisher, ni handler d'événements, ni cache, ni mapping pour les servir : le pont, `QueryService` et
  `CommandService` font le reste. Une déclaration n'injecte que des ports entrants (`XxxUseCase`) ; son corps porte
  `toCommand`, ses paramètres `toQuery`, et elle ne déclare aucun type imbriqué. Contrat : [api](../../docs/api/README.md#catalogue-requêtes-et-commandes).
- Le BFF relaie le record du service sans le transformer ; il ne compose rien.
- Un service d'`application/` implémente un cas d'usage qui porte une règle ou une donnée du BFF ; s'il ne fait que
  relayer, c'est une déclaration du catalogue.
- La règle d'accès (`Access` : `AUTHENTICATED`, `SELF`, `VIEWER` pour une clé `lecteur:cible`, `PARTY` pour l'une des
  deux parties d'une clé `a:b`) est évaluée sur le
  thread entrant STOMP : règle locale, **sans I/O**. Une requête sans règle est fermée à tous.
- La fabrique de `CommandDeclaration.of` ne fait aucun I/O ; celle de `CommandDeclaration.prepared` renvoie un futur,
  sans jamais bloquer.
  Une préparation plus lourde garde un handler dédié.
- Les droits sur un sujet ou une question sont vérifiés par theme, depuis le `Requester` : le BFF ne fait que préparer
  le Premium (`ReadRequesterUseCase`) ; pour un administrateur, `Requester.staff`, sans limite du plan. Une commande
  bornée par le plan du créateur passe par l'`Author` (`PublishTopicUseCase`, `EditTopicUseCase`,
  `EditQuestionUseCase`, `ReturnQuestionUseCase`), qui vérifie les plafonds et renvoie le `Requester`.
- Administration ([avenant du 2026-12-02](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-02--administration)) :
  lectures `.admin()` et commandes dans `TopicModerationCatalog` et `UserModerationCatalog`. Le BFF ne compose aucune lecture admin : la console
  ajoute pseudonymes et noms de sujets depuis les ressources. Seuls médias et contenus illicites, données du BFF, gardent
  des services REST.
- `CatalogContractTest` lit les beans des déclarations (`catalog`, `report`, `moderation`) et écrit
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
- Aucun `.get()` ni `.join()` bloquant sur un thread HTTP : chaîner les futurs. `CurrentUserExistsFilter` résout le
  joueur par `ResolveSessionPlayerUseCase` (un abonnement `GetUserQuery` par joueur actif, fermé après 10 min
  sans requête) et suspend la première requête d'un joueur (servlet async) jusqu'à la valeur initiale ; ensuite,
  `ReadCurrentSessionPlayerUseCase` (contrôleurs, STOMP) ne lit que le compte déjà reçu, sans attendre (non vérifié :
  sans Premium).
- Le joueur connecté ne se lit jamais par `SecurityHelper` hors de `account/infrastructure/in`
  (`securityHelperOnlyInAccount`) : un contrôleur prend un paramètre `SessionPlayer`, un adaptateur STOMP passe par
  `ReadCurrentSessionPlayerUseCase`. Le Premium du joueur connecté vient de `SessionPlayer` ; celui d'un autre joueur
  se lit chez identity : le créateur d'un sujet par l'`AuthorAdapter`, un membre d'équipe par `MemberPremiumPort`
  (`GetUserEntitlementsQuery`).
- Une nouvelle erreur du BFF est une entrée de `BffError`, jamais une classe d'exception, levée par un value object
  ou un agrégat ; une nouvelle exception technique s'ajoute à `TECHNICAL_RAISERS` avec sa justification.
- Aucun cache de lecture : une préparation interroge le service propriétaire (en parallèle, `thenCombine`). Seul
  `ActiveAccountAdapter` (contexte `account`) tient le compte des joueurs actifs.
- Écarts connus avec les règles : `make backlog REPO=joutio-bff TYPE=dette`.
