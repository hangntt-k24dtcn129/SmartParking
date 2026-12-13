package com.smartparking.model;

/** Trạng thái chỗ đỗ (cột {@code parking_slots.status}); Trống / Đang có xe do cảm biến quyết định. */
public enum SlotStatus {
    /** Cảm biến báo trống, xe có thể đỗ vào. */
    AVAILABLE("Trống"),
    /** Cảm biến báo đang có xe. */
    OCCUPIED("Đang có xe"),
    /** Quản lý tạm khóa chỗ, không gợi ý cho xe vào. */
    MAINTENANCE("Bảo trì");

    private final String label;

    /** @param label tên hiển thị tiếng Việt */
    SlotStatus(String label) {
        this.label = label;
    }

    /** @return tên trạng thái hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }
}
