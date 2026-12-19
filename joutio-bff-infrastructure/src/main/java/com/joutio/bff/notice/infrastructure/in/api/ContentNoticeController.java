package com.joutio.bff.notice.infrastructure.in.api;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.notice.application.port.in.SubmitContentNoticeUseCase;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.infrastructure.in.api.request.SubmitContentNoticeRequest;
import com.joutio.bff.notice.infrastructure.in.api.response.ContentNoticeReceipt;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * {@code /api/public/content-notices} — formulaire de notification de contenu illicite (landing « Signaler un contenu »,
 * app), **sans authentification** (exception actée du 2026-11-15, chaîne {@code PublicApiSecurityConfiguration}).
 * Un joueur connecté y est noté comme notifiant. Répond {@code 202} avec l'identifiant de la notification, à rappeler dans tout échange.
 */
@RestController
@RequestMapping("/api/public/content-notices")
@PrimaryAdapter
public class ContentNoticeController {

    private final SubmitContentNoticeUseCase submitContentNotice;
    private final Clock clock;

    public ContentNoticeController(SubmitContentNoticeUseCase submitContentNotice, Clock clock) {
        this.submitContentNotice = submitContentNotice;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<ContentNoticeReceipt> submit(@Valid @RequestBody SubmitContentNoticeRequest request,
                                                   HttpServletRequest http,
                                                   Optional<SessionPlayer> player) {
        UserIdentifier reporter = player.map(SessionPlayer::userId).orElse(null);
        ContentNoticeIdentifier id = submitContentNotice.submit(request.toCommand(ContentNoticeIdentifier.random(), reporter,
                clientAddress(http), Instant.now(clock)));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ContentNoticeReceipt.of(id));
    }

    /** IP du client derrière l'ingress ({@code X-Forwarded-For}), sinon l'adresse de la connexion. */
    private static ClientAddress clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String address = request.getRemoteAddr();
        if (forwarded != null && !forwarded.isBlank()) {
            address = forwarded.split(",")[0].trim();
        }
        if (address == null || address.isBlank()) {
            return ClientAddress.UNKNOWN;
        }
        return new ClientAddress(address);
    }
}
