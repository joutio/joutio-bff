package com.joutio.bff.contract;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;

import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Map;

/**
 * Une {@code Map} à clés d'enum (réponses par choix, contenus par langue) est décrite par ses clés possibles, chacune
 * facultative, et aucune autre : le client tape {@code { A?: string, … }} au lieu d'un dictionnaire libre. Les clés sont
 * celles que Jackson écrit, lues en sérialisant chaque constante.
 */
public final class EnumKeyMapConverter implements ModelConverter {

    private final ObjectMapper mapper;

    public EnumKeyMapConverter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        JavaType javaType = mapper.constructType(type.getType());
        if (javaType.isMapLikeType() && javaType.getKeyType().isEnumType()) {
            Schema<?> value = context.resolve(new AnnotatedType(javaType.getContentType()).resolveAsRef(true));
            ObjectSchema schema = new ObjectSchema();
            for (Object constant : javaType.getKeyType().getRawClass().getEnumConstants()) {
                schema.addProperty(keyOf(constant), value);
            }
            schema.additionalProperties(false);
            return schema;
        }
        return chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
    }

    private String keyOf(Object constant) {
        try {
            return mapper.readTree(mapper.writeValueAsString(Map.of(constant, 0))).fieldNames().next();
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
