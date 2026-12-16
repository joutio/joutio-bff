package com.joutio.bff.player.infrastructure.out.avatar;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.application.port.out.AvatarStylePort;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Lit le style d'un avatar dans ses options JSON (Jackson). */
@Component
@SecondaryAdapter
public class AvatarStyleAdapter implements AvatarStylePort {

    private final ObjectMapper objectMapper;

    public AvatarStyleAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<AvatarStyle> styleOf(AvatarOptions options) {
        JsonNode node;
        try {
            node = objectMapper.readTree(options.value());
        } catch (JsonProcessingException unreadable) {
            return Optional.empty();
        }
        if (node == null || !node.isObject()) {
            return Optional.empty();
        }
        String style = node.path("style").asText(AvatarStyle.MICAH.key());
        return AvatarStyle.of(style);
    }
}
