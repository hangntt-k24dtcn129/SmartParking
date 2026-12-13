package com.smartparking.model;

import com.smartparking.exception.ValidationException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Chỗ đỗ xe (bảng {@code parking_slots}). Mỗi chỗ thuộc một khu, chỉ nhận một loại xe
 * và gắn một cảm biến phát hiện xe.
 *
 * <p><b>Trạng thái do cảm biến quyết định:</b> hệ thống không giả định xe đỗ đúng chỗ in trên vé.
 * Xe đỗ vào chỗ nào thì cảm biến ở chỗ đó báo "có xe" qua {@link #applySensorReading(boolean, LocalDateTime)},
 * trạng thái chuyển sang {@link SlotStatus#OCCUPIED}; xe rời đi thì cảm biến báo "trống".</p>
 *
 * <p><b>Đóng gói:</b> không có setter cho trạng thái; trạng thái chỉ đổi qua các phương thức nghiệp vụ
 * {@link #applySensorReading(boolean, LocalDateTime)} và {@link #toggleMaintenance()}, các phương thức này tự kiểm tra hợp lệ.</p>
 */
public class ParkingSlot extends BaseEntity {
    private String code;
    private String zone;
    private VehicleType vehicleType;
    private SlotStatus status = SlotStatus.AVAILABLE;
    /** Giá trị đo gần nhất của cảm biến: {@code true} = có xe. */
    private boolean sensorOccupied;
    /** Lần cuối nhận tín hiệu từ cảm biến; {@code null} = chưa từng nhận. */
    private LocalDateTime sensorSeenAt;

    /** Constructor rỗng (dùng khi cần tạo rồi gán dần thuộc tính). */
    public ParkingSlot() {
    }

    /**
     * Tạo chỗ đỗ mới ở trạng thái Trống.
     *
     * @param code        mã chỗ, vd "A-01" (cũng là mã cảm biến gắn ở chỗ đó)
     * @param zone        khu, vd "A"
     * @param vehicleType loại xe được đỗ
     */
    public ParkingSlot(String code, String zone, VehicleType vehicleType) {
        this.code = code;
        this.zone = zone;
        this.vehicleType = vehicleType;
    }

    /**
     * @param type loại xe cần đỗ
     * @return {@code true} nếu chỗ này dành cho loại xe đó
     */
    public boolean accepts(VehicleType type) {
        return vehicleType == type;
    }

    /** @return {@code true} nếu chỗ đang trống theo cảm biến và không bảo trì */
    public boolean isAvailable() {
        return status == SlotStatus.AVAILABLE;
    }

    /**
     * Nhận một lần đo từ cảm biến của chỗ này. Lần đo nào cũng cập nhật thời điểm nhận tín hiệu
     * (dùng làm heartbeat); trạng thái chỉ đổi khi giá trị đo thay đổi.
     * Chỗ đang bảo trì vẫn ghi nhận giá trị đo nhưng giữ trạng thái Bảo trì, để phát hiện xe đỗ trái phép
     * ({@link #isOccupiedInMaintenance()}).
     *
     * @param occupied {@code true} nếu cảm biến phát hiện có xe
     * @param at       thời điểm nhận tín hiệu
     * @return {@code true} nếu giá trị đo khác lần trước (có xe vào hoặc rời chỗ)
     */
    public boolean applySensorReading(boolean occupied, LocalDateTime at) {
        boolean changed = occupied != sensorOccupied;
        sensorOccupied = occupied;
        sensorSeenAt = at;
        if (status != SlotStatus.MAINTENANCE) {
            status = occupied ? SlotStatus.OCCUPIED : SlotStatus.AVAILABLE;
        }
        return changed;
    }

    /** @return {@code true} nếu cảm biến báo có xe trong khi chỗ đang bảo trì (bất thường) */
    public boolean isOccupiedInMaintenance() {
        return status == SlotStatus.MAINTENANCE && sensorOccupied;
    }

    /**
     * @param now     thời điểm hiện tại
     * @param timeout thời gian tối đa cho phép không nhận được tín hiệu
     * @return {@code true} nếu cảm biến mất tín hiệu (chưa từng gửi, hoặc lần gửi cuối đã quá {@code timeout})
     */
    public boolean isSensorOffline(LocalDateTime now, Duration timeout) {
        return sensorSeenAt == null || sensorSeenAt.plus(timeout).isBefore(now);
    }

    /**
     * Bật / tắt bảo trì: Trống => Bảo trì; Bảo trì => trạng thái theo cảm biến (Trống hoặc Đang có xe).
     *
     * @throws ValidationException nếu chỗ đang có xe
     */
    public void toggleMaintenance() {
        switch (status) {
            case AVAILABLE -> status = SlotStatus.MAINTENANCE;
            case MAINTENANCE -> status = sensorOccupied ? SlotStatus.OCCUPIED : SlotStatus.AVAILABLE;
            case OCCUPIED -> throw new ValidationException("Chỗ " + code + " đang có xe, không thể chuyển sang bảo trì");
        }
    }

    /** @return Map thông tin chỗ đỗ kèm nhãn tiếng Việt và dữ liệu cảm biến */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("code", code);
        map.put("zone", zone);
        map.put("vehicleType", vehicleType);
        map.put("vehicleTypeLabel", vehicleType.getLabel());
        map.put("status", status);
        map.put("statusLabel", status.getLabel());
        map.put("sensorOccupied", sensorOccupied);
        map.put("sensorSeenAt", sensorSeenAt);
        return map;
    }

    /** @return mã chỗ */
    public String getCode() { return code; }
    /** @param code mã chỗ */
    public void setCode(String code) { this.code = code; }

    /** @return khu */
    public String getZone() { return zone; }
    /** @param zone khu */
    public void setZone(String zone) { this.zone = zone; }

    /** @return loại xe được đỗ */
    public VehicleType getVehicleType() { return vehicleType; }
    /** @param vehicleType loại xe được đỗ */
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }

    /** @return trạng thái hiện tại */
    public SlotStatus getStatus() { return status; }

    /** @return giá trị đo gần nhất của cảm biến ({@code true} = có xe) */
    public boolean isSensorOccupied() { return sensorOccupied; }

    /** @return lần cuối nhận tín hiệu cảm biến, {@code null} nếu chưa từng nhận */
    public LocalDateTime getSensorSeenAt() { return sensorSeenAt; }

    /**
     * Nạp trạng thái và dữ liệu cảm biến từ CSDL. Chỉ tầng Repository dùng; nghiệp vụ phải đổi trạng thái qua
     * {@link #applySensorReading(boolean, LocalDateTime)} và {@link #toggleMaintenance()}.
     *
     * @param status         trạng thái đọc từ CSDL
     * @param sensorOccupied giá trị đo gần nhất
     * @param sensorSeenAt   lần cuối nhận tín hiệu (có thể {@code null})
     */
    public void loadState(SlotStatus status, boolean sensorOccupied, LocalDateTime sensorSeenAt) {
        this.status = status;
        this.sensorOccupied = sensorOccupied;
        this.sensorSeenAt = sensorSeenAt;
    }
}
