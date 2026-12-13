package com.smartparking.model;

/**
 * Factory Pattern: tạo đúng lớp con {@link Vehicle} theo loại xe.
 * Đây là nơi DUY NHẤT có {@code switch} theo loại xe; thêm loại xe mới (vd xe điện)
 * chỉ cần thêm 1 lớp con và 1 dòng ở đây, không sửa tầng Service (nguyên tắc Open/Closed).
 */
public final class VehicleFactory {

    /** Lớp tiện ích, không cho tạo đối tượng. */
    private VehicleFactory() {
    }

    /**
     * @param type loại xe
     * @return đối tượng {@link Motorbike}, {@link Car} hoặc {@link Bicycle} mới
     */
    public static Vehicle create(VehicleType type) {
        return switch (type) {
            case BICYCLE -> new Bicycle();
            case MOTORBIKE -> new Motorbike();
            case CAR -> new Car();
        };
    }
}
