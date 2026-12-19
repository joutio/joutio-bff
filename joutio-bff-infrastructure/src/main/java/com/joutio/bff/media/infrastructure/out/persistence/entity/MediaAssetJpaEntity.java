package com.joutio.bff.media.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Image déposée, stockée dans MinIO (table {@code media_asset}). */
@Entity
@Table(name = "media_asset")
@Getter
@Setter
@NoArgsConstructor
public class MediaAssetJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    /** Version optimiste ; {@code null} pour une image jamais enregistrée. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
    @Column(name = "object_key", nullable = false, length = 512)
    private String objectKey;
    @Column(name = "url", nullable = false, length = 1024)
    private String url;
    @Column(name = "content_type", nullable = false, length = 64)
    private String contentType;
    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;
    @Column(name = "width", nullable = false)
    private int width;
    @Column(name = "height", nullable = false)
    private int height;
    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;
    @Column(name = "uploaded_by", nullable = false, length = 64)
    private String uploadedBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "rights_declared_at")
    private Instant rightsDeclaredAt;
    @Column(name = "terms_version", length = 32)
    private String termsVersion;
    @Column(name = "source_note", length = 255)
    private String sourceNote;
}
