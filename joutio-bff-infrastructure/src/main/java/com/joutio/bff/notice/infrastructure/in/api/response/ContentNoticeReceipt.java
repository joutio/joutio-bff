package com.joutio.bff.notice.infrastructure.in.api.response;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;

/** Accusé de réception d'une notification : son identifiant, à rappeler dans tout échange. */
public record ContentNoticeReceipt(String id) {

    public static ContentNoticeReceipt of(ContentNoticeIdentifier id) {
        return new ContentNoticeReceipt(id.value().toString());
    }
}
