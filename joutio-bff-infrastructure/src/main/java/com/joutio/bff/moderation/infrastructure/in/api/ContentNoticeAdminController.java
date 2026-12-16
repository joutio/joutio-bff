package com.joutio.bff.moderation.infrastructure.in.api;

import com.joutio.bff.moderation.infrastructure.in.api.request.DecideContentNoticeRequest;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.application.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import com.joutio.bff.session.domain.model.SessionPlayer;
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
    public ResponseEntity<List<ContentNoticeEntry>> list(@RequestParam(required = false) ContentNoticeStatus status,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(searchContentNotices.search(status, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<ContentNoticeSummary> summary() {
        return ResponseEntity.ok(searchContentNotices.summary());
    }

    @PostMapping("/{id}/decision")
    public ResponseEntity<ContentNoticeEntry> decide(@PathVariable UUID id,
                                                @Valid @RequestBody DecideContentNoticeRequest request,
                                                SessionPlayer admin) {
        ContentNoticeIdentifier noticeId = new ContentNoticeIdentifier(id);
        ContentNoticeEntry decided = decideContentNotice.decide(request.toCommand(noticeId, admin.userId()));
        return ResponseEntity.ok(decided);
    }
}
