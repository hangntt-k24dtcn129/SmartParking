package com.smartparking.model;

import com.smartparking.pricing.PricingPolicy;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Lớp TRỪU TƯỢNG phương tiện - trung tâm của tính ĐA HÌNH trong đề tài.
 *
 * <pre>
 *              Vehicle (abstract)
 *              /              \
 *        Bicycle         MotorVehicle (abstract: có biển số)
 *                          /        \
 *                    Motorbike      Car
 * </pre>
 *
 * Mỗi lớp con tự quyết định: cách tính phí gửi xe, giá vé tháng, cách kiểm tra biển số.
 * Lớp gọi chỉ viết {@code vehicle.calculateFee(in, out)} mà không cần if/else theo loại xe.
 * Lưu trong bảng {@code vehicles} (Single Table Inheritance theo cột {@code vehicle_type}).
 */
public abstract class Vehicle extends BaseEntity {
    private Long ownerId;
    private String plate;
    private String brand;
    private String color;
    private LocalDateTime createdAt;

    /** @return loại xe tương ứng với lớp con */
    public abstract VehicleType getType();

    /**
     * Chính sách tính phí gửi theo lượt / theo giờ (Strategy Pattern).
     *
     * @return đối tượng tính phí dùng chung cho loại xe này
     */
    public abstract PricingPolicy getPricingPolicy();

    /** @return giá vé tháng của loại xe này (VNĐ) */
    public abstract long getMonthlyPassPrice();

    /**
     * Chuẩn hóa và kiểm tra mã nhận dạng xe (biển số hoặc mã tem).
     *
     * @param raw chuỗi người dùng nhập (có thể có dấu chấm, gạch, khoảng trắng)
     * @return mã đã chuẩn hóa (vd "51F12345"), hoặc {@code null} nếu loại xe cho phép để trống
     * @throws com.smartparking.exception.ValidationException nếu sai định dạng
     */
    public abstract String normalizePlate(String raw);

    /**
     * Tính phí gửi xe từ lúc vào đến lúc ra. Ủy quyền cho {@link PricingPolicy}
     * (đa hình 2 tầng: loại xe => chính sách giá).
     *
     * @param checkIn  thời điểm vào
     * @param checkOut thời điểm ra
     * @return số tiền phải thu (VNĐ)
     */
    public long calculateFee(LocalDateTime checkIn, LocalDateTime checkOut) {
        return getPricingPolicy().calculate(checkIn, checkOut);
    }

    /**
     * @return Map thông tin xe kèm loại xe và giá vé tháng (lấy theo lớp con)
     */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("ownerId", ownerId);
        map.put("plate", plate);
        map.put("vehicleType", getType());
        map.put("vehicleTypeLabel", getType().getLabel());
        map.put("brand", brand);
        map.put("color", color);
        map.put("monthlyPassPrice", getMonthlyPassPrice());
        return map;
    }

    /** @return id khách hàng sở hữu xe */
    public Long getOwnerId() { return ownerId; }
    /** @param ownerId id khách hàng sở hữu xe */
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    /** @return biển số / mã tem đã chuẩn hóa */
    public String getPlate() { return plate; }
    /** @param plate biển số / mã tem đã chuẩn hóa */
    public void setPlate(String plate) { this.plate = plate; }

    /** @return hãng xe (có thể {@code null}) */
    public String getBrand() { return brand; }
    /** @param brand hãng xe */
    public void setBrand(String brand) { this.brand = brand; }

    /** @return màu xe (có thể {@code null}) */
    public String getColor() { return color; }
    /** @param color màu xe */
    public void setColor(String color) { this.color = color; }

    /** @return thời điểm đăng ký xe */
    public LocalDateTime getCreatedAt() { return createdAt; }
    /** @param createdAt thời điểm đăng ký xe */
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
