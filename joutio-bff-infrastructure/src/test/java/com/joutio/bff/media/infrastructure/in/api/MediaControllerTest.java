package com.joutio.bff.media.infrastructure.in.api;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.application.port.in.UploadMediaUseCase;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.infrastructure.in.api.BffProblemExceptionHandler;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MediaControllerTest {

    private static final String USER_ID = "user-1";
    private static final String URL = "https://media.example.test/joutio-media/uploads/abc.jpg";

    private final UploadMediaUseCase uploadMedia = mock(UploadMediaUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        TestSecurity.authenticate(USER_ID);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new MediaController(uploadMedia))
                .setControllerAdvice(new BffProblemExceptionHandler())
                
                .setCustomArgumentResolvers(TestSessions.resolver()).build();
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void upload_returns_created_media_view() throws Exception {
        when(uploadMedia.upload(any()))
                .thenReturn(new UploadedMedia(UUID.randomUUID(), URL, "image/jpeg", 1234, 100, 50));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1, 2, 3})))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", URL))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.url").value(URL))
                .andExpect(jsonPath("$.sizeBytes").value(1234))
                .andExpect(jsonPath("$.contentType").value("image/jpeg"))
                .andExpect(jsonPath("$.width").value(100))
                .andExpect(jsonPath("$.height").value(50));
    }

    @Test
    void upload_passes_the_player_file_and_rights_declaration() throws Exception {
        when(uploadMedia.upload(any()))
                .thenReturn(new UploadedMedia(UUID.randomUUID(), URL, "image/jpeg", 1234, 100, 50));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1, 2}))
                        .param("rightsDeclared", "true")
                        .param("termsVersion", " 2026-11-15 ")
                        .param("sourceNote", "  "))
                .andExpect(status().isCreated());

        ArgumentCaptor<UploadMediaCommand> command = ArgumentCaptor.forClass(UploadMediaCommand.class);
        verify(uploadMedia).upload(command.capture());
        assertThat(command.getValue().uploadedBy().value()).isEqualTo(USER_ID);
        assertThat(command.getValue().file().content()).containsExactly(1, 2);
        assertThat(command.getValue().rightsDeclaration()).isNotNull();
        assertThat(command.getValue().rightsDeclaration().termsVersion()).isEqualTo("2026-11-15");
        assertThat(command.getValue().rightsDeclaration().sourceNote()).isNull();
    }

    @Test
    void upload_without_declaration_sends_none() throws Exception {
        when(uploadMedia.upload(any()))
                .thenReturn(new UploadedMedia(UUID.randomUUID(), URL, "image/jpeg", 1234, 100, 50));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1})))
                .andExpect(status().isCreated());

        ArgumentCaptor<UploadMediaCommand> command = ArgumentCaptor.forClass(UploadMediaCommand.class);
        verify(uploadMedia).upload(command.capture());
        assertThat(command.getValue().rightsDeclaration()).isNull();
    }

    @Test
    void upload_maps_missing_declaration_to_400() throws Exception {
        when(uploadMedia.upload(any())).thenThrow(BffError.MEDIA_RIGHTS_NOT_DECLARED.problem());

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:media:rightsNotDeclared"));
    }

    @Test
    void upload_rejects_an_empty_file() throws Exception {
        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[0])))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:media:fileMissing"));
    }

    @Test
    void upload_maps_too_large_to_413() throws Exception {
        when(uploadMedia.upload(any()))
                .thenThrow(BffError.MEDIA_TOO_LARGE.problem("trop gros"));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1})))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void upload_maps_quota_to_429() throws Exception {
        when(uploadMedia.upload(any()))
                .thenThrow(BffError.MEDIA_QUOTA_EXCEEDED.problem("quota"));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1})))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void upload_maps_storage_failure_to_503() throws Exception {
        when(uploadMedia.upload(any()))
                .thenThrow(BffError.MEDIA_STORAGE_UNAVAILABLE.problem("stockage"));

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", new byte[]{1})))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void upload_maps_unsupported_format_to_400() throws Exception {
        when(uploadMedia.upload(any()))
                .thenThrow(BffError.MEDIA_UNSUPPORTED_FORMAT.problem());

        mockMvc.perform(multipart("/api/media")
                        .file(new MockMultipartFile("file", "cover.svg", "image/svg+xml", new byte[]{1})))
                .andExpect(status().isBadRequest());
    }
}
