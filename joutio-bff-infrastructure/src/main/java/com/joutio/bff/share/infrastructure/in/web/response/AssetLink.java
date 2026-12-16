package com.joutio.bff.share.infrastructure.in.web.response;

import java.util.List;

/** Une déclaration de {@code /.well-known/assetlinks.json} : l'app Android ouvre tous les liens du domaine. */
public record AssetLink(List<String> relation, AssetLinkTarget target) {

    /** Empreintes vides ignorées. */
    public static AssetLink handleAllUrls(String androidPackage, List<String> androidSha256) {
        List<String> fingerprints = androidSha256.stream()
                .filter(sha -> !sha.isBlank())
                .toList();
        AssetLinkTarget target = new AssetLinkTarget("android_app", androidPackage, fingerprints);
        return new AssetLink(List.of("delegate_permission/common.handle_all_urls"), target);
    }
}
