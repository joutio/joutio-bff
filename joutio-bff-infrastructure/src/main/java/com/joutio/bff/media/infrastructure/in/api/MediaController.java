package com.joutio.bff.media.infrastructure.in.api;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.media.application.port.in.ReadUploadedMediaUseCase;
import com.joutio.bff.media.application.port.in.UploadMediaUseCase;
import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.domain.model.ReadUploadedMediaQuery;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;

/**
 * {@code /api/media} : envoi d'images (JPEG, PNG, 5 Mo par défaut) vers le stockage objet MinIO, normalisées et
 * référencées par une URL publique immuable, ensuite attachée aux entités par les commandes d'image et de bannière.
 */
@RestController
@RequestMapping("/api/media")
@PrimaryAdapter
public class MediaController {

    private final UploadMediaUseCase uploadMedia;
    private final ReadUploadedMediaUseCase readUploadedMedia;
    private final Clock clock;

    public MediaController(UploadMediaUseCase uploadMedia, ReadUploadedMediaUseCase readUploadedMedia, Clock clock) {
        this.uploadMedia = uploadMedia;
        this.readUploadedMedia = readUploadedMedia;
        this.clock = clock;
    }

    /**
     * Envoi d'une image. {@code rightsDeclared=true} certifie que l'auteur détient les droits sur l'image (ou qu'elle
     * est libre de droits) selon les CGU {@code termsVersion} ; {@code sourceNote} (facultatif) indique l'auteur, la
     * licence ou la source. Sans déclaration : {@code 400 urn:joutio:bff:media:rightsNotDeclared}.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<UploadedMedia> upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "rightsDeclared", required = false) @Nullable Boolean rightsDeclared,
            @RequestParam(name = "termsVersion", required = false) @Nullable String termsVersion,
            @RequestParam(name = "sourceNote", required = false) @Nullable String sourceNote,
            SessionPlayer player) {
        Instant now = Instant.now(clock);
        MediaRightsDeclaration declaration = null;
        if (Boolean.TRUE.equals(rightsDeclared)) {
            declaration = new MediaRightsDeclaration(now, termsVersion, sourceNote);
        }
        UploadMediaCommand command = new UploadMediaCommand(MediaAssetIdentifier.random(),
                player.userId(),
                new MediaFile(contentOf(file)),
                declaration,
                now);
        UploadedMedia media = readUploadedMedia.uploaded(new ReadUploadedMediaQuery(uploadMedia.upload(command)));
        return ResponseEntity.created(URI.create(media.url())).body(media);
    }

    private static byte[] contentOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw BffError.MEDIA_INVALID_IMAGE.problem("fichier illisible");
        }
    }
}
