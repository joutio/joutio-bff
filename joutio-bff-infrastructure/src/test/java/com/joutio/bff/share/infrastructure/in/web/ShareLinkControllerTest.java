package com.joutio.bff.share.infrastructure.in.web;

import com.joutio.bff.share.application.port.in.ReadProfileSharePageUseCase;
import com.joutio.bff.share.application.port.in.ReadRoomSharePageUseCase;
import com.joutio.bff.share.application.port.in.ReadTopicSharePageUseCase;
import com.joutio.bff.share.domain.model.ReadRoomSharePageQuery;
import com.joutio.bff.share.domain.model.SharePageKind;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.bff.share.infrastructure.config.ShareProperties;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les pages {@code go.joutio.com} et les déclarations Universal Links / App Links, au JSON inchangé. */
class ShareLinkControllerTest {

    private final ReadProfileSharePageUseCase profiles = mock(ReadProfileSharePageUseCase.class);
    private final ReadTopicSharePageUseCase topics = mock(ReadTopicSharePageUseCase.class);
    private final ReadRoomSharePageUseCase rooms = mock(ReadRoomSharePageUseCase.class);
    private final ShareProperties properties = new ShareProperties(
            "https://app.joutio.com",
            "https://apps.apple.com/app/id1",
            "com.joutio.app",
            List.of("TEAM.com.joutio.app", " "),
            List.of("AB:CD", ""),
            "https://joutio.com/og.png");
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new ShareLinkController(profiles, topics, rooms, properties, Clock.systemUTC()))
            .build();

    @Test
    void apple_app_site_association_declares_the_shared_paths() throws Exception {
        mockMvc.perform(get("/.well-known/apple-app-site-association"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=3600"))
                .andExpect(content().json("""
                        {"applinks":{"details":[{"appIDs":["TEAM.com.joutio.app"],
                          "components":[{"/":"/p/*"},{"/":"/t/*"},{"/":"/j/*"}]}]}}
                        """, true));
    }

    @Test
    void asset_links_delegate_every_url_to_the_android_app() throws Exception {
        mockMvc.perform(get("/.well-known/assetlinks.json"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=3600"))
                .andExpect(content().json("""
                        [{"relation":["delegate_permission/common.handle_all_urls"],
                          "target":{"namespace":"android_app","package_name":"com.joutio.app",
                                    "sha256_cert_fingerprints":["AB:CD"]}}]
                        """, true));
    }

    @Test
    void a_room_link_is_rendered_and_never_cached() throws Exception {
        SharePage page = new SharePage(
                SharePageKind.ROOM, "Un défi t'attend sur Joutio", "Rejoins", "https://joutio.com/og.png", "/join/r1");
        when(rooms.room(new ReadRoomSharePageQuery(new RoomIdentifier("r1")))).thenReturn(CompletableFuture.completedFuture(page));

        MvcResult result = mockMvc.perform(get("/go/j/r1")).andReturn();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("https://go.joutio.com/j/r1")));
    }

    @Test
    void a_malformed_identifier_is_not_found() throws Exception {
        MvcResult result = mockMvc.perform(get("/go/p/a.b")).andReturn();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isNotFound());

        verifyNoInteractions(profiles);
    }
}
