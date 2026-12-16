package com.joutio.bff.shared.infrastructure.in.api;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;
import com.joutio.microservice.core.infrastructure.in.api.response.ExceptionResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.concurrent.TimeoutException;

/**
 * Contrat d'erreur RFC 7807 du BFF.
 *
 * <ul>
 *   <li>{@link BffProblem} : statut de son entrée du catalogue {@link BffError} ;</li>
 *   <li>autre {@link BaseProblem} (refus d'un service, remonté par le bus) : statut de sa catégorie ;</li>
 *   <li>agrégat purgé ou inconnu ({@code AggregateNotFoundException}) : {@link BffError#COMMAND_TARGET_GONE} ;</li>
 *   <li>délai du bus dépassé ({@link TimeoutException} dans la chaîne de causes, requête asynchrone expirée) :
 *   {@link BffError#UPSTREAM_TIMEOUT}, et non une erreur interne.</li>
 * </ul>
 *
 * <p>Passe avant le gestionnaire du SDK : Spring cherche un handler sur l'exception puis sur chacune de ses causes, donc
 * un problème enveloppé ({@code CompletionException}, {@code QueryExecutionException}) arrive ici.</p>
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@PrimaryAdapter
public class BffProblemExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(BffProblemExceptionHandler.class);

    @ExceptionHandler(BffProblem.class)
    public ResponseEntity<ExceptionResponse> handle(BffProblem problem, HttpServletRequest request) {
        return respond(problem, request, HttpStatus.valueOf(problem.error().status()));
    }

    @ExceptionHandler(BaseProblem.class)
    public ResponseEntity<ExceptionResponse> handle(BaseProblem problem, HttpServletRequest request) {
        return respond(problem, request, statusFor(problem.getCategory()));
    }

    /** Fichier refusé par le conteneur/Spring avant d'atteindre le contrôleur (limite multipart). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ExceptionResponse> handleMaxUploadSize(MaxUploadSizeExceededException exception,
                                                                 HttpServletRequest request) {
        return handle(BffError.MEDIA_TOO_LARGE.problem("fichier au-delà de la taille maximale autorisée"), request);
    }

    /** Commande sur un agrégat purgé ou inconnu : 404, pas une erreur interne. */
    @ExceptionHandler(AggregateNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleGone(AggregateNotFoundException gone, HttpServletRequest request) {
        return handle(BffError.COMMAND_TARGET_GONE.problem()
                .with("aggregateId", String.valueOf(gone.getAggregateIdentifier())), request);
    }

    @ExceptionHandler({TimeoutException.class, AsyncRequestTimeoutException.class})
    public ResponseEntity<ExceptionResponse> handleTimeout(Exception timeout, HttpServletRequest request) {
        logger.warn("Upstream timeout on {}: {}", request.getRequestURI(), timeout.toString());
        return handle(BffError.UPSTREAM_TIMEOUT.problem(), request);
    }

    private static ResponseEntity<ExceptionResponse> respond(BaseProblem problem, HttpServletRequest request,
                                                             HttpStatus status) {
        ExceptionResponse response = new ExceptionResponse(
                problem.getType(),
                problem.getCategory(),
                problem.getTitle(),
                problem.getDetail(),
                problem.getContext(),
                status.value(),
                request.getRequestURI());
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(response);
    }

    private static HttpStatus statusFor(ProblemCategory category) {
        return switch (category) {
            case BUSINESS_INVALID_COMMAND, VALIDATION -> HttpStatus.BAD_REQUEST;
            case PERMISSION -> HttpStatus.FORBIDDEN;
            case BUSINESS_RESOURCE_MISSING -> HttpStatus.NOT_FOUND;
            case BUSINESS_AGGREGATE, TECHNICAL -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}
