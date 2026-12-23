package com.joutio.bff.shared.domain.exception;

import com.joutio.microservice.core.domain.exception.ProblemCategory;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Catalogue des erreurs propres au BFF : type (URN du contrat), catégorie, titre et détail par défaut.
 * Une erreur se lève par {@code throw BffError.X.problem()} (détail du catalogue) ou {@code problem(détail)}, puis
 * {@code .with(clé, valeur)} pour le contexte. Les refus des services gardent leur propre problème.
 *
 * <p>Le statut HTTP suit la catégorie, par la table du SDK ({@code ProblemHttpStatus}), sauf quand l'entrée en
 * précise un que sa catégorie ne dit pas ({@code 409} d'un conflit de version, {@code 413}, {@code 503}).</p>
 */
public enum BffError {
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
    /** Signalement d'un joueur refusé (auto-signalement, compte protégé, partie incohérente…). */
    USER_REPORT_NOT_ALLOWED("urn:joutio:bff:user:reportNotAllowed", ProblemCategory.PERMISSION,
            "User report not allowed",
            null),
    /** Compte système protégé (`403`). */
    PROTECTED_ACCOUNT("urn:joutio:bff:user:protectedAccount", ProblemCategory.PERMISSION,
            "Protected account",
            "The system account cannot be moderated"),
    /** Signalement interdit : la cible a supprimé son compte. */
    USER_REPORT_TARGET_DELETED("urn:joutio:bff:userReport:targetDeleted", ProblemCategory.BUSINESS_INVALID_COMMAND,
            "Target account deleted",
            "The user has deleted their account"),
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
    MEDIA_QUOTA_EXCEEDED("urn:joutio:bff:media:quotaExceeded", ProblemCategory.BUSINESS_QUOTA_EXCEEDED,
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
    MEDIA_OBJECT_REFERENCED("urn:joutio:bff:media:referenced", ProblemCategory.BUSINESS_CONFLICT,
            "Media object referenced",
            "The object is still referenced; use force=true to delete it anyway"),
    /** Vérification des références inter-services indisponible : purge refusée (`503`). */
    MEDIA_REFERENCE_UNAVAILABLE("urn:joutio:bff:media:referenceCheckUnavailable", ProblemCategory.TECHNICAL, 503,
            "Media reference check unavailable",
            null),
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
    /** L'action vise une ressource purgée ou inconnue (agrégat supprimé après rétention). */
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
    /** Canal de session qui n'est pas un canal de présence (écran d'un salon ou d'une recherche d'adversaire). */
    INVALID_SESSION_CHANNEL("urn:joutio:bff:session:invalidChannel", ProblemCategory.VALIDATION,
            "Invalid session channel",
            "A session channel is the name of a presence channel"),
    /** Le bus n'a pas répondu dans son délai : un service est lent ou injoignable. */
    UPSTREAM_TIMEOUT("urn:joutio:bff:upstream:timeout", ProblemCategory.TECHNICAL, 503,
            "Upstream timeout",
            "A service did not answer in time. Try again shortly");

    private final String type;
    private final ProblemCategory category;
    private final @Nullable Integer status;
    private final String title;
    private final String detail;

    BffError(String type, ProblemCategory category, String title, String detail) {
        this(type, category, null, title, detail);
    }

    BffError(String type, ProblemCategory category, @Nullable Integer status, String title, String detail) {
        this.type = type;
        this.category = category;
        this.status = status;
        this.title = title;
        this.detail = detail;
    }

    public String type() {
        return type;
    }

    public ProblemCategory category() {
        return category;
    }

    /** Le statut HTTP propre à l'erreur, quand sa catégorie ne le dit pas ; sinon vide : celui de la catégorie. */
    public OptionalInt status() {
        return status == null ? OptionalInt.empty() : OptionalInt.of(status);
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
