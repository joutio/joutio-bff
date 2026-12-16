package com.joutio.bff.media.infrastructure.in.api;

import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.domain.port.in.UploadMediaUseCase;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.security.SecurityHelper;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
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

    public MediaController(UploadMediaUseCase uploadMedia) {
        this.uploadMedia = uploadMedia;
    }

    /**
     * Envoi d'une image. {@code rightsDeclared=true} certifie que l'auteur détient les droits sur l'image (ou qu'elle
     * est libre de droits) selon les CGU {@code termsVersion} ; {@code sourceNote} (facultatif) indique l'auteur, la
     * licence ou la source. Sans déclaration : {@code 400 urn:joutio:bff:media:rightsNotDeclared}.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedMedia> upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "rightsDeclared", required = false) @Nullable Boolean rightsDeclared,
            @RequestParam(name = "termsVersion", required = false) @Nullable String termsVersion,
            @RequestParam(name = "sourceNote", required = false) @Nullable String sourceNote) {
        MediaRightsDeclaration declaration = null;
        if (Boolean.TRUE.equals(rightsDeclared)) {
            declaration = new MediaRightsDeclaration(Instant.now(), termsVersion, sourceNote);
        }
        UploadMediaCommand command = new UploadMediaCommand(new UserIdentifier(SecurityHelper.getUserId()),
                new MediaFile(contentOf(file)),
                declaration);
        UploadedMedia media = uploadMedia.upload(command);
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
