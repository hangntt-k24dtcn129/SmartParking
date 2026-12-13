package com.smartparking.model;

/**
 * Loại xe, dùng để lưu CSDL và phân loại chỗ đỗ.
 * Hành vi riêng của từng loại (tính phí, giá vé tháng, kiểm tra biển số) nằm ở các lớp con của {@link Vehicle},
 * không viết {@code switch} theo enum này trong nghiệp vụ.
 */
public enum VehicleType {
    /** Xe máy - tính phí theo lượt. */
    MOTORBIKE("Xe máy"),
    /** Ô tô - tính phí theo giờ, có mức trần. */
    CAR("Ô tô"),
    /** Xe đạp - tính phí theo lượt, không bắt buộc biển số. */
    BICYCLE("Xe đạp");

    private final String label;

    /** @param label tên hiển thị tiếng Việt */
    VehicleType(String label) {
        this.label = label;
    }

    /** @return tên loại xe hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }
}
