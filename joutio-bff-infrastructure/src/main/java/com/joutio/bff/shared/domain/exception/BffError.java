package com.joutio.bff.shared.domain.exception;

import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;
import java.util.Objects;

/**
 * Catalogue des erreurs propres au BFF : type (URN du contrat), catégorie, statut HTTP, titre et détail par défaut.
 * Une erreur se lève par {@code throw BffError.X.problem()} (détail du catalogue) ou {@code problem(détail)}, puis
 * {@code .with(clé, valeur)} pour le contexte. Les refus des services gardent leur propre problème.
 *
 * <p>Le statut suit la catégorie (validation et commande invalide {@code 400}, permission {@code 403}, ressource
 * absente {@code 404}, technique {@code 500}), sauf quand l'entrée le précise ({@code 409}, {@code 413},
 * {@code 429}, {@code 503}).</p>
 */
public enum BffError {

    /** Les styles d'avatar DiceBear sont réservés aux comptes Premium (admin inclus). */
    PREMIUM_REQUIRED("urn:joutio:authorization:premiumRequired", ProblemCategory.PERMISSION,
            "Premium required",
            "Cette fonctionnalité est réservée aux comptes Premium"),
    /** Micah est débloqué par la récompense d'assiduité (ou Premium/admin). */
    MICAH_LOCKED("urn:joutio:authorization:micahLocked", ProblemCategory.PERMISSION,
            "Micah locked",
            "Le style Micah se débloque après 7 jours d'activité consécutive"),
    /** Centres d'intérêt invalides (plus de 3, doublon, code inconnu). */
    INVALID_INTERESTS("urn:joutio:bff:profile:invalidInterests", ProblemCategory.VALIDATION,
            "Invalid interests",
            null),
    INVALID_AVATAR_OPTIONS("urn:joutio:bff:profile:invalidAvatarOptions", ProblemCategory.VALIDATION,
            "Invalid avatar options",
            "Les options d'avatar sont invalides"),
    INVALID_ACCOUNT_DELETION_CODE("urn:joutio:bff:account:invalidDeletionCode", ProblemCategory.VALIDATION,
            "Invalid account deletion code",
            "The account deletion code is invalid, expired or already used"),
    /** Fenêtre d'activité invalide (ordre des dates ou plus d'un an). */
    INVALID_ACTIVITY_RANGE("urn:joutio:bff:profile:invalidActivityRange", ProblemCategory.VALIDATION,
            "Invalid activity range",
            "The activity range must be ordered and span at most 366 days"),
    /** Paramètre de requête hors bornes ou mal formé (pagination, limite, mois). */
    INVALID_REQUEST_PARAMETER("urn:joutio:bff:request:invalidParameter", ProblemCategory.VALIDATION,
            "Invalid request parameter",
            null),
    INVALID_QUESTION_REQUEST("urn:joutio:bff:question:invalidRequest", ProblemCategory.VALIDATION,
            "Invalid question request",
            null),
    /** Signalement d'une question refusé (partie non terminée, joueur non participant…). */
    QUESTION_REPORT_NOT_ALLOWED("urn:joutio:bff:question:reportNotAllowed", ProblemCategory.PERMISSION,
            "Question report not allowed",
            null),
    /** Signalement d'un joueur refusé (auto-signalement, compte protégé, partie incohérente…). */
    USER_REPORT_NOT_ALLOWED("urn:joutio:bff:user:reportNotAllowed", ProblemCategory.PERMISSION,
            "User report not allowed",
            null),
    /** Paramètres invalides d'une suspension (`400`). */
    INVALID_SUSPENSION_REQUEST("urn:joutio:bff:user:invalidSuspension", ProblemCategory.VALIDATION,
            "Invalid suspension",
            null),
    /** Compte système protégé (`403`). */
    PROTECTED_ACCOUNT("urn:joutio:bff:user:protectedAccount", ProblemCategory.PERMISSION,
            "Protected account",
            "The system account cannot be moderated"),
    /**
     * Blocage entre les deux joueurs, dans un sens ou dans l'autre : refus générique (défi, abonnement, salon), sans
     * dire qui a bloqué qui.
     */
    PLAYER_UNAVAILABLE("urn:joutio:bff:player:unavailable", ProblemCategory.PERMISSION,
            "Player unavailable",
            "This action is not available with this player"),
    CHALLENGE_OPPONENT_SUSPENDED("urn:joutio:bff:challenge:opponentSuspended", ProblemCategory.BUSINESS_INVALID_COMMAND, 409,
            "Opponent suspended",
            "The opponent is suspended"),
    /** Défi interdit : l'adversaire a supprimé son compte. */
    /** Profil de joueur introuvable (`404`). */
    PLAYER_NOT_FOUND("urn:joutio:bff:player:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Player not found",
            "No such player"),
    CHALLENGE_OPPONENT_DELETED("urn:joutio:bff:challenge:opponentDeleted", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Opponent deleted",
            "The opponent has deleted their account"),
    /** Signalement interdit : la cible a supprimé son compte. */
    USER_REPORT_TARGET_DELETED("urn:joutio:bff:userReport:targetDeleted", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Target account deleted",
            "The user has deleted their account"),
    /** Le challenger n'a pas joué la partie d'origine de la revanche. */
    REMATCH_NOT_ALLOWED("urn:joutio:bff:challenge:rematchNotAllowed", ProblemCategory.PERMISSION,
            "Rematch not allowed",
            "The player did not play the source game"),
    /** Partie d'origine inéligible (bot) ou adversaire incohérent. */
    INVALID_REMATCH("urn:joutio:bff:challenge:invalidRematch", ProblemCategory.VALIDATION,
            "Invalid rematch",
            null),
    /** Envoi d'image sans la déclaration de droits de son auteur (CGU, cadre LCEN/DSA). */
    MEDIA_RIGHTS_NOT_DECLARED("urn:joutio:bff:media:rightsNotDeclared", ProblemCategory.VALIDATION,
            "Image rights not declared",
            "Confirm that you hold the rights to this image, or that it is free of rights (rightsDeclared=true)"),
    MEDIA_FILE_MISSING("urn:joutio:bff:media:fileMissing", ProblemCategory.VALIDATION,
            "Missing media file",
            "The multipart part 'file' is required and must not be empty"),
    /** Format non supporté : seuls JPEG et PNG sont acceptés (détection par contenu). */
    MEDIA_UNSUPPORTED_FORMAT("urn:joutio:bff:media:unsupportedFormat", ProblemCategory.VALIDATION,
            "Unsupported media format",
            "Only JPEG and PNG images are supported"),
    /** Contenu indécodable ou dimensions/pixels hors bornes. */
    MEDIA_INVALID_IMAGE("urn:joutio:bff:media:invalidImage", ProblemCategory.VALIDATION,
            "Invalid media image",
            null),
    /** Fichier au-delà de {@code joutio.media.max-file-size} (mappé 413). */
    MEDIA_TOO_LARGE("urn:joutio:bff:media:tooLarge", ProblemCategory.VALIDATION, 413,
            "Media file too large",
            null),
    /** Quota d'images de l'utilisateur atteint (mappé 429). */
    MEDIA_QUOTA_EXCEEDED("urn:joutio:bff:media:quotaExceeded", ProblemCategory.VALIDATION, 429,
            "Media quota exceeded",
            null),
    /** Stockage objet injoignable ou non configuré (mappé 503). */
    MEDIA_STORAGE_UNAVAILABLE("urn:joutio:bff:media:storageUnavailable", ProblemCategory.TECHNICAL, 503,
            "Media storage unavailable",
            null),
    /** Image inconnue du catalogue média (`404`). */
    MEDIA_NOT_FOUND("urn:joutio:bff:media:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Media not found",
            "No media with this id"),
    /** Paramètres invalides d'une requête d'administration média (`400`). */
    INVALID_MEDIA_ADMIN_REQUEST("urn:joutio:bff:media:invalidAdminRequest", ProblemCategory.VALIDATION,
            "Invalid media admin request",
            null),
    /** Aucun objet S3 ni ligne {@code media_asset} pour cette clé (`404`). */
    MEDIA_OBJECT_NOT_FOUND("urn:joutio:bff:media:objectNotFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Media object not found",
            "No stored object or asset matches this key"),
    /** Objet encore référencé par une entité métier : suppression refusée sans `force` (`409`). */
    MEDIA_OBJECT_REFERENCED("urn:joutio:bff:media:referenced", ProblemCategory.BUSINESS_INVALID_COMMAND, 409,
            "Media object referenced",
            "The object is still referenced; use force=true to delete it anyway"),
    /** Vérification des références inter-services indisponible : purge refusée (`503`). */
    MEDIA_REFERENCE_UNAVAILABLE("urn:joutio:bff:media:referenceCheckUnavailable", ProblemCategory.TECHNICAL, 503,
            "Media reference check unavailable",
            null),
    /** Clé de titre mal formée (`400`) : attendu {@code topicId:TIER}. */
    INVALID_EQUIPPED_TITLE("urn:joutio:bff:profile:invalidTitle", ProblemCategory.VALIDATION,
            "Invalid title",
            "The title key must be formatted as 'topicId:TIER'"),
    /**
     * Titre non débloqué par le joueur (`400`) : le palier demandé n'est pas atteint dans ce sujet. La progression ne
     * se contourne pas côté client.
     */
    TITLE_NOT_EARNED("urn:joutio:bff:profile:titleNotEarned", ProblemCategory.VALIDATION,
            "Title not earned",
            "The title has not been unlocked"),
    /** Un défi PENDING existe déjà entre ces deux joueurs sur ce sujet (409). */
    CHALLENGE_ALREADY_PENDING("urn:joutio:bff:challenge:alreadyPending", ProblemCategory.BUSINESS_INVALID_COMMAND, 409,
            "Challenge already pending",
            "A challenge is already pending with this player on this topic"),
    /** Le joueur a atteint son quota de défis PENDING créés (429). */
    CHALLENGE_QUOTA_EXCEEDED("urn:joutio:bff:challenge:quotaExceeded", ProblemCategory.BUSINESS_INVALID_COMMAND, 429,
            "Challenge quota exceeded",
            "The player has reached the maximum number of pending challenges"),
    /** Un salon WAITING_PLAYERS existe déjà pour ce joueur sur ce sujet (409). */
    ROOM_ALREADY_OPEN_ON_TOPIC("urn:joutio:bff:room:alreadyOpenOnTopic", ProblemCategory.BUSINESS_INVALID_COMMAND, 409,
            "Room already open on this topic",
            "A room is already open for this player on this topic"),
    /** Le joueur a atteint son quota de salons WAITING_PLAYERS créés (429). */
    ROOM_QUOTA_EXCEEDED("urn:joutio:bff:room:quotaExceeded", ProblemCategory.BUSINESS_INVALID_COMMAND, 429,
            "Room quota exceeded",
            "The player has reached the maximum number of open rooms"),
    /** Plafond de sujets publiés atteint (gratuit 1, Premium 10). */
    TOPIC_QUOTA_EXCEEDED("urn:joutio:bff:topic:quotaExceeded", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Topic quota exceeded",
            "The creator has reached the maximum number of published topics"),
    /** Plafond de questions du sujet atteint (gratuit 30, Premium 150, plan du créateur). */
    QUESTION_QUOTA_EXCEEDED("urn:joutio:bff:question:quotaExceeded", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Question quota exceeded",
            "The topic has reached the maximum number of questions"),
    /**
     * Sujet gelé : son créateur n'est plus Premium et dépasse le plafond gratuit de sujets publiés. Dépublier des
     * sujets ou repasser Premium lève le gel.
     */
    TOPIC_OVER_QUOTA("urn:joutio:bff:topic:overQuota", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Topic locked",
            "The creator exceeds the free published topics limit: unpublish topics or renew Premium to edit"),
    /** Notification de contenu sans déclaration de bonne foi (LCEN art. 6-I-5). */
    CONTENT_NOTICE_GOOD_FAITH_REQUIRED("urn:joutio:bff:notice:goodFaithRequired", ProblemCategory.VALIDATION,
            "Good faith statement required",
            "Confirm that the information in the notice is accurate (goodFaith=true)"),
    /** Trop de notifications de contenu depuis la même adresse en une heure. */
    CONTENT_NOTICE_TOO_MANY("urn:joutio:bff:notice:tooMany", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Too many notices",
            "Too many notices from this address. Try again later or write to contact@joutio.com"),
    /** Notification de contenu incomplète (champ obligatoire vide). */
    INVALID_CONTENT_NOTICE("urn:joutio:bff:notice:invalid", ProblemCategory.VALIDATION,
            "Invalid content notice",
            null),
    CONTENT_NOTICE_NOT_FOUND("urn:joutio:bff:notice:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Notice not found",
            "The content notice was not found"),
    /** Requête inconnue du catalogue ({@code 404}, ou abonnement STOMP ignoré). */
    UNKNOWN_QUERY("urn:joutio:bff:query:unknown", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Unknown query",
            "No query with this name"),
    /** Requête réservée à d'autres joueurs ({@code 403}, ou abonnement STOMP ignoré). */
    QUERY_FORBIDDEN("urn:joutio:bff:query:forbidden", ProblemCategory.PERMISSION,
            "Query forbidden",
            "Access to this query is not allowed for this key"),
    /** Ressource sans valeur pour cette clé, pas encore produite ({@code 404}). */
    QUERY_VALUE_NOT_FOUND("urn:joutio:bff:query:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Query value not found",
            "This query has no value for this key yet"),
    /** Commande inconnue du catalogue ({@code 404}). */
    UNKNOWN_COMMAND("urn:joutio:bff:command:unknown", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Unknown command",
            "No command with this name"),
    /** Commande réservée aux administrateurs ({@code 403}). */
    COMMAND_FORBIDDEN("urn:joutio:bff:command:forbidden", ProblemCategory.PERMISSION,
            "Command forbidden",
            "This command is reserved to administrators"),
    /** Corps de commande illisible ou invalide ({@code 400}). */
    INVALID_COMMAND_BODY("urn:joutio:bff:command:invalidBody", ProblemCategory.VALIDATION,
            "Invalid command body",
            null),
    /** La commande vise une ressource purgée ou inconnue (agrégat supprimé après rétention). */
    COMMAND_TARGET_GONE("urn:joutio:bff:command:targetGone", ProblemCategory.BUSINESS_RESOURCE_MISSING,
            "Command target gone",
            "The resource targeted by the command no longer exists"),
    /**
     * Un agrégat enregistré a changé entre son chargement et son enregistrement ({@code 409}) : la boucle des services
     * recommence depuis le chargement, un nombre borné de fois.
     */
    AGGREGATE_VERSION_CONFLICT("urn:joutio:bff:aggregate:versionConflict", ProblemCategory.BUSINESS_AGGREGATE, 409,
            "Concurrent modification",
            "The resource was modified concurrently. Try again"),
    /** Canal de session qui n'est pas un canal de présence (nom terminé par {@code /presence}). */
    INVALID_SESSION_CHANNEL("urn:joutio:bff:session:invalidChannel", ProblemCategory.VALIDATION,
            "Invalid session channel",
            "A session channel is the name of a presence channel"),
    /** Le bus n'a pas répondu dans son délai : un service est lent ou injoignable. */
    UPSTREAM_TIMEOUT("urn:joutio:bff:upstream:timeout", ProblemCategory.TECHNICAL, 503,
            "Upstream timeout",
            "A service did not answer in time. Try again shortly");

    private final String type;
    private final ProblemCategory category;
    private final int status;
    private final String title;
    private final String detail;

    BffError(String type, ProblemCategory category, String title, String detail) {
        this(type, category, statusOf(category), title, detail);
    }

    BffError(String type, ProblemCategory category, int status, String title, String detail) {
        this.type = type;
        this.category = category;
        this.status = status;
        this.title = title;
        this.detail = detail;
    }

    private static int statusOf(ProblemCategory category) {
        return switch (category) {
            case BUSINESS_INVALID_COMMAND, VALIDATION -> 400;
            case PERMISSION -> 403;
            case BUSINESS_RESOURCE_MISSING -> 404;
            case BUSINESS_AGGREGATE, TECHNICAL -> 500;
        };
    }

    public String type() {
        return type;
    }

    public ProblemCategory category() {
        return category;
    }

    public int status() {
        return status;
    }

    public String title() {
        return title;
    }

    /** Le problème avec le détail du catalogue. */
    public BffProblem problem() {
        return problem(Objects.requireNonNull(detail, () -> name() + " needs a detail"));
    }

    public BffProblem problem(String detail) {
        return new BffProblem(this, detail, Map.of());
    }
}
