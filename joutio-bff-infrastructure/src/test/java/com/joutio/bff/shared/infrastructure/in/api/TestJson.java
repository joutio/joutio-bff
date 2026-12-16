package com.joutio.bff.shared.infrastructure.in.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.microservice.autoconfigure.jackson.JoutioJMoleculesModule;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

/** Le JSON du BFF : identifiants et value objects à plat, comme en production. */
final class TestJson {

    private TestJson() {
    }

    static MappingJackson2HttpMessageConverter converter() {
        ObjectMapper objectMapper = new ObjectMapper()
                .findAndRegisterModules()
                .registerModule(new JoutioJMoleculesModule());
        return new MappingJackson2HttpMessageConverter(objectMapper);
    }
}
