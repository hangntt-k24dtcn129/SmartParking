package com.smartparking.model;

/** Loại cảnh báo bất thường phát hiện từ cảm biến (cột {@code sensor_alerts.alert_type}). */
public enum AlertType {
    /** Cảm biến báo có xe ở chỗ đang bảo trì. */
    MAINTENANCE_OCCUPIED("Xe đỗ vào chỗ bảo trì"),
    /** Cảm biến không gửi tín hiệu quá thời gian cho phép (hỏng, hết pin, mất kết nối). */
    SENSOR_OFFLINE("Cảm biến mất tín hiệu"),
    /** Số chỗ có xe theo cảm biến nhiều hơn số vé đang gửi => có xe không lấy vé hoặc đỗ sai khu. */
    UNTICKETED_VEHICLE("Xe không có vé / đỗ sai khu");

    private final String label;

    /** @param label tên hiển thị tiếng Việt */
    AlertType(String label) {
        this.label = label;
    }

    /** @return tên loại cảnh báo hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }
}
