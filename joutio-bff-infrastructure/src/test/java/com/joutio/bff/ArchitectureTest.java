package com.joutio.bff;

import com.joutio.axon.test.JoutioArchitectureRules;
import com.joutio.bff.account.application.service.AccountDeletionService;
import com.joutio.bff.account.infrastructure.out.identity.IdentityAuthAdapter;
import com.joutio.bff.media.application.service.MediaAssetService;
import com.joutio.bff.media.infrastructure.in.api.MediaController;
import com.joutio.bff.media.infrastructure.out.image.ImageIoMediaImageNormalizerAdapter;
import com.joutio.bff.media.infrastructure.out.persistence.adapter.MediaAssetRepositoryAdapter;
import com.joutio.bff.media.infrastructure.out.storage.S3MediaStorageAdapter;
import com.joutio.bff.notice.application.service.ContentNoticeService;
import com.joutio.bff.notice.infrastructure.out.persistence.adapter.ContentNoticeRepositoryAdapter;
import com.joutio.bff.screen.matchmaking.MatchmakingService;
import com.joutio.bff.screen.player.PlayerService;
import com.joutio.bff.screen.profile.ProfileService;
import com.joutio.bff.screen.room.RoomService;
import com.joutio.bff.screen.settings.SettingsService;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.streak.ActivityWindow;
import com.joutio.bff.screen.topic.TopicService;
import com.joutio.bff.screen.workshop.QuestionReportsService;
import com.joutio.bff.session.infrastructure.out.persistence.adapter.PlayerSessionsRepositoryAdapter;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.bff.shared.infrastructure.in.api.BffProblemExceptionHandler;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.security.SecurityHelper;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.validation.constraints.AssertFalse;
import jakarta.validation.constraints.AssertTrue;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.architecture.cqrs.Command;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.archunit.JMoleculesDddRules;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Entity;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Le BFF a deux familles de paquets. <b>Hexagonal quand il possède une donnée</b> : un contexte
 * {@code com.joutio.bff.<contexte>.{domain,application,infrastructure}}, typé jMolecules, sans agrégat Axon, ses ports
 * dans {@code application/port}. <b>À plat quand il compose</b> ({@link #COMPOSITION} : écrans, actions, canal de
 * jeu, fil, présence, lectures chez les services) : un dossier par fonctionnalité, sans port ni cas d'usage. Les paquets forment un graphe
 * sans cycle ; on n'atteint un contexte hexagonal que par son domaine ou ses cas d'usage (ports entrants, modèles,
 * identifiants), la composition partage ses lectures par {@code upstream}, et le canal de jeu ({@code channel})
 * pousse les états des écrans ({@code screen}) ; le noyau {@code shared} ne dépend
 * d'aucun autre.
 */
@AnalyzeClasses(packages = "com.joutio.bff", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "com.joutio.bff.*.domain..";
    private static final String APPLICATION = "com.joutio.bff.*.application..";
    private static final String INFRASTRUCTURE = "com.joutio.bff.*.infrastructure..";
    private static final String REQUEST = "com.joutio.bff.*.infrastructure.in..request..";

    /** Les paquets de composition, à plat : ils assemblent des lectures et relaient des commandes, sans rien juger. */
    private static final String[] COMPOSITION = {
            "com.joutio.bff.action..",
            "com.joutio.bff.admin..",
            "com.joutio.bff.channel..",
            "com.joutio.bff.feed..",
            "com.joutio.bff.presence..",
            "com.joutio.bff.screen..",
            "com.joutio.bff.upstream.."};
    /** Ce qui pousse un état d'écran : le canal d'un écran, et les toasts du fil (un {@code NotificationItem}). */
    private static final Set<String> PUSHED_SCREEN_STATES = Set.of("channel", "feed");
    /** Les briques communes des écrans (cartes de joueur, pages), que les écrans de la console composent aussi. */
    private static final String SHARED_SCREEN_PARTS = "com.joutio.bff.screen.shared";

    private static final Set<String> COMPOSITION_ROOTS = Set.of("action", "admin", "channel", "feed", "presence", "screen",
            "upstream");

    /**
     * Les classes hors domaine et agrégat autorisées à lever une erreur, chacune pour une raison technique : 404 de
     * relais (ressource absente chez son propriétaire), lecture de l'entrée,
     * dépendance indisponible, traduction d'une erreur technique. Une règle métier n'y entre jamais : elle vit dans un
     * value object ou un agrégat.
     */
    private static final Map<Class<?>, String> TECHNICAL_RAISERS = Map.ofEntries(
            Map.entry(BffProblemExceptionHandler.class,
                    "traduction des erreurs techniques : corps trop gros, cible supprimée, délai du bus"),
            Map.entry(RoomService.class,
                    "404 de relais : salle absente"),
            Map.entry(MatchmakingService.class,
                    "404 de relais : recherche absente, ou d'un autre joueur"),
            Map.entry(GameSeats.class,
                    "404 de relais : partie absente, ou que le lecteur ne joue pas"),
            Map.entry(PlayerService.class,
                    "404 de relais : joueur sans profil"),
            Map.entry(SettingsService.class,
                    "404 de relais : compte absent chez identity"),
            Map.entry(TopicService.class,
                    "404 de relais : sujet absent ou non publié"),
            Map.entry(QuestionReportsService.class,
                    "404 de relais : signalement absent (lien d'une notification)"),
            Map.entry(ProfileService.class,
                    "404 de relais : profil pas encore écrit, à l'édition"),
            Map.entry(ActivityWindow.class,
                    "lecture des paramètres d'URL : fenêtre du calendrier inversée ou de plus d'un an (400)"),
            Map.entry(TopicReads.class,
                    "404 de relais : sujet absent"),
            Map.entry(AccountDeletionService.class,
                    "404 de relais (compte absent) et refus d'identity relayé (sans e-mail, aucun code à vérifier)"),
            Map.entry(IdentityAuthAdapter.class,
                    "refus du code par identity (4xx) relayé"),
            Map.entry(ContentNoticeService.class,
                    "notification absente (404) et limite de débit par adresse (429, anti-abus en mémoire du pod)"),
            Map.entry(MediaAssetService.class,
                    "objet ou ligne absents (404), vérification des références indisponible (503, échec fermé)"),
            Map.entry(MediaController.class,
                    "lecture du fichier envoyé (400)"),
            Map.entry(ImageIoMediaImageNormalizerAdapter.class,
                    "décodage de l'image (format non pris en charge, image illisible)"),
            Map.entry(S3MediaStorageAdapter.class,
                    "stockage S3 indisponible (503)"),
            Map.entry(PlayerSessionsRepositoryAdapter.class,
                    "conflit de version d'un agrégat enregistré (409), rejoué par la boucle des services"),
            Map.entry(ContentNoticeRepositoryAdapter.class,
                    "conflit de version d'un agrégat enregistré (409), rejoué par la boucle des services"),
            Map.entry(MediaAssetRepositoryAdapter.class,
                    "conflit de version d'un agrégat enregistré (409), rejoué par la boucle des services"));

    // Règles jMolecules et règles communes qui ne dépendent pas de la profondeur des packages.

    @ArchTest
    static final ArchRule jmolecules = JMoleculesDddRules.all();

    @ArchTest
    static final ArchRule conceptsOverPrimitives = JoutioArchitectureRules.conceptsOverPrimitives();

    @ArchTest
    static final ArchRule secondaryAdapters = JoutioArchitectureRules.secondaryAdapters();

    // Couches.

    @ArchTest
    static final ArchRule domainKnowsNoOuterLayer = noClasses().that().resideInAPackage(DOMAIN)
            .should().dependOnClassesThat().resideInAnyPackage(APPLICATION, INFRASTRUCTURE)
            .because("le domaine ne connaît ni l'application ni l'infrastructure");

    @ArchTest
    static final ArchRule applicationKnowsNoInfrastructure = noClasses().that().resideInAPackage(APPLICATION)
            .should().dependOnClassesThat().resideInAPackage(INFRASTRUCTURE)
            .because("l'application ne connaît pas l'infrastructure");

    @ArchTest
    static final ArchRule applicationIsFrameworkFree = noClasses().that().resideInAPackage(APPLICATION)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..",
                    "com.fasterxml..",
                    "org.axonframework..",
                    "jakarta..",
                    "io.micrometer..")
            .because("l'application n'importe aucun framework : JDK, jMolecules, slf4j, jspecify, *-domain des "
                    + "services et types du SDK seulement ; le câblage vit dans infrastructure/config");

    @ArchTest
    static final ArchRule domainIsFrameworkFree = noClasses().that().resideInAPackage(DOMAIN)
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..")
            .because("un domain/ n'importe ni Spring ni JPA");

    @ArchTest
    static final ArchRule domainKnowsNoFrameworkNorSdkInfrastructure = noClasses().that().resideInAPackage(DOMAIN)
            .should().dependOnClassesThat(DescribedPredicate.describe(
                    "a framework type or SDK infrastructure outside the search API",
                    type -> {
                        String name = type.getName();
                        if (name.startsWith("com.joutio.microservice.core.infrastructure.")) {
                            return !(name.startsWith("com.joutio.microservice.core.infrastructure.in.api.request.")
                                    || name.equals("com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse"));
                        }
                        return name.startsWith("org.axonframework.")
                                || name.startsWith("com.fasterxml.jackson.")
                                || name.startsWith("io.micrometer.")
                                || name.startsWith("jakarta.");
                    }))
            .because("un domain/ n'importe ni bus, ni JSON, ni infrastructure du SDK ; seule l'API de recherche du SDK "
                    + "(SearchRequest/SearchResponse) est admise");

    // Types du domaine.

    @ArchTest
    static final ArchRule aggregates = classes().that().areAssignableTo(AggregateRoot.class).and().areNotInterfaces()
            .should().resideInAPackage("com.joutio.bff.*.application.aggregate..")
            .andShould().notBeAnnotatedWith(Aggregate.class)
            .because("un agrégat du BFF est une racine jMolecules de la couche application, jamais un agrégat Axon ; "
                    + "ses ports, de la même couche (application/port), peuvent le manipuler");

    @ArchTest
    static final ArchRule aggregatesAreNamedAfterTheirConcept = noClasses().that().resideInAPackage("com.joutio.bff..")
            .should().haveSimpleNameEndingWith("Aggregate")
            .orShould().haveSimpleNameEndingWith("Snapshot")
            .because("un agrégat porte le nom de son concept (ContentNotice, Reporter, Session), sans suffixe ; il est "
                    + "enregistré et relu tel quel (restore), sans snapshot intermédiaire");

    @ArchTest
    static final ArchRule aggregatePackage = classes().that().resideInAPackage("com.joutio.bff.*.application.aggregate..")
            .and().areTopLevelClasses()
            .should().beAssignableTo(AggregateRoot.class);

    @ArchTest
    static final ArchRule entities = classes().that().resideInAPackage("com.joutio.bff.*.application.entity..")
            .and().areTopLevelClasses()
            .should().beAssignableTo(Entity.class)
            .andShould().haveSimpleNameEndingWith("Entity")
            .because("une entité interne d'agrégat vit dans application/entity (la racine est en application/aggregate), "
                    + "implémente Entity<Agrégat, Identifiant> et porte le suffixe Entity");

    @ArchTest
    static final ArchRule internalEntitiesLiveInEntityPackage = classes().that().areAssignableTo(Entity.class)
            .and().areNotAssignableTo(AggregateRoot.class).and().areNotInterfaces()
            .and().resideInAPackage("com.joutio.bff..")
            .should().resideInAPackage("com.joutio.bff.*.application.entity..")
            .because("une entité interne vit à côté des racines, dans application/entity, jamais dans domain/ "
                    + "(qui ne connaît pas l'application) ni dans l'infrastructure");

    @ArchTest
    static final ArchRule identifiers = classes().that().resideInAPackage("com.joutio.bff.*.domain.identifier..")
            .and().areTopLevelClasses()
            .should().beAssignableTo(Identifier.class)
            .andShould().beRecords()
            .andShould().haveSimpleNameEndingWith("Identifier");

    @ArchTest
    static final ArchRule identifiersLiveInTheirPackage = classes().that().areAssignableTo(Identifier.class)
            .and().areNotInterfaces().and().resideInAPackage("com.joutio.bff..")
            .should().resideInAPackage("com.joutio.bff.*.domain.identifier..");

    @ArchTest
    static final ArchRule valueObjects = classes().that().resideInAPackage("com.joutio.bff.*.domain.model..")
            .and().areTopLevelClasses()
            .should(beValueObjectEnumOrRules());

    @ArchTest
    static final ArchRule queryModels = classes().that().resideInAPackage("com.joutio.bff.*.domain.query..")
            .and().areTopLevelClasses()
            .should().beAnnotatedWith(QueryModel.class)
            .andShould().beRecords();

    @ArchTest
    static final ArchRule domainEvents = classes().that().resideInAPackage("com.joutio.bff.*.domain.event..")
            .and().areTopLevelClasses()
            .should().beAssignableTo(DomainEvent.class)
            .andShould(beARecordOrASealedInterfaceOfRecords(null))
            .allowEmptyShould(true)
            .because("un événement est un record DomainEvent ; ceux d'un agrégat enregistré sont les variantes d'une "
                    + "interface scellée <Concept>Event");

    @ArchTest
    static final ArchRule commands = classes().that().resideInAPackage("com.joutio.bff.*.domain.command..")
            .and().areTopLevelClasses()
            .should(beARecordOrASealedInterfaceOfRecords(Command.class))
            .because("une commande est un record @Command ; celles d'un agrégat enregistré sont les variantes d'une "
                    + "interface scellée <Concept>Command");

    @ArchTest
    static final ArchRule eventHandlers = classes().that().resideInAPackage("com.joutio.bff.*.application.handler..")
            .and().areTopLevelClasses()
            .should().resideInAPackage("com.joutio.bff.*.application.handler.event..")
            .andShould().haveSimpleNameEndingWith("EventHandler")
            .allowEmptyShould(true)
            .because("la réaction d'un contexte aux événements d'un autre vit dans application/handler/event, nommée "
                    + "d'après le contexte émetteur (<Source>EventHandler)");

    // Ports et adaptateurs.

    @ArchTest
    static final ArchRule controllersAnswerTypedResponses = methods().that().areDeclaredInClassesThat()
            .areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .and().arePublic()
            .should(answerWithoutMap())
            .because("une réponse REST est un record de in/api/response ou un query model du domaine, jamais une Map");

    @ArchTest
    static final ArchRule portsAreInterfaces = classes().that().resideInAPackage("com.joutio.bff.*.application.port..")
            .should().beInterfaces().andShould().beTopLevelClasses()
            .because("un port ne déclare que des méthodes ; ses types vivent dans le modèle du domaine");

    @ArchTest
    static final ArchRule primaryPorts = classes().that().resideInAPackage("com.joutio.bff.*.application.port.in..")
            .should().beAnnotatedWith(PrimaryPort.class);

    @ArchTest
    static final ArchRule secondaryPorts = classes().that().resideInAPackage("com.joutio.bff.*.application.port.out..")
            .should().beAnnotatedWith(SecondaryPort.class);

    @ArchTest
    static final ArchRule services = classes().that().resideInAPackage("com.joutio.bff.*.application.service..")
            .and().areTopLevelClasses()
            .should().beAnnotatedWith(Service.class)
            .andShould(implementAPrimaryPort());

    @ArchTest
    static final ArchRule primaryAdapters = classes().that().resideInAPackage("com.joutio.bff.*.infrastructure.in..")
            .and().resideOutsideOfPackage(REQUEST)
            .and().areTopLevelClasses().and().areNotInterfaces().and().areNotRecords()
            .should().beAnnotatedWith(PrimaryAdapter.class);

    @ArchTest
    static final ArchRule secondaryAdaptersAreNamedAdapter = classes()
            .that().resideInAPackage("com.joutio.bff.*.infrastructure.out..")
            .and().resideOutsideOfPackages(
                    "com.joutio.bff.*.infrastructure.out.persistence.entity..",
                    "com.joutio.bff.*.infrastructure.out.persistence.mapper..",
                    "com.joutio.bff.*.infrastructure.out.persistence.repository..")
            .and().areTopLevelClasses().and().areNotInterfaces()
            .should().haveSimpleNameEndingWith("Adapter")
            .because("un adaptateur sortant implémente un port XxxPort et s'appelle XxxAdapter");

    @ArchTest
    static final ArchRule primaryAdaptersUseCasesOnly = noClasses()
            .that().resideInAPackage("com.joutio.bff.*.infrastructure.in..")
            .should().dependOnClassesThat().resideInAPackage("com.joutio.bff.*.application.service..")
            .because("un adaptateur entrant appelle un cas d'usage (port entrant), jamais son implémentation");

    @ArchTest
    static final ArchRule primaryAdaptersUseNoSecondaryPort = noClasses()
            .that().resideInAPackage("com.joutio.bff.*.infrastructure.in..")
            .should().dependOnClassesThat().resideInAPackage("com.joutio.bff.*.application.port.out..")
            .because("un adaptateur entrant n'appelle que des ports entrants ; un port sortant n'est appelé que par "
                    + "le service qui implémente le cas d'usage");

    @ArchTest
    static final ArchRule requestsLiveInRequestPackages = classes().that().resideInAPackage("com.joutio.bff..")
            .and().areTopLevelClasses()
            .and().haveSimpleNameEndingWith("Request")
            .should().resideInAnyPackage(withRequest(COMPOSITION))
            .andShould().beRecords()
            .because("tout ce qui entre (corps ou paramètres d'une lecture) est un record XxxRequest de premier "
                    + "niveau : dans le sous-package request/ de son adaptateur entrant, ou à côté de son contrôleur "
                    + "dans un paquet de composition");

    @ArchTest
    static final ArchRule noParams = noClasses().that().resideInAPackage("com.joutio.bff..")
            .and().areTopLevelClasses()
            .should().haveSimpleNameEndingWith("Params")
            .because("les paramètres d'une lecture sont un XxxRequest, nommé d'après la requête qu'il produit");

    @ArchTest
    static final ArchRule requestPackagesHoldRequests = classes().that().resideInAPackage(REQUEST)
            .and().areTopLevelClasses()
            .should(beARequestAnInputOrAnEnum())
            .because("request/ ne contient que des entrées (*Request), les parties d'un corps (*Input) et leurs "
                    + "enums");

    @ArchTest
    static final ArchRule requestNamesMatchWhatTheyProduce = classes().that().resideInAPackage("com.joutio.bff..")
            .and().resideOutsideOfPackage("com.joutio.bff.screen..")
            .and().areTopLevelClasses()
            .and().haveSimpleNameEndingWith("Request")
            .and().haveSimpleNameNotEndingWith("ScreenRequest")
            .should(produceWhatTheirNameSays())
            .because("un XxxRequest a une seule méthode, toCommand (XxxCommand) ou toQuery (XxxQuery) : un Request "
                    + "par commande ou requête, nommé d'après elle ; une route dont le corps porte la variante "
                    + "(POST /api/rooms {type}) rend la famille scellée de ses commandes, et ses règles de forme "
                    + "croisées sont des @AssertTrue/@AssertFalse");

    @ArchTest
    static final ArchRule screenRequestsAreNamedAfterTheirScreen = classes().that().resideInAPackage("com.joutio.bff.screen..")
            .and().areTopLevelClasses()
            .and().haveSimpleNameEndingWith("Request")
            .should().haveSimpleNameEndingWith("ScreenRequest")
            .because("les paramètres d'un écran (filtres, page) se nomment d'après lui : <Écran>ScreenRequest");

    @ArchTest
    static final ArchRule screenRequestsDeclareNoMethod = classes().that().haveSimpleNameEndingWith("ScreenRequest")
            .should().resideInAnyPackage("com.joutio.bff.screen..", "com.joutio.bff.admin..")
            .andShould(declareNoMethod())
            .because("les paramètres d'un écran, des apps ou de la console, ne produisent aucune requête d'un "
                    + "service : un <Écran>ScreenRequest ne porte que sa forme, son service les lit");

    @ArchTest
    static final ArchRule requestNamesAreUnique = classes().that(areRequestsOrTheirParts())
            .and().areTopLevelClasses()
            .should(haveASimpleNameUniqueInTheBff())
            .because("le nom simple d'un corps est le nom de son schéma dans le contrat");

    @ArchTest
    static final ArchRule requestsHaveNoLogic = noClasses().that(areRequestsOrTheirParts())
            .should().dependOnClassesThat().belongToAnyOf(BffError.class, BffProblem.class, Optional.class)
            .because("un Request ne porte que sa forme (Bean Validation) et construit identifiants et value objects ; "
                    + "un format se valide dans un value object, une valeur par défaut dans le domaine");

    @ArchTest
    static final ArchRule securityHelperOnlyInAccount = noClasses()
            .that().resideOutsideOfPackage("com.joutio.bff.account.infrastructure.in..")
            .should().dependOnClassesThat().belongToAnyOf(SecurityHelper.class)
            .because("le joueur connecté se lit par ResolveSessionPlayerUseCase : seul l'adaptateur entrant d'account "
                    + "lit le jeton");

    @ArchTest
    static final ArchRule controllersNestNoType = classes()
            .that(DescribedPredicate.describe("are nested in a REST controller", ArchitectureTest::nestedInController))
            .should(notExist())
            .allowEmptyShould(true)
            .because("un contrôleur ne déclare aucun type : ses corps et paramètres sont des records de premier "
                    + "niveau (request/ d'un contexte, *Request de la composition), ses réponses aussi");

    // Contextes.

    @ArchTest
    static final ArchRule contextsHaveNoCycle = slices().matching("com.joutio.bff.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule contextsMeetThroughTheirDomainOrUseCases = classes().that().resideInAPackage("com.joutio.bff.*..")
            .should(reachOtherContextsThroughTheirDomainOrUseCases());

    @ArchTest
    static final ArchRule noPolicyPackage = noClasses().should().resideInAPackage("com.joutio.bff..policy..")
            .allowEmptyShould(true)
            .because("une règle métier vit dans un agrégat (application/aggregate) ou un value object du domaine, "
                    + "jamais dans une politique appelée par un service");

    @ArchTest
    static final ArchRule businessErrorsInDomain = classes().that().resideInAPackage("com.joutio.bff..")
            .and().resideOutsideOfPackages(DOMAIN, "com.joutio.bff.*.application.aggregate..")
            .should(raiseNoErrorUnlessTechnical())
            .because("une erreur métier (BffError, *Problem d'un service) se lève dans un value object ou un "
                    + "agrégat ; hors d'eux, seules les exceptions techniques de TECHNICAL_RAISERS");

    // Composition : à plat, sans jugement, lectures partagées par upstream.

    @ArchTest
    static final ArchRule compositionIsFlat = noClasses().that().resideInAnyPackage(COMPOSITION)
            .should().resideInAnyPackage("..domain..", "..application..", "..infrastructure..")
            .because("un paquet de composition se range par fonctionnalité (contrôleur, service, records), sans "
                    + "couches : il ne possède aucune donnée à protéger");

    @ArchTest
    static final ArchRule onlyUpstreamReadsTheServices = noClasses().that().resideInAnyPackage(COMPOSITION)
            .and().resideOutsideOfPackage("com.joutio.bff.upstream..")
            .should().dependOnClassesThat().belongToAnyOf(QueryGateway.class, QueryBus.class)
            .because("une lecture chez un service n'existe qu'une fois, dans upstream, partagée par ceux qui composent");

    @ArchTest
    static final ArchRule screensSendNoCommand = noClasses().that().resideInAPackage("com.joutio.bff.screen..")
            .should().dependOnClassesThat().belongToAnyOf(CommandGateway.class)
            .allowEmptyShould(true)
            .because("un écran ne fait que lire");

    @ArchTest
    static final ArchRule upstreamOnlyReads = noClasses().that().resideInAPackage("com.joutio.bff.upstream..")
            .should().dependOnClassesThat().belongToAnyOf(CommandGateway.class)
            .because("upstream ne porte que les lectures ; une commande part de l'action ou de la présence qui l'émet");

    @ArchTest
    static final ArchRule sharedStandsAlone = noClasses().that().resideInAPackage("com.joutio.bff.shared..")
            .should().dependOnClassesThat(DescribedPredicate.describe("another BFF context",
                    type -> context(type).filter(name -> !name.equals("shared")).isPresent()));

    /**
     * Ni {@code BffError.X.problem(…)} ni {@code new XxxProblem(…)} (une exception d'un service), sauf pour une classe
     * de {@link #TECHNICAL_RAISERS} (ou un type imbriqué dans l'une d'elles).
     */
    /** Les paquets de composition, suivis du sous-package request/ des adaptateurs entrants hexagonaux. */
    private static String[] withRequest(String[] composition) {
        String[] packages = Arrays.copyOf(composition, composition.length + 1);
        packages[composition.length] = REQUEST;
        return packages;
    }

    /** Les entrées : tout le sous-package request/ d'un adaptateur hexagonal, les *Request de la composition. */
    private static DescribedPredicate<JavaClass> areRequestsOrTheirParts() {
        return DescribedPredicate.describe("are requests or their parts", type -> {
            String packageName = type.getPackageName();
            boolean hexagonalRequest = packageName.startsWith("com.joutio.bff.")
                    && packageName.contains(".infrastructure.in.")
                    && (packageName.endsWith(".request") || packageName.contains(".request."));
            boolean compositionRequest = context(type).filter(COMPOSITION_ROOTS::contains).isPresent()
                    && type.getSimpleName().endsWith("Request");
            return hexagonalRequest || compositionRequest;
        });
    }

    private static ArchCondition<JavaClass> declareNoMethod() {
        return new ArchCondition<>("declare no method besides its record accessors") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                Set<String> components = type.getAllFields().stream()
                        .filter(field -> !field.getModifiers().contains(JavaModifier.STATIC))
                        .map(JavaField::getName)
                        .collect(Collectors.toSet());
                type.getMethods().stream()
                        .filter(method -> !method.getModifiers().contains(JavaModifier.SYNTHETIC))
                        .filter(method -> !components.contains(method.getName()))
                        .filter(method -> !Set.of("equals", "hashCode", "toString").contains(method.getName()))
                        .forEach(method -> events.add(SimpleConditionEvent.violated(method,
                                method.getFullName() + " is logic in a screen request")));
            }
        };
    }

    private static ArchCondition<JavaClass> raiseNoErrorUnlessTechnical() {
        return new ArchCondition<>("raise no business error unless listed as technical") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                JavaClass outer = type;
                while (outer.getEnclosingClass().isPresent()) {
                    outer = outer.getEnclosingClass().get();
                }
                boolean technical = TECHNICAL_RAISERS.keySet().stream()
                        .anyMatch(outer::isEquivalentTo);
                if (technical) {
                    return;
                }
                for (JavaAccess<?> call : type.getCodeUnitCallsFromSelf()) {
                    if (raisesAnError(call)) {
                        events.add(SimpleConditionEvent.violated(call, call.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean raisesAnError(JavaAccess<?> call) {
        JavaClass owner = call.getTargetOwner();
        boolean bffError = owner.isEquivalentTo(BffError.class) && call.getName().equals("problem");
        boolean problem = call.getName().equals("<init>")
                && owner.isAssignableTo(RuntimeException.class)
                && owner.getSimpleName().endsWith("Problem");
        return bffError || problem;
    }

    /**
     * Un record (annoté {@code annotation} si elle est donnée), ou une interface scellée dont toutes les variantes sont
     * de tels records.
     */
    private static ArchCondition<JavaClass> beARecordOrASealedInterfaceOfRecords(
            @Nullable Class<? extends Annotation> annotation) {
        String annotated = annotation == null ? "" : " @" + annotation.getSimpleName();
        return new ArchCondition<>("be a" + annotated + " record or a sealed interface of" + annotated + " records") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                Class<?> reflected = type.reflect();
                List<Class<?>> records = reflected.isInterface() && reflected.isSealed()
                        ? List.of(reflected.getPermittedSubclasses())
                        : List.of(reflected);
                for (Class<?> variant : records) {
                    boolean annotationPresent = annotation == null || variant.isAnnotationPresent(annotation);
                    if (!variant.isRecord() || !annotationPresent) {
                        events.add(SimpleConditionEvent.violated(type, variant.getName() + " is not a" + annotated
                                + " record"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> beValueObjectEnumOrRules() {
        return new ArchCondition<>("be a ValueObject record, a ValueObject sealed interface, an enum or XxxRules constants") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                boolean valueObjectRecord = type.isRecord() && type.isAssignableTo(ValueObject.class);
                boolean valueObjectInterface = type.isInterface() && type.isAssignableTo(ValueObject.class);
                boolean rules = type.getSimpleName().endsWith("Rules") && !type.isRecord();
                if (!valueObjectRecord && !valueObjectInterface && !type.isEnum() && !rules) {
                    events.add(SimpleConditionEvent.violated(type, type.getName()
                            + " is neither a ValueObject record or interface, an enum nor XxxRules constants"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> beARequestAnInputOrAnEnum() {
        return new ArchCondition<>("be a *Request or *Input record, or an enum") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                String name = type.getSimpleName();
                boolean named = name.endsWith("Request") || name.endsWith("Input");
                if (!(type.isRecord() && named) && !type.isEnum()) {
                    events.add(SimpleConditionEvent.violated(type, type.getName()
                            + " is neither a *Request or *Input record nor an enum"));
                }
            }
        };
    }

    /**
     * Une seule méthode publique d'instance hors accesseurs et méthodes d'{@code Object} : {@code toCommand} renvoyant
     * {@code XxxCommand}, ou {@code toQuery} renvoyant {@code XxxQuery}, pour {@code XxxRequest}.
     */
    private static ArchCondition<JavaClass> produceWhatTheirNameSays() {
        return new ArchCondition<>("have a single toCommand or toQuery method returning what their name says") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                Set<String> ignored = new HashSet<>(Set.of("equals", "hashCode", "toString"));
                for (RecordComponent component : type.reflect().getRecordComponents()) {
                    ignored.add(component.getName());
                }
                List<JavaMethod> methods = type.getMethods().stream()
                        .filter(method -> method.getModifiers().contains(JavaModifier.PUBLIC))
                        .filter(method -> !method.getModifiers().contains(JavaModifier.STATIC))
                        .filter(method -> !ignored.contains(method.getName()))
                        .filter(method -> !method.isAnnotatedWith(AssertTrue.class)
                                && !method.isAnnotatedWith(AssertFalse.class))
                        .toList();
                if (methods.size() != 1) {
                    events.add(SimpleConditionEvent.violated(type, type.getName() + " has " + methods.size()
                            + " public methods besides its accessors, instead of a single toCommand or toQuery"));
                    return;
                }
                JavaMethod method = methods.getFirst();
                String subject = type.getSimpleName().substring(0, type.getSimpleName().length() - "Request".length());
                String expected = switch (method.getName()) {
                    case "toCommand" -> subject + "Command";
                    case "toQuery" -> subject + "Query";
                    default -> null;
                };
                JavaClass returned = method.getRawReturnType();
                String produced = returned.getSimpleName();
                boolean variant = returned.reflect().isSealed() && expected != null
                        && produced.endsWith(method.getName().equals("toCommand") ? "Command" : "Query");
                if (!produced.equals(expected) && !variant) {
                    events.add(SimpleConditionEvent.violated(method, method.getFullName() + " returns " + produced
                            + " ; " + type.getSimpleName() + " should produce " + subject + "Command or "
                            + subject + "Query"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> haveASimpleNameUniqueInTheBff() {
        return new ArchCondition<>("have a simple name unique in the BFF") {
            private final Map<String, String> seen = new HashMap<>();

            @Override
            public void check(JavaClass type, ConditionEvents events) {
                String other = seen.putIfAbsent(type.getSimpleName(), type.getName());
                if (other != null) {
                    events.add(SimpleConditionEvent.violated(type, type.getName() + " has the simple name of "
                            + other));
                }
            }
        };
    }

    /**
     * Un type imbriqué, à quelque profondeur que ce soit, dans un contrôleur REST ; les classes générées par le
     * compilateur (table d'un {@code switch} sur une enum) n'en sont pas.
     */
    private static boolean nestedInController(JavaClass type) {
        boolean generated = type.getModifiers().contains(JavaModifier.SYNTHETIC);
        if (type.getEnclosingClass().isEmpty() || generated) {
            return false;
        }
        JavaClass outer = type;
        while (outer.getEnclosingClass().isPresent()) {
            outer = outer.getEnclosingClass().get();
        }
        return outer.isAnnotatedWith(org.springframework.web.bind.annotation.RestController.class);
    }

    private static ArchCondition<JavaClass> notExist() {
        return new ArchCondition<>("not exist") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                events.add(SimpleConditionEvent.violated(type, type.getName() + " is a nested type"));
            }
        };
    }

    private static ArchCondition<JavaClass> implementAPrimaryPort() {
        return new ArchCondition<>("implement a use case (@PrimaryPort)") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                boolean implementsUseCase = type.getAllRawInterfaces().stream()
                        .anyMatch(port -> port.isAnnotatedWith(PrimaryPort.class));
                if (!implementsUseCase) {
                    events.add(SimpleConditionEvent.violated(type, type.getName() + " implements no use case"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> reachOtherContextsThroughTheirDomainOrUseCases() {
        return new ArchCondition<>("reach another context through its domain or its use cases only, upstream from "
                + "composition, screen states from channel and feed, or shared screen parts from admin") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                Optional<String> own = context(type);
                for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    Optional<String> other = context(target);
                    boolean foreign = other.isPresent() && !other.equals(own) && !other.get().equals("shared");
                    boolean sharedRead = other.filter("upstream"::equals).isPresent()
                            && own.filter(COMPOSITION_ROOTS::contains).isPresent();
                    boolean screenState = other.filter("screen"::equals).isPresent()
                            && own.filter(PUSHED_SCREEN_STATES::contains).isPresent();
                    String targetPackage = target.getPackageName();
                    boolean sharedScreenPart = targetPackage.equals(SHARED_SCREEN_PARTS)
                            && own.filter("admin"::equals).isPresent();
                    boolean domain = targetPackage.contains(".domain");
                    boolean useCase = targetPackage.contains(".application.port.in");
                    if (foreign && !domain && !useCase && !sharedRead && !screenState && !sharedScreenPart) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** Le contexte d'une classe du BFF : le segment qui suit {@code com.joutio.bff}. */
    private static Optional<String> context(JavaClass type) {
        String prefix = "com.joutio.bff.";
        String packageName = type.getPackageName();
        if (!packageName.startsWith(prefix)) {
            return Optional.empty();
        }
        return Optional.of(packageName.substring(prefix.length()).split("\\.")[0]);
    }

    private static ArchCondition<JavaMethod> answerWithoutMap() {
        return new ArchCondition<>("answer without a Map") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean usesMap = method.getReturnType().getAllInvolvedRawTypes().stream()
                        .anyMatch(type -> type.isAssignableTo(java.util.Map.class));
                if (usesMap) {
                    events.add(SimpleConditionEvent.violated(method, method.getFullName() + " returns a Map"));
                }
            }
        };
    }
}
