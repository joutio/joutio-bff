package com.joutio.bff.contract;

import com.joutio.bff.action.workshop.QuestionWorkshopController;
import com.joutio.bff.media.infrastructure.in.api.MediaAdminController;
import com.joutio.bff.media.infrastructure.in.api.MediaController;
import com.joutio.bff.notice.infrastructure.in.api.ContentNoticeAdminController;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * Les contrôleurs REST appelés par la console d'exploitation, ceux que décrit le contrat admin : la composition
 * {@code admin} (comptes, questions, sujets), le stockage média et les notifications de contenu, plus les actions
 * partagées avec les apps que la console emploie (édition et cycle de vie d'une question, dépôt d'une image).
 */
public class AdminApiControllers implements TypeFilter {

    private static final String PACKAGE = "com.joutio.bff.admin.";

    private static final Set<String> OUTSIDE_ADMIN = Set.of(
            MediaAdminController.class.getName(),
            ContentNoticeAdminController.class.getName(),
            QuestionWorkshopController.class.getName(),
            MediaController.class.getName());

    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
        if (!reader.getAnnotationMetadata().hasAnnotation(RestController.class.getName())) {
            return false;
        }
        String name = reader.getClassMetadata().getClassName();
        return OUTSIDE_ADMIN.contains(name) || name.startsWith(PACKAGE);
    }
}
