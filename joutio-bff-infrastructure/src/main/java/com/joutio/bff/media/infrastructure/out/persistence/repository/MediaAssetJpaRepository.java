package com.joutio.bff.media.infrastructure.out.persistence.repository;

import com.joutio.bff.media.infrastructure.out.persistence.entity.MediaAssetJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaAssetJpaRepository extends JpaRepository<MediaAssetJpaEntity, UUID> {

    Optional<MediaAssetJpaEntity> findBySha256AndUploadedBy(String sha256, String uploadedBy);

    List<MediaAssetJpaEntity> findByUploadedBy(String uploadedBy);

    List<MediaAssetJpaEntity> findByObjectKey(String objectKey);

    List<MediaAssetJpaEntity> findByObjectKeyIn(Collection<String> objectKeys);

    List<MediaAssetJpaEntity> findAllByOrderByCreatedAtAsc();

    long countByObjectKey(String objectKey);

    long deleteByObjectKey(String objectKey);
}
