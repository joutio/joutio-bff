package com.joutio.bff.moderation.infrastructure.in.api;

import com.joutio.bff.media.application.service.MediaAssetService;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.PurgeMediaOrphansCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ListMediaObjectsQuery;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.model.ReadMediaUsageQuery;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObject;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsage;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.infrastructure.in.api.BffProblemExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MediaAdminControllerTest {

    private static final String KEY = "uploads/a.jpg";

    private final MediaAssetService mediaAssetService = mock(MediaAssetService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new MediaAdminController(mediaAssetService,
                        mediaAssetService,
                        mediaAssetService,
                        mediaAssetService,
                        mediaAssetService,
                        mediaAssetService,
                        mediaAssetService))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
    }

    @Test
    void objects_forwards_filters_and_returns_page() throws Exception {
        AdminMediaObject object = new AdminMediaObject(KEY, "UPLOAD", "https://media.test/" + KEY,
                100, Instant.parse("2026-10-13T08:00:00Z"), 1, List.of("user-1"), 2L);
        when(mediaAssetService.list(ListMediaObjectsQuery.of(MediaOrigin.SEED, "cover", new MediaObjectCursor("cursor-1"), 10)))
                .thenReturn(CompletableFuture.completedFuture(new AdminMediaObjects(List.of(object), null)));

        MvcResult result = mockMvc.perform(get("/api/admin/media/objects")
                        .param("origin", "SEED")
                        .param("q", "cover")
                        .param("cursor", "cursor-1")
                        .param("size", "10"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objects[0].key").value(KEY))
                .andExpect(jsonPath("$.objects[0].origin").value("UPLOAD"))
                .andExpect(jsonPath("$.objects[0].url").value("https://media.test/" + KEY))
                .andExpect(jsonPath("$.objects[0].sizeBytes").value(100))
                .andExpect(jsonPath("$.objects[0].lastModified").exists())
                .andExpect(jsonPath("$.objects[0].assetCount").value(1))
                .andExpect(jsonPath("$.objects[0].uploaders[0]").value("user-1"))
                .andExpect(jsonPath("$.objects[0].referenceCount").value(2))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());
    }

    @Test
    void stats_returns_aggregates() throws Exception {
        when(mediaAssetService.stats()).thenReturn(new AdminMediaStats(
                List.of(new AdminMediaStats.BucketStats("UPLOAD", 2, 300)),
                new AdminMediaStats.AssetStats(2, 300, 1), 1, 50, 0, false));

        mockMvc.perform(get("/api/admin/media/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buckets[0].origin").value("UPLOAD"))
                .andExpect(jsonPath("$.buckets[0].count").value(2))
                .andExpect(jsonPath("$.buckets[0].bytes").value(300))
                .andExpect(jsonPath("$.assets.count").value(2))
                .andExpect(jsonPath("$.assets.bytes").value(300))
                .andExpect(jsonPath("$.orphanObjectCount").value(1))
                .andExpect(jsonPath("$.orphanObjectBytes").value(50))
                .andExpect(jsonPath("$.danglingAssetCount").value(0))
                .andExpect(jsonPath("$.truncated").value(false))
                .andExpect(jsonPath("$.assets.owners").value(1));
    }

    @Test
    void orphans_returns_both_directions() throws Exception {
        when(mediaAssetService.orphans()).thenReturn(new AdminMediaOrphans(List.of(), List.of()));

        mockMvc.perform(get("/api/admin/media/orphans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objects").isArray())
                .andExpect(jsonPath("$.assets").isArray());
    }

    @Test
    void usage_returns_page() throws Exception {
        when(mediaAssetService.usage(ReadMediaUsageQuery.of(0, 50)))
                .thenReturn(AdminMediaUsagePage.of(List.of(new AdminMediaUsage("user-1", 2, 300)), 0, 50, 1));

        mockMvc.perform(get("/api/admin/media/usage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].uploadedBy").value("user-1"))
                .andExpect(jsonPath("$.content[0].assetCount").value(2))
                .andExpect(jsonPath("$.content[0].bytes").value(300))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void delete_object_forwards_key_and_force() throws Exception {
        when(mediaAssetService.delete(new DeleteMediaObjectCommand(new MediaObjectKey(KEY), true)))
                .thenReturn(CompletableFuture.completedFuture(new AdminMediaDeleteResult(1, 2)));

        MvcResult result = mockMvc.perform(delete("/api/admin/media/objects")
                        .param("key", KEY)
                        .param("force", "true"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedObjects").value(1))
                .andExpect(jsonPath("$.deletedAssets").value(2));
    }

    @Test
    void delete_object_maps_referenced_conflict_to_409() throws Exception {
        when(mediaAssetService.delete(new DeleteMediaObjectCommand(new MediaObjectKey(KEY), false)))
                .thenReturn(CompletableFuture.failedFuture(BffError.MEDIA_OBJECT_REFERENCED.problem()
                        .with("objectKey", KEY)
                        .with("references", 3)));

        MvcResult result = mockMvc.perform(delete("/api/admin/media/objects").param("key", KEY))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.context.references").value(3));
    }

    @Test
    void delete_asset_maps_unknown_to_404() throws Exception {
        UUID mediaId = UUID.randomUUID();
        when(mediaAssetService.delete(new DeleteMediaAssetCommand(new MediaAssetIdentifier(mediaId))))
                .thenThrow(BffError.MEDIA_NOT_FOUND.problem().with("mediaId", mediaId.toString()));

        mockMvc.perform(delete("/api/admin/media/assets/{mediaId}", mediaId))
                .andExpect(status().isNotFound());
    }

    @Test
    void purge_orphans_returns_report() throws Exception {
        when(mediaAssetService.purgeOrphans(new PurgeMediaOrphansCommand()))
                .thenReturn(CompletableFuture.completedFuture(new AdminMediaPurge(1, 1, 2)));

        MvcResult result = mockMvc.perform(post("/api/admin/media/purge-orphans"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skippedReferenced").value(2));
        verify(mediaAssetService).purgeOrphans(new PurgeMediaOrphansCommand());
    }
}
