package com.joutio.bff.share.infrastructure.in.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** L'app Android visée par un lien d'actifs et les empreintes de sa clé de signature. */
public record AssetLinkTarget(
        String namespace,
        @JsonProperty("package_name") String packageName,
        @JsonProperty("sha256_cert_fingerprints") List<String> sha256CertFingerprints) {
}
