package com.smartparking.model;

import com.smartparking.exception.ValidationException;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Cảnh báo bất thường phát hiện từ cảm biến (bảng {@code sensor_alerts}).
 * Vòng đời: {@code Chưa xử lý --resolve--> Đã xử lý}. Cảnh báo theo chỗ đỗ có {@code slotId},
 * cảnh báo theo cả khu (xe không vé) có {@code vehicleType}.
 */
public class SensorAlert extends BaseEntity {
    private AlertType type;
    private Long slotId;
    private VehicleType vehicleType;
    private String message;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
    private Long resolvedBy;

    // ----- lấy kèm khi JOIN (phục vụ hiển thị) -----
    private String slotCode;
    private String resolvedByName;

    /**
     * Phương thức khởi tạo tĩnh: tạo cảnh báo mới ở trạng thái Chưa xử lý.
     *
     * @param type        loại cảnh báo
     * @param slot        chỗ đỗ liên quan, hoặc {@code null} nếu cảnh báo theo cả khu
     * @param vehicleType loại xe / khu liên quan
     * @param message     mô tả cho nhân viên
     * @param now         thời điểm phát hiện
     * @return cảnh báo chưa lưu
     */
    public static SensorAlert raise(AlertType type, ParkingSlot slot, VehicleType vehicleType, String message, LocalDateTime now) {
        SensorAlert a = new SensorAlert();
        a.type = type;
        a.slotId = slot == null ? null : slot.getId();
        a.slotCode = slot == null ? null : slot.getCode();
        a.vehicleType = vehicleType;
        a.message = message;
        a.createdAt = now;
        return a;
    }

    /**
     * Nhân viên đánh dấu đã xử lý.
     *
     * @param staffId id nhân viên
     * @param now     thời điểm xử lý
     * @throws ValidationException nếu cảnh báo đã được xử lý trước đó
     */
    public void resolve(long staffId, LocalDateTime now) {
        if (isResolved()) throw new ValidationException("Cảnh báo #" + id + " đã được xử lý trước đó");
        resolvedAt = now;
        resolvedBy = staffId;
    }

    /** @return {@code true} nếu đã xử lý */
    public boolean isResolved() {
        return resolvedAt != null;
    }

    /** @return Map thông tin cảnh báo kèm nhãn tiếng Việt */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("type", type);
        map.put("typeLabel", type.getLabel());
        map.put("slotId", slotId);
        map.put("slotCode", slotCode);
        map.put("vehicleType", vehicleType);
        map.put("vehicleTypeLabel", vehicleType == null ? null : vehicleType.getLabel());
        map.put("message", message);
        map.put("createdAt", createdAt);
        map.put("resolved", isResolved());
        map.put("resolvedAt", resolvedAt);
        map.put("resolvedByName", resolvedByName);
        return map;
    }

    // ----- getter / setter (setter dùng cho Repository khi nạp dữ liệu từ CSDL) -----

    /** @return loại cảnh báo */
    public AlertType getType() { return type; }
    /** @param type loại cảnh báo */
    public void setType(AlertType type) { this.type = type; }

    /** @return id chỗ đỗ liên quan hoặc {@code null} */
    public Long getSlotId() { return slotId; }
    /** @param slotId id chỗ đỗ liên quan */
    public void setSlotId(Long slotId) { this.slotId = slotId; }

    /** @return loại xe / khu liên quan hoặc {@code null} */
    public VehicleType getVehicleType() { return vehicleType; }
    /** @param vehicleType loại xe / khu liên quan */
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }

    /** @return nội dung cảnh báo */
    public String getMessage() { return message; }
    /** @param message nội dung cảnh báo */
    public void setMessage(String message) { this.message = message; }

    /** @return thời điểm phát hiện */
    public LocalDateTime getCreatedAt() { return createdAt; }
    /** @param createdAt thời điểm phát hiện */
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** @return thời điểm xử lý hoặc {@code null} */
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    /** @param resolvedAt thời điểm xử lý */
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    /** @return id nhân viên xử lý hoặc {@code null} */
    public Long getResolvedBy() { return resolvedBy; }
    /** @param resolvedBy id nhân viên xử lý */
    public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }

    /** @param slotCode mã chỗ đỗ (JOIN parking_slots) */
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
    /** @param resolvedByName họ tên nhân viên xử lý (JOIN users) */
    public void setResolvedByName(String resolvedByName) { this.resolvedByName = resolvedByName; }
}
