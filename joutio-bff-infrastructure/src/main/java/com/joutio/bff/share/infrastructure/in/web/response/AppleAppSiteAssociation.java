package com.joutio.bff.share.infrastructure.in.web.response;

import java.util.List;

/** {@code /.well-known/apple-app-site-association} : les Universal Links que l'app iOS intercepte. */
public record AppleAppSiteAssociation(AppLinks applinks) {

    /** Les chemins {@code /p/*}, {@code /t/*} et {@code /j/*} pour les apps déclarées (identifiants vides ignorés). */
    public static AppleAppSiteAssociation of(List<String> appleAppIds) {
        List<String> appIds = appleAppIds.stream()
                .filter(id -> !id.isBlank())
                .toList();
        List<AppLinkComponent> components = List.of(
                new AppLinkComponent("/p/*"),
                new AppLinkComponent("/t/*"),
                new AppLinkComponent("/j/*"));
        AppLinkDetails details = new AppLinkDetails(appIds, components);
        return new AppleAppSiteAssociation(new AppLinks(List.of(details)));
    }
}
