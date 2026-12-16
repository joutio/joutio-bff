package com.joutio.bff.catalog.infrastructure.in.declaration;

import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.oas.models.media.Schema;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;

import java.lang.reflect.Type;
import java.util.Iterator;
import java.util.List;

/**
 * Décrit un value object ou un identifiant à un seul attribut comme cet attribut, ainsi que le BFF l'écrit
 * ({@code JoutioJMoleculesModule} du SDK, même règle) : {@code PlayerIdentifier} est une chaîne,
 * {@code TopicNames} une map.
 */
final class SingleValueConverter implements ModelConverter {

    private final ObjectMapper mapper;

    SingleValueConverter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        JavaType javaType = mapper.constructType(type.getType());
        BeanDescription description = mapper.getSerializationConfig().introspect(javaType);
        if (isSingleValueWrapper(description)) {
            BeanPropertyDefinition attribute = description.findProperties().getFirst();
            Type attributeType = attribute.getPrimaryType();
            AnnotatedType inner = new AnnotatedType(attributeType)
                    .resolveAsRef(type.isResolveAsRef())
                    .schemaProperty(type.isSchemaProperty())
                    .skipSchemaName(type.isSkipSchemaName())
                    .propertyName(type.getPropertyName())
                    .parent(type.getParent())
                    .ctxAnnotations(type.getCtxAnnotations())
                    .jsonViewAnnotation(type.getJsonViewAnnotation());
            return context.resolve(inner);
        }
        if (chain.hasNext()) {
            return chain.next().resolve(type, context, chain);
        }
        return null;
    }

    private static boolean isSingleValueWrapper(BeanDescription description) {
        Class<?> raw = description.getBeanClass();
        boolean wrapper = ValueObject.class.isAssignableFrom(raw) || Identifier.class.isAssignableFrom(raw);
        if (!wrapper) {
            return false;
        }
        List<BeanPropertyDefinition> properties = description.findProperties();
        return properties.size() == 1;
    }
}
