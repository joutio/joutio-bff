package com.joutio.bff.catalog.infrastructure.in.declaration;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.microservice.core.infrastructure.in.api.response.ExceptionResponse;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * L'OpenAPI du catalogue du BFF (ADR 0002) : une route par requête et par commande, et les schémas de leurs
 * valeurs et corps, tirés des types Java. Le client en génère ses types.
 *
 * <ul>
 *   <li>{@code GET /api/queries/<requête>/{key}} → {@code <Requête>QueryValue} ({@code payload} = le record), aussi
 *   poussée sur {@code /topic/queries/<requête>/{key}} ({@code x-joutio-topic}) ;</li>
 *   <li>{@code GET /api/queries/<lecture>?…} (paramètres du record) → {@code <Lecture>QueryResult} ;</li>
 *   <li>{@code POST /api/commands/<nom>} → {@code CommandResult} ;</li>
 *   <li>{@code BffErrorType} : les types d'erreur du catalogue {@link BffError}.</li>
 * </ul>
 * Tout champ de record est requis (le BFF écrit les {@code null}) ; annoté {@link Nullable} (jspecify), il est aussi
 * {@code nullable}.
 */
final class CatalogOpenApi {

    private static final String JSON = "application/json";
    private static final String PROBLEM_JSON = "application/problem+json";

    private final ModelConverters converters = new ModelConverters();
    private final Map<String, Schema> schemas = new TreeMap<>();

    CatalogOpenApi() {
        converters.addConverter(new ModelResolver(Json.mapper(), new NestedNames()));
        // Ajouté en dernier, il passe en premier : un value object à un attribut est décrit comme cet attribut.
        converters.addConverter(new SingleValueConverter(Json.mapper()));
    }

    static OpenAPI of(String version,
                      Collection<SubscribableQueryDeclaration<?>> queries,
                      Collection<QueryDeclaration<?>> reads,
                      Collection<CommandDeclaration<?>> commands) {
        return new CatalogOpenApi().build(version, queries, reads, commands);
    }

    private OpenAPI build(String version,
                          Collection<SubscribableQueryDeclaration<?>> queries,
                          Collection<QueryDeclaration<?>> reads,
                          Collection<CommandDeclaration<?>> commands) {
        Paths paths = new Paths();
        queries.stream().sorted(Comparator.comparing(SubscribableQueryDeclaration::name)).forEach(query -> paths.addPathItem(
                "/api/queries/" + query.name() + "/{key}", queryPath(query)));
        reads.stream().sorted(Comparator.comparing(QueryDeclaration::name)).forEach(read -> paths.addPathItem(
                "/api/queries/" + read.name(), readPath(read)));
        commands.stream().sorted(Comparator.comparing(CommandDeclaration::name)).forEach(command -> paths.addPathItem(
                "/api/commands/" + command.name(), commandPath(command)));
        ref(CommandResult.class);
        ref(ExceptionResponse.class);
        schemas.put("BffErrorType", new StringSchema()._enum(Arrays.stream(BffError.values()).map(BffError::type)
                .distinct().sorted().toList()));
        return new OpenAPI()
                .info(new Info().title("Joutio BFF — catalogue").version(version))
                .paths(paths)
                .components(new Components().schemas(schemas));
    }

    private PathItem queryPath(SubscribableQueryDeclaration<?> query) {
        String name = pascal(query.name());
        Schema<?> value = new ObjectSchema()
                .addProperty("query", new StringSchema()._enum(List.of(query.name())))
                .addProperty("key", new StringSchema())
                .addProperty("version", new IntegerSchema().format("int64"))
                .addProperty("payload", ref(query.responseType()))
                .required(List.of("query", "key", "version", "payload"));
        schemas.put(name + "QueryValue", value);
        Operation read = new Operation()
                .operationId("query" + name)
                .addParametersItem(new Parameter().in("path").name("key").required(true).schema(new StringSchema()))
                .responses(new ApiResponses()
                        .addApiResponse("200", json("Valeur courante", "#/components/schemas/" + name + "QueryValue"))
                        .addApiResponse("default", problem()));
        read.addExtension("x-joutio-topic", "/topic/queries/" + query.name() + "/{key}");
        read.addExtension("x-joutio-event", "#/components/schemas/" + name + "QueryValue");
        return new PathItem().get(read);
    }

    private PathItem readPath(QueryDeclaration<?> read) {
        String name = pascal(read.name());
        schemas.put(name + "QueryResult", result(read));
        Operation operation = new Operation()
                .operationId("query" + name)
                .responses(new ApiResponses()
                        .addApiResponse("200", json("Résultat", "#/components/schemas/" + name + "QueryResult"))
                        .addApiResponse("default", problem()));
        for (RecordComponent component : read.paramsType().getRecordComponents()) {
            boolean required = !component.getAnnotatedType().isAnnotationPresent(Nullable.class);
            operation.addParametersItem(new Parameter()
                    .in("query")
                    .name(component.getName())
                    .required(required)
                    .schema(parameter(component.getGenericType())));
        }
        return new PathItem().get(operation);
    }

    private Schema<?> result(QueryDeclaration<?> read) {
        Schema<?> element = read.responseType() == Integer.class ? new IntegerSchema() : ref(read.responseType());
        return switch (read.shape()) {
            case ONE -> element;
            case LIST -> new ArraySchema().items(element);
            case PAGE -> page(element);
        };
    }

