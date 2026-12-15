package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import java.util.List;

/**
 * Page d'objets du bucket. Pagination par curseur du stockage S3 ({@code nextCursor} absent en
 * fin de listing) — le tri suit l'ordre lexicographique des clés, imposé par S3.
 */
@QueryModel
public record AdminMediaObjects(List<AdminMediaObject> objects, String nextCursor) {
}
