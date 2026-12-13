package com.smartparking.model;

/** Trạng thái lượt gửi xe (cột {@code parking_sessions.status}). */
public enum SessionStatus {
    /** Xe đang trong bãi. */
    PARKED("Đang gửi"),
    /** Xe đã ra, đã chốt phí. */
    COMPLETED("Đã ra");

    private final String label;

    /** @param label tên hiển thị tiếng Việt */
    SessionStatus(String label) {
        this.label = label;
    }

    /** @return tên trạng thái hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }
}