    /** La page de recherche du SDK, typée par son élément. */
    private Schema<?> page(Schema<?> element) {
        ref(SearchResponse.class);
        Schema<?> page = new ObjectSchema();
        Map<String, Schema> properties = schemas.get("SearchResponse").getProperties();
        properties.forEach(page::addProperty);
        page.addProperty("content", new ArraySchema().items(element));
        page.setRequired(List.copyOf(properties.keySet()));
        return page;
    }

    /** Un paramètre d'URL : texte, nombre, booléen, énumération, date ou liste de ceux-ci. */
    private static Schema<?> parameter(Type type) {
        if (type instanceof ParameterizedType list) {
            return new ArraySchema().items(parameter(list.getActualTypeArguments()[0]));
        }
        Class<?> value = (Class<?>) type;
        if (value.isEnum()) {
            return new StringSchema()._enum(Arrays.stream(value.getEnumConstants()).map(String::valueOf).toList());
        }
        if (value == Boolean.class || value == boolean.class) {
            return new BooleanSchema();
        }
        if (value == Integer.class || value == int.class) {
            return new IntegerSchema();
        }
        return new StringSchema();
    }

    private PathItem commandPath(CommandDeclaration<?> command) {
        Operation send = new Operation()
                .operationId("command" + pascal(command.name()))
                .responses(new ApiResponses()
                        .addApiResponse("200", json("Commande acceptée", "#/components/schemas/CommandResult"))
                        .addApiResponse("default", problem()));
        if (command.hasBody()) {
            send.requestBody(new RequestBody().required(true).content(new Content().addMediaType(JSON,
                    new MediaType().schema(ref(command.bodyType())))));
        }
        return new PathItem().post(send);
    }

    /** Le schéma du type, ajouté aux composants avec ceux qu'il référence. */
    private Schema<?> ref(Class<?> type) {
        Map<String, Schema> found = converters.readAll(type);
        schemas.putAll(found);
        nullability(type, new HashSet<>());
        return new Schema<>().$ref("#/components/schemas/" + new NestedNames().name(type));
    }

    /** Champs requis, et {@code nullable} selon {@link Nullable}, pour le record et ceux qu'il contient. */
    private void nullability(Type type, Set<Class<?>> seen) {
        if (type instanceof ParameterizedType parameterized) {
            requiredPage(parameterized);
            Arrays.stream(parameterized.getActualTypeArguments()).forEach(argument -> nullability(argument, seen));
            return;
        }
        if (!(type instanceof Class<?> record) || !record.isRecord() || !seen.add(record)) {
            return;
        }
        Schema<?> schema = schemas.get(new NestedNames().name(record));
        Map<String, Schema> properties = schema == null ? null : schema.getProperties();
        if (properties == null) {
            // Un value object à un attribut n'a pas de schéma à lui : ses contenus sont à parcourir.
            if (record.getRecordComponents().length == 1) {
                nullability(record.getRecordComponents()[0].getGenericType(), seen);
            }
            return;
        }
        List<String> required = new ArrayList<>();
        for (RecordComponent component : record.getRecordComponents()) {
            Schema<?> property = properties.get(component.getName());
            if (property != null) {
                required.add(component.getName());
                if (component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                    // Un $ref ignore ses voisins : il est enveloppé pour porter nullable.
                    properties.put(component.getName(), property.get$ref() == null
                            ? property.nullable(true)
                            : new Schema<>().allOf(List.of(new Schema<>().$ref(property.get$ref()))).nullable(true));
                }
            }
            nullability(component.getGenericType(), seen);
        }
        schema.setRequired(required.isEmpty() ? null : required);
    }

    /** Les champs d'une page contenue dans un record ({@code SearchResponse<E>}) sont tous écrits. */
    private void requiredPage(ParameterizedType type) {
        if (type.getRawType() != SearchResponse.class
                || !(type.getActualTypeArguments()[0] instanceof Class<?> element)) {
            return;
        }
        Schema<?> page = schemas.get("SearchResponse" + new NestedNames().name(element));
        if (page != null && page.getProperties() != null) {
            page.setRequired(List.copyOf(page.getProperties().keySet()));
        }
    }

    private static ApiResponse json(String description, String schemaRef) {
        return new ApiResponse().description(description).content(new Content().addMediaType(JSON,
                new MediaType().schema(new Schema<>().$ref(schemaRef))));
    }

    private static ApiResponse problem() {
        return new ApiResponse().description("Problème RFC 7807").content(new Content().addMediaType(PROBLEM_JSON,
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ExceptionResponse"))));
    }

    /** {@code rooms-by-player} → {@code RoomsByPlayer}. */
    static String pascal(String name) {
        StringBuilder out = new StringBuilder();
        for (String part : name.split("-")) {
            if (!part.isEmpty()) {
                out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return out.toString();
    }

    /** Noms de schéma uniques pour les types imbriqués : {@code UserAccount.Suspension} → {@code UserAccountSuspension}. */
    static final class NestedNames extends TypeNameResolver {

        String name(Class<?> type) {
            return getNameOfClass(type);
        }

        @Override
        protected String getNameOfClass(Class<?> type) {
            return type.isMemberClass() ? getNameOfClass(type.getEnclosingClass()) + type.getSimpleName()
                    : type.getSimpleName();
        }
    }
}
