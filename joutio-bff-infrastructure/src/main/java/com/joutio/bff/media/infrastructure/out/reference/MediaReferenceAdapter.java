package com.joutio.bff.media.infrastructure.out.reference;

import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.bff.media.application.port.out.MediaReferencePort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Références des images dans les autres services, par le bus de requêtes (theme : couverture, bannière de sujet et
 * illustration de question ; player : bannière de profil), additionnées par URL.
 */
@Component
@SecondaryAdapter
public class MediaReferenceAdapter implements MediaReferencePort {

    private final QueryGateway queryGateway;

    public MediaReferenceAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<MediaReferences> countReferences(List<MediaUrl> urls) {
        if (urls.isEmpty()) {
            return CompletableFuture.completedFuture(MediaReferences.NONE);
        }
        List<String> values = urls.stream()
                .map(MediaUrl::value)
                .toList();
        CompletableFuture<List<com.joutio.theme.domain.query.ImageReferenceCount>> themeCounts =
                queryGateway.query(new TopicQuery.CountImageReferencesQuery(values),
                        QueryResponseTypes.multipleInstancesOf(
                                com.joutio.theme.domain.query.ImageReferenceCount.class));
        CompletableFuture<List<com.joutio.player.domain.query.ImageReferenceCount>> profileCounts =
                queryGateway.query(new ProfileQuery.CountImageReferencesQuery(values),
                        QueryResponseTypes.multipleInstancesOf(
                                com.joutio.player.domain.query.ImageReferenceCount.class));
        return themeCounts.thenCombine(profileCounts, MediaReferenceAdapter::merge);
    }

    private static MediaReferences merge(List<com.joutio.theme.domain.query.ImageReferenceCount> themeCounts,
                                         List<com.joutio.player.domain.query.ImageReferenceCount> profileCounts) {
        Map<MediaUrl, Long> counts = new HashMap<>();
        themeCounts.forEach(count -> counts.merge(new MediaUrl(count.imageUrl()), count.count(), Long::sum));
        profileCounts.forEach(count -> counts.merge(new MediaUrl(count.imageUrl()), count.count(), Long::sum));
        return new MediaReferences(counts);
    }
}
