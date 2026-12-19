package com.joutio.bff.moderation.infrastructure.in.api;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.joutio.bff.notice.application.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.ReadContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.application.port.in.SummarizeContentNoticesUseCase;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le JSON de la file des notifications de la console : noms et formes des champs servis, exactement. */
class ContentNoticeAdminControllerTest {

    private static final UUID NOTICE_ID = UUID.fromString("7d1f0c2e-4b8a-4f3e-9a51-2c6b8e0d1a77");
    private static final Instant RECEIVED_AT = Instant.parse("2026-11-15T10:00:00Z");
    private static final Instant DECIDED_AT = Instant.parse("2026-11-15T11:00:00Z");

    private final SearchContentNoticesUseCase searchContentNotices = mock(SearchContentNoticesUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder springBootDefaults = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        MappingJackson2HttpMessageConverter converter =
                new MappingJackson2HttpMessageConverter(springBootDefaults.build());
        ContentNoticeAdminController controller = new ContentNoticeAdminController(
                searchContentNotices,
                mock(SummarizeContentNoticesUseCase.class),
                mock(DecideContentNoticeUseCase.class),
                mock(ReadContentNoticeUseCase.class),
                Clock.fixed(DECIDED_AT, ZoneOffset.UTC));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(converter)
                .build();
    }

    @Test
    void the_queue_serves_each_notice_with_its_decision_flat() throws Exception {
        ContentNoticeDecision decision = new ContentNoticeDecision(
                ContentNoticeOutcome.TOPIC_CLOSED,
                "Image reproduite sans droit",
                new UserIdentifier("admin-1"),
                DECIDED_AT);
        ContentNoticeEntry entry = ContentNoticeEntry.of(
                new ContentNoticeIdentifier(NOTICE_ID),
                ContentNoticeStatus.ACTIONED,
                new Notifier("Ana Martin", "ana@example.test", NotifierQuality.RIGHTS_HOLDER),
                new NoticedContent("https://go.joutio.com/t/topic-1", ContentNoticeCategory.COPYRIGHT),
                new ContentNoticeClaim("La vignette du sujet reproduit ma photographie.", "Photo publiée sur mon site"),
                new UserIdentifier("player-1"),
                RECEIVED_AT,
                decision);
        when(searchContentNotices.search(SearchContentNoticesQuery.of(null, 0, 20))).thenReturn(List.of(entry));

        mockMvc.perform(get("/api/admin/content-notices"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{
                          "id": "7d1f0c2e-4b8a-4f3e-9a51-2c6b8e0d1a77",
                          "status": "ACTIONED",
                          "notifierName": "Ana Martin",
                          "notifierEmail": "ana@example.test",
                          "notifierQuality": "RIGHTS_HOLDER",
                          "contentUrl": "https://go.joutio.com/t/topic-1",
                          "category": "COPYRIGHT",
                          "description": "La vignette du sujet reproduit ma photographie.",
                          "rightsEvidence": "Photo publiée sur mon site",
                          "goodFaith": true,
                          "reporterUserId": "player-1",
                          "receivedAt": "2026-11-15T10:00:00Z",
                          "decidedAt": "2026-11-15T11:00:00Z",
                          "decidedBy": "admin-1",
                          "decision": "TOPIC_CLOSED",
                          "decisionReason": "Image reproduite sans droit"
                        }]
                        """, true));
    }

    @Test
    void a_notice_awaiting_a_decision_serves_its_decision_fields_as_null() throws Exception {
        ContentNoticeEntry entry = ContentNoticeEntry.of(
                new ContentNoticeIdentifier(NOTICE_ID),
                ContentNoticeStatus.RECEIVED,
                new Notifier("Ana Martin", "ana@example.test", NotifierQuality.THIRD_PARTY),
                new NoticedContent("https://go.joutio.com/t/topic-1", ContentNoticeCategory.OTHER_ILLEGAL),
                new ContentNoticeClaim("La vignette du sujet reproduit ma photographie.", null),
                null,
                RECEIVED_AT,
                null);
        when(searchContentNotices.search(SearchContentNoticesQuery.of(ContentNoticeStatus.RECEIVED, 0, 20))).thenReturn(List.of(entry));

        mockMvc.perform(get("/api/admin/content-notices").param("status", "RECEIVED"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{
                          "id": "7d1f0c2e-4b8a-4f3e-9a51-2c6b8e0d1a77",
                          "status": "RECEIVED",
                          "notifierName": "Ana Martin",
                          "notifierEmail": "ana@example.test",
                          "notifierQuality": "THIRD_PARTY",
                          "contentUrl": "https://go.joutio.com/t/topic-1",
                          "category": "OTHER_ILLEGAL",
                          "description": "La vignette du sujet reproduit ma photographie.",
                          "rightsEvidence": null,
                          "goodFaith": true,
                          "reporterUserId": null,
                          "receivedAt": "2026-11-15T10:00:00Z",
                          "decidedAt": null,
                          "decidedBy": null,
                          "decision": null,
                          "decisionReason": null
                        }]
                        """, true));
    }
}
