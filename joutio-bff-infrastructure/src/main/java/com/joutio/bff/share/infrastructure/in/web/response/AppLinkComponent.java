package com.joutio.bff.share.infrastructure.in.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Un motif de chemin de l'AASA, écrit {@code {"/": "/p/*"}}. */
public record AppLinkComponent(@JsonProperty("/") String path) {
}
