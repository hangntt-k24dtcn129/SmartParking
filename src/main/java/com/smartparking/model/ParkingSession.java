package com.smartparking.model;

import com.smartparking.exception.ValidationException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Một lượt gửi xe, tương ứng một vé xe (bảng {@code parking_sessions}).
 * Vòng đời: {@code PARKED --checkOut--> COMPLETED}.
 * Xe có vé tháng hợp lệ thì {@code passId != null} và phí bằng 0.
 *
 * <p>{@code slotId} là <b>chỗ gợi ý</b> in trên vé (một chỗ cảm biến đang báo trống, đúng khu của loại xe).
 * Khách được đỗ vào chỗ trống bất kỳ trong khu; chỗ thực tế có xe do cảm biến ghi nhận ở {@link ParkingSlot},
 * nên lượt gửi không "chiếm" hay "giải phóng" chỗ đỗ.</p>
 */
public class ParkingSession extends BaseEntity {
    private String ticketCode;
    private String plate;
    private VehicleType vehicleType;
    private long slotId;
    private Long passId;
    private LocalDateTime checkInTime;
    private LocalDateTime checkOutTime;
    private long fee;
    private SessionStatus status;
    private Long checkInBy;
    private Long checkOutBy;

    // ----- lấy kèm khi JOIN (phục vụ hiển thị) -----
    private String slotCode;
    private String zone;
    private String checkInByName;
    private String checkOutByName;

    // ----- tính theo thời điểm hiện tại (xe còn trong bãi), không lưu CSDL -----
    private long currentFee;
    private long durationMinutes;

    /**
     * Phương thức khởi tạo tĩnh: tạo lượt gửi khi xe vào bãi.
     *
     * @param ticketCode mã vé in cho khách
     * @param plate      biển số đã chuẩn hóa (xe đạp vãng lai dùng mã vé)
     * @param type       loại xe
     * @param suggested  chỗ gợi ý in trên vé
     * @param passId     id vé tháng hợp lệ, hoặc {@code null}
     * @param staffId    id nhân viên ghi nhận
     * @param now        thời điểm vào
     * @return lượt gửi ở trạng thái {@link SessionStatus#PARKED}
     */
    public static ParkingSession checkIn(String ticketCode, String plate, VehicleType type, ParkingSlot suggested,
                                         Long passId, long staffId, LocalDateTime now) {
        ParkingSession s = new ParkingSession();
        s.ticketCode = ticketCode;
        s.plate = plate;
        s.vehicleType = type;
        s.slotId = suggested.getId();
        s.slotCode = suggested.getCode();
        s.zone = suggested.getZone();
        s.passId = passId;
        s.checkInTime = now;
        s.status = SessionStatus.PARKED;
        s.checkInBy = staffId;
        return s;
    }

    /**
     * Ghi nhận xe ra bãi và chốt phí.
     *
     * @param staffId id nhân viên ghi nhận
     * @param now     thời điểm ra
     * @param fee     phí đã tính
     * @throws ValidationException nếu lượt đã được xử lý ra trước đó, hoặc giờ ra trước giờ vào
     */
    public void checkOut(long staffId, LocalDateTime now, long fee) {
        if (status != SessionStatus.PARKED) {
            throw new ValidationException("Vé " + ticketCode + " đã được xử lý ra bãi trước đó");
        }
        if (now.isBefore(checkInTime)) {
            throw new ValidationException("Thời gian ra không được trước thời gian vào");
        }
        this.status = SessionStatus.COMPLETED;
        this.checkOutTime = now;
        this.checkOutBy = staffId;
        this.fee = fee;
    }

    /** @return {@code true} nếu lượt gửi dùng vé tháng (miễn phí) */
    public boolean hasMonthlyPass() {
        return passId != null;
    }

    /**
     * Tính phí tạm thời nếu xe ra ngay bây giờ. Dùng đối tượng {@link Vehicle} tương ứng
     * với loại xe để tính (đa hình), không có if/else theo loại xe.
     *
     * @param now thời điểm giả định xe ra
     * @return phí phải thu (0 nếu có vé tháng)
     */
    public long previewFee(LocalDateTime now) {
        if (hasMonthlyPass()) return 0;
        return VehicleFactory.create(vehicleType).calculateFee(checkInTime, now);
    }

