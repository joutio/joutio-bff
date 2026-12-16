package com.joutio.bff.share.infrastructure.in.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Les apps ({@code TEAMID.bundle}) et les chemins qu'elles ouvrent. */
public record AppLinkDetails(@JsonProperty("appIDs") List<String> appIds, List<AppLinkComponent> components) {
}
