package com.joutio.bff.contract;

import com.joutio.bff.account.infrastructure.in.api.MeController;
import com.joutio.bff.media.infrastructure.in.api.MediaController;
import com.joutio.bff.notice.infrastructure.in.api.ContentNoticeController;
import com.joutio.bff.shared.infrastructure.in.api.ClockController;
import com.joutio.bff.telemetry.infrastructure.in.api.TelemetryController;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * Les contrôleurs REST appelés par les apps joueur, ceux que décrit le contrat : écrans, actions, et les routes hors
 * écrans (médias, code de suppression, notification de contenu, horloge, télémétrie). L'administration ({@link
 * AdminApiControllers}) et les liens de partage (pages HTML) n'en sont pas.
 */
public class ClientApiControllers implements TypeFilter {

    private static final Set<String> PACKAGES = Set.of("com.joutio.bff.screen.", "com.joutio.bff.action.");

    private static final Set<String> OUTSIDE_SCREENS = Set.of(
            MeController.class.getName(),
            MediaController.class.getName(),
            ContentNoticeController.class.getName(),
            ClockController.class.getName(),
            TelemetryController.class.getName());

    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
        if (!reader.getAnnotationMetadata().hasAnnotation(RestController.class.getName())) {
            return false;
        }
        String name = reader.getClassMetadata().getClassName();
        return OUTSIDE_SCREENS.contains(name) || PACKAGES.stream().anyMatch(name::startsWith);
    }
}
