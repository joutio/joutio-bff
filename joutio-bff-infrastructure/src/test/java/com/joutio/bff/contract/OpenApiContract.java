package com.joutio.bff.contract;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.microservice.core.infrastructure.in.api.response.ExceptionResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.ResolvableType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * La configuration commune des contrats OpenAPI du BFF (apps joueur, console) : services simulés et schémas fidèles au
 * JSON. Un identifiant ou un value object à un attribut est décrit comme cet attribut, tout champ est requis,
 * {@code nullable} s'il est {@code @Nullable}, et chaque opération peut répondre un problème
 * {@code application/problem+json}. Chaque contrat déclare les records qu'il pousse par STOMP ({@link PushedRecords}).
 */
@TestConfiguration
class OpenApiContract {

    static final String PROBLEM_JSON = "application/problem+json";

    static {
        // Le joueur connecté est résolu par le BFF, jamais lu de la requête.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(SessionPlayer.class);
    }


    /** Les services des contrôleurs, simulés. */
    @Bean
    static ControllerDependencyMocks controllerDependencyMocks() {
        return new ControllerDependencyMocks();
    }

    /** Noms de schéma uniques pour les types imbriqués ({@link SchemaNames}), lus aussi par {@link RecordNullability}. */
    @Bean
    ModelResolver nestedNames() {
        return new ModelResolver(Json.mapper(), new SchemaNames());
    }

    /**
     * Un value object ou un identifiant à un attribut est décrit comme cet attribut, comme le BFF l'écrit. Déclaré
     * après le résolveur, il passe avant lui.
     */
    @Bean
    SingleValueConverter singleValueConverter() {
        return new SingleValueConverter(Json.mapper());
    }

    /** Une map à clés d'enum, décrite par ses clés. Déclaré après le résolveur, il passe avant lui. */
    @Bean
    EnumKeyMapConverter enumKeyMapConverter() {
        return new EnumKeyMapConverter(Json.mapper());
    }

    /** Le joueur connecté facultatif ({@code Optional<SessionPlayer>}, route publique), que la règle statique ne voit pas. */
    @Bean
    OperationCustomizer withoutSessionPlayer() {
        return (operation, handler) -> {
            Set<String> hidden = Arrays.stream(handler.getMethod().getParameters())
                    .filter(parameter -> parameter.getType() == Optional.class
                            && ResolvableType.forType(parameter.getParameterizedType()).resolveGeneric(0)
                            == SessionPlayer.class)
                    .map(Parameter::getName)
                    .collect(Collectors.toSet());
            if (operation.getParameters() != null) {
                operation.getParameters().removeIf(parameter -> hidden.contains(parameter.getName()));
            }
            return operation;
        };
    }

    /**
     * Un objet de paramètres lié depuis le chemin ({@code PushInstallation}) est décrit par springdoc en paramètre de
     * requête : Spring le lit dans le chemin, il y est remis.
     */
    private static void bindPathObjects(String path, Operation operation) {
        if (operation.getParameters() == null) {
            return;
        }
        operation.getParameters().stream()
                .filter(parameter -> "query".equals(parameter.getIn())
                        && path.contains("{" + parameter.getName() + "}"))
                .forEach(parameter -> parameter.in("path").required(true));
    }

    /** Requis et nullable lus sur les records ; un problème RFC 7807 possible sur chaque opération. */
    @Bean
    OpenApiCustomizer recordsAndProblems(ApplicationContext context, PushedRecords pushed) {
        return openApi -> {
            Map<String, Schema> schemas = openApi.getComponents().getSchemas();
            schemas.putAll(ModelConverters.getInstance().readAll(ExceptionResponse.class));
            // Le contexte d'un problème porte des valeurs de tout type.
            schemas.get("ExceptionResponse").getProperties().put("context",
                    new ObjectSchema().additionalProperties(true));
            pushed.types().forEach(type -> {
                schemas.putAll(ModelConverters.getInstance().readAll(type));
                RecordNullability.applyToResponse(schemas, type);
            });
            List<Method> methods = controllerMethods(context);
            methods.stream().flatMap(OpenApiContract::bodiesOf)
                    .forEach(type -> RecordNullability.applyToBody(schemas, type));
            methods.stream().map(OpenApiContract::responseOf)
                    .forEach(type -> RecordNullability.applyToResponse(schemas, type));
            ApiResponse problem = new ApiResponse().description("Problème RFC 7807").content(new Content()
                    .addMediaType(PROBLEM_JSON, new MediaType().schema(
                            new Schema<>().$ref("#/components/schemas/ExceptionResponse"))));
            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                bindPathObjects(path, operation);
                operation.getResponses().addApiResponse("default", problem);
            }));
        };
    }

    /** Les méthodes des contrôleurs décrits. */
    private static List<Method> controllerMethods(ApplicationContext context) {
        return context.getBeansWithAnnotation(RestController.class).values().stream()
                .map(ClassUtils::getUserClass)
                .filter(controller -> controller.getPackageName().startsWith("com.joutio.bff."))
                .flatMap(controller -> Arrays.stream(controller.getDeclaredMethods()))
                .toList();
    }

    private static Stream<Type> bodiesOf(Method method) {
        return Arrays.stream(method.getParameters())
                .filter(parameter -> parameter.isAnnotationPresent(RequestBody.class))
                .map(parameter -> parameter.getParameterizedType());
    }

    /** La réponse écrite, sans le futur ni l'enveloppe HTTP qui la portent. */
    private static Type responseOf(Method method) {
        ResolvableType returned = ResolvableType.forMethodReturnType(method);
        while (returned.toClass() == CompletableFuture.class || returned.toClass() == ResponseEntity.class) {
            returned = returned.getGeneric(0);
        }
        return returned.getType();
    }
}
