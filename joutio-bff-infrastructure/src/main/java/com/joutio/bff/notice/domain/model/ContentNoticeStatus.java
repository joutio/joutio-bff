package com.joutio.bff.notice.domain.model;

/** Où en est une notification : reçue, suivie d'une action, ou rejetée. */
public enum ContentNoticeStatus {
    RECEIVED,
    ACTIONED,
    REJECTED
}
