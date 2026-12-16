package com.joutio.bff.moderation.infrastructure.in.api;

import com.joutio.bff.moderation.infrastructure.in.api.request.DecideContentNoticeRequest;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.domain.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.domain.query.ContentNotice;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.security.SecurityHelper;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * {@code /api/admin/content-notices} — file des notifications de contenu de la console (page « Notifications ») et
 * décision motivée. L'action (retirer l'image, fermer le sujet) passe par les endpoints admin média et sujets.
 */
@RestController
@RequestMapping("/api/admin/content-notices")
@PreAuthorize("hasRole('ADMIN')")
@PrimaryAdapter
public class ContentNoticeAdminController {

    private final SearchContentNoticesUseCase searchContentNotices;
    private final DecideContentNoticeUseCase decideContentNotice;

    public ContentNoticeAdminController(SearchContentNoticesUseCase searchContentNotices,
                                        DecideContentNoticeUseCase decideContentNotice) {
        this.searchContentNotices = searchContentNotices;
        this.decideContentNotice = decideContentNotice;
    }

    @GetMapping
    public ResponseEntity<List<ContentNotice>> list(@RequestParam(required = false) ContentNoticeStatus status,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(searchContentNotices.search(status, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<ContentNoticeSummary> summary() {
        return ResponseEntity.ok(searchContentNotices.summary());
    }

    @PostMapping("/{id}/decision")
    public ResponseEntity<ContentNotice> decide(@PathVariable UUID id,
                                                @Valid @RequestBody DecideContentNoticeRequest request) {
        UserIdentifier admin = new UserIdentifier(SecurityHelper.getUserId());
        ContentNotice decided = decideContentNotice.decide(request.toCommand(new ContentNoticeIdentifier(id), admin));
        return ResponseEntity.ok(decided);
    }
}
