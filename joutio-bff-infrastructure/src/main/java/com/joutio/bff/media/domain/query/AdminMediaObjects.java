package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaObjectCursor;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Page d'objets du bucket. Pagination par curseur du stockage S3 ({@code nextCursor} absent en fin de listing) ; le tri
 * suit l'ordre lexicographique des clés, imposé par S3.
 */
@QueryModel
public record AdminMediaObjects(List<AdminMediaObject> objects, @Nullable String nextCursor) {

    public static AdminMediaObjects of(List<AdminMediaObject> objects, @Nullable MediaObjectCursor next) {
        String nextCursor = null;
        if (next != null) {
            nextCursor = next.value();
        }
        return new AdminMediaObjects(objects, nextCursor);
    }
}
