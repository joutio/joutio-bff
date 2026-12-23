package com.joutio.bff.contract;

import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.microservice.core.infrastructure.in.api.response.SortResponse;
import io.swagger.v3.oas.models.media.Schema;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Champs requis et {@code nullable} des schémas d'un contrat, lus sur les records : tout composant est écrit (requis),
 * {@code null} seulement s'il est {@link Nullable}. Le record et ceux qu'il contient sont parcourus.
 */
public final class RecordNullability {

    private static final SchemaNames NAMES = new SchemaNames();

    private final Map<String, Schema> schemas;
    private final boolean received;
    private final Set<Class<?>> seen = new HashSet<>();

    private RecordNullability(Map<String, Schema> schemas, boolean received) {
        this.schemas = schemas;
        this.received = received;
    }

    /** Applique la règle à une réponse et aux types qu'elle contient, dans {@code schemas}. */
    public static void applyToResponse(Map<String, Schema> schemas, Type type) {
        new RecordNullability(schemas, false).visit(type);
    }

    /**
     * Applique la règle à un corps reçu et aux types qu'il contient : Jackson n'en lit que les composants, une méthode
     * de validation ({@code @AssertTrue isXxx()}) n'est pas un champ à envoyer.
     */
    public static void applyToBody(Map<String, Schema> schemas, Type type) {
        new RecordNullability(schemas, true).visit(type);
    }

    private void visit(Type type) {
        if (type instanceof ParameterizedType parameterized) {
            requiredPage(parameterized);
            Arrays.stream(parameterized.getActualTypeArguments()).forEach(this::visit);
            return;
        }
        if (!(type instanceof Class<?> record) || !record.isRecord() || !seen.add(record)) {
            return;
        }
        Schema<?> schema = schemas.get(NAMES.name(record));
        Map<String, Schema> properties = schema == null ? null : schema.getProperties();
        if (properties == null) {
            // Un value object à un attribut n'a pas de schéma à lui : ses contenus sont à parcourir.
            if (record.getRecordComponents().length == 1) {
                visit(record.getRecordComponents()[0].getGenericType());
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
            visit(component.getGenericType());
        }
        if (received) {
            properties.keySet().retainAll(required);
        }
        schema.setRequired(required.isEmpty() ? null : required);
    }

    /** Les champs d'une page ({@code SearchResponse<E>}) sont tous écrits. */
    private void requiredPage(ParameterizedType type) {
        if (type.getRawType() != SearchResponse.class
                || !(type.getActualTypeArguments()[0] instanceof Class<?> element)) {
            return;
        }
        Schema<?> page = schemas.get("SearchResponse" + NAMES.name(element));
        if (page != null && page.getProperties() != null) {
            page.setRequired(List.copyOf(page.getProperties().keySet()));
        }
        visit(SortResponse.class);
    }
}
