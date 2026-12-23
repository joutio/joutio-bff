package com.joutio.bff.contract;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Lit le contrat servi par springdoc et l'écrit là où les clients le prennent pour générer leurs types. */
final class OpenApiDocument {

    private OpenApiDocument() {
    }

    static JsonNode write(MockMvc mockMvc, Path output) throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        JsonNode written = Json.mapper().readTree(body);
        Files.createDirectories(output.getParent());
        Files.writeString(output, Json.pretty(written));
        return written;
    }

    static List<String> paths(JsonNode written) {
        List<String> paths = new ArrayList<>();
        written.path("paths").fieldNames().forEachRemaining(paths::add);
        return paths;
    }
}