    /**
     * Tính thời gian gửi và phí hiện tại để hiển thị. Service gọi trước khi trả về giao diện.
     *
     * @param now thời điểm hiện tại
     */
    public void evaluate(LocalDateTime now) {
        LocalDateTime end = checkOutTime != null ? checkOutTime : now;
        durationMinutes = Math.max(0, Duration.between(checkInTime, end).toMinutes());
        currentFee = status == SessionStatus.PARKED ? previewFee(now) : fee;
    }

    /** @return Map thông tin lượt gửi kèm thời gian gửi và phí hiện tại */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("ticketCode", ticketCode);
        map.put("plate", plate);
        map.put("vehicleType", vehicleType);
        map.put("vehicleTypeLabel", vehicleType.getLabel());
        map.put("slotId", slotId);
        map.put("slotCode", slotCode);
        map.put("zone", zone);
        map.put("monthlyPass", hasMonthlyPass());
        map.put("checkInTime", checkInTime);
        map.put("checkOutTime", checkOutTime);
        map.put("fee", fee);
        map.put("currentFee", currentFee);
        map.put("durationMinutes", durationMinutes);
        map.put("status", status);
        map.put("statusLabel", status.getLabel());
        map.put("checkInByName", checkInByName);
        map.put("checkOutByName", checkOutByName);
        return map;
    }

    // ----- getter / setter (setter dùng cho Repository khi nạp dữ liệu từ CSDL) -----

    /** @return mã vé */
    public String getTicketCode() { return ticketCode; }
    /** @param ticketCode mã vé */
    public void setTicketCode(String ticketCode) { this.ticketCode = ticketCode; }

    /** @return biển số */
    public String getPlate() { return plate; }
    /** @param plate biển số */
    public void setPlate(String plate) { this.plate = plate; }

    /** @return loại xe */
    public VehicleType getVehicleType() { return vehicleType; }
    /** @param vehicleType loại xe */
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }

    /** @return id chỗ gợi ý */
    public long getSlotId() { return slotId; }
    /** @param slotId id chỗ gợi ý */
    public void setSlotId(long slotId) { this.slotId = slotId; }

    /** @return id vé tháng hoặc {@code null} */
    public Long getPassId() { return passId; }
    /** @param passId id vé tháng hoặc {@code null} */
    public void setPassId(Long passId) { this.passId = passId; }

    /** @return thời điểm vào */
    public LocalDateTime getCheckInTime() { return checkInTime; }
    /** @param checkInTime thời điểm vào */
    public void setCheckInTime(LocalDateTime checkInTime) { this.checkInTime = checkInTime; }

    /** @return thời điểm ra, {@code null} nếu còn trong bãi */
    public LocalDateTime getCheckOutTime() { return checkOutTime; }
    /** @param checkOutTime thời điểm ra */
    public void setCheckOutTime(LocalDateTime checkOutTime) { this.checkOutTime = checkOutTime; }

    /** @return phí đã thu */
    public long getFee() { return fee; }
    /** @param fee phí đã thu */
    public void setFee(long fee) { this.fee = fee; }

    /** @return trạng thái lượt gửi */
    public SessionStatus getStatus() { return status; }
    /** @param status trạng thái đọc từ CSDL */
    public void setStatus(SessionStatus status) { this.status = status; }

    /** @return id nhân viên ghi nhận vào */
    public Long getCheckInBy() { return checkInBy; }
    /** @param checkInBy id nhân viên ghi nhận vào */
    public void setCheckInBy(Long checkInBy) { this.checkInBy = checkInBy; }

    /** @return id nhân viên ghi nhận ra */
    public Long getCheckOutBy() { return checkOutBy; }
    /** @param checkOutBy id nhân viên ghi nhận ra */
    public void setCheckOutBy(Long checkOutBy) { this.checkOutBy = checkOutBy; }

    /** @return mã chỗ gợi ý (JOIN parking_slots) */
    public String getSlotCode() { return slotCode; }
    /** @param slotCode mã chỗ gợi ý */
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }

    /** @param zone khu (JOIN parking_slots) */
    public void setZone(String zone) { this.zone = zone; }
    /** @param checkInByName họ tên nhân viên ghi nhận vào (JOIN users) */
    public void setCheckInByName(String checkInByName) { this.checkInByName = checkInByName; }
    /** @param checkOutByName họ tên nhân viên ghi nhận ra (JOIN users) */
    public void setCheckOutByName(String checkOutByName) { this.checkOutByName = checkOutByName; }
}
