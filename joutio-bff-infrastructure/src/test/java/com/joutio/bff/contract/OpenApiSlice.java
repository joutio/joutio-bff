package com.joutio.bff.contract;

import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Ce qu'une tranche web ajoute pour écrire un contrat OpenAPI : springdoc en OpenAPI 3.0 et sa configuration commune
 * ({@link OpenApiContract}). Le {@code @WebMvcTest} qui l'accompagne choisit les contrôleurs ; le test porte lui-même
 * {@code @AutoConfigureMockMvc(addFilters = false)}, que celui de {@code @WebMvcTest} masquerait ici.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@ImportAutoConfiguration({
        org.springdoc.core.configuration.SpringDocConfiguration.class,
        org.springdoc.core.properties.SpringDocConfigProperties.class,
        org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration.class,
        org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration.class})
@TestPropertySource(properties = {
        "springdoc.api-docs.version=openapi_3_0",
        "springdoc.default-flat-param-object=true",
        "springdoc.default-produces-media-type=application/json"})
@Import(OpenApiContract.class)
@interface OpenApiSlice {
}
