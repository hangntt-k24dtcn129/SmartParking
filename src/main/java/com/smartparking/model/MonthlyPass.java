package com.smartparking.model;

import com.smartparking.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * Vé tháng (bảng {@code monthly_passes}). Vòng đời được ĐÓNG GÓI trong lớp này:
 *
 * <pre>
 *   PENDING --confirmPayment--> ACTIVE  (hiệu lực từ startDate đến endDate, quá endDate thì "Hết hạn")
 *      |---reject--> REJECTED
 *      |---cancel--> CANCELLED
 * </pre>
 * Gọi sai thứ tự (vd xác nhận một vé đã hủy) sẽ ném {@link ValidationException}.
 */
public class MonthlyPass extends BaseEntity {
    private long customerId;
    private long vehicleId;
    private String plate;
    private VehicleType vehicleType;
    private LocalDate startDate;
    private LocalDate endDate;
    private long price;
    private PassStatus status;
    private LocalDateTime requestedAt;
    private Long confirmedBy;
    private LocalDateTime paidAt;
    private String note;

    // ----- lấy kèm khi JOIN bảng users (phục vụ hiển thị) -----
    private String customerName;
    private String customerPhone;
    private String confirmedByName;

    // ----- tính theo ngày hiện tại, không lưu CSDL -----
    private String displayStatus;
    private long daysLeft;

    /**
     * Phương thức khởi tạo tĩnh (static factory): tạo yêu cầu vé tháng 1 tháng.
     * Giá lấy theo loại xe qua {@link Vehicle#getMonthlyPassPrice()} (đa hình).
     *
     * @param customerId id khách hàng
     * @param vehicle    xe áp dụng vé
     * @param startDate  ngày bắt đầu hiệu lực
     * @param now        thời điểm đăng ký
     * @return vé ở trạng thái {@link PassStatus#PENDING}, endDate = startDate + 1 tháng - 1 ngày
     */
    public static MonthlyPass request(long customerId, Vehicle vehicle, LocalDate startDate, LocalDateTime now) {
        MonthlyPass p = new MonthlyPass();
        p.customerId = customerId;
        p.vehicleId = vehicle.getId();
        p.plate = vehicle.getPlate();
        p.vehicleType = vehicle.getType();
        p.startDate = startDate;
        p.endDate = startDate.plusMonths(1).minusDays(1);
        p.price = vehicle.getMonthlyPassPrice();
        p.status = PassStatus.PENDING;
        p.requestedAt = now;
        return p;
    }

    /**
     * Nhân viên xác nhận đã thu tiền => vé có hiệu lực.
     *
     * @param staffId id nhân viên xác nhận
     * @param now     thời điểm thu tiền (dùng để tính doanh thu)
     * @throws ValidationException nếu vé không ở trạng thái chờ thanh toán
     */
    public void confirmPayment(long staffId, LocalDateTime now) {
        requireStatus(PassStatus.PENDING, "xác nhận thanh toán");
        status = PassStatus.ACTIVE;
        confirmedBy = staffId;
        paidAt = now;
    }

    /**
     * Nhân viên từ chối vé.
     *
     * @param staffId id nhân viên
     * @param reason  lý do (hiển thị cho khách)
     * @throws ValidationException nếu vé không ở trạng thái chờ thanh toán
     */
    public void reject(long staffId, String reason) {
        requireStatus(PassStatus.PENDING, "từ chối");
        status = PassStatus.REJECTED;
        confirmedBy = staffId;
        note = reason;
    }

    /**
     * Khách tự hủy vé đang chờ thanh toán.
     *
     * @throws ValidationException nếu vé không ở trạng thái chờ thanh toán
     */
    public void cancel() {
        requireStatus(PassStatus.PENDING, "hủy");
        status = PassStatus.CANCELLED;
    }

    /**
     * Vé có cho xe vào miễn phí trong ngày này không.
     *
     * @param date ngày cần kiểm tra
     * @return {@code true} nếu vé đã thanh toán và ngày nằm trong khoảng hiệu lực
     */
    public boolean isValidOn(LocalDate date) {
        return status == PassStatus.ACTIVE && !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    /**
     * @param today ngày hiện tại
     * @return {@code true} nếu vé đã thanh toán nhưng đã quá ngày kết thúc
     */
    public boolean isExpired(LocalDate today) {
        return status == PassStatus.ACTIVE && today.isAfter(endDate);
    }

    /**
     * Tính trạng thái hiển thị ("Đang hiệu lực", "Hết hạn", "Chờ đến ngày hiệu lực"...) và số ngày còn lại
     * theo ngày hiện tại. Service gọi trước khi trả về giao diện.
     *
     * @param today ngày hiện tại
     */
    public void evaluate(LocalDate today) {
        if (isExpired(today)) {
            displayStatus = "Hết hạn";
        } else if (status == PassStatus.ACTIVE && today.isBefore(startDate)) {
            displayStatus = "Chờ đến ngày hiệu lực";
        } else if (status == PassStatus.ACTIVE) {
            displayStatus = "Đang hiệu lực";
        } else {
            displayStatus = status.getLabel();
        }
        daysLeft = status == PassStatus.ACTIVE && !isExpired(today)
                ? ChronoUnit.DAYS.between(today.isBefore(startDate) ? startDate : today, endDate) + 1 : 0;
    }

    /**
     * Kiểm tra điều kiện chuyển trạng thái.
     *
     * @param expected trạng thái bắt buộc
     * @param action   tên thao tác (để ghép thông báo lỗi)
     */
    private void requireStatus(PassStatus expected, String action) {
        if (status != expected) {
            throw new ValidationException("Không thể " + action + " vé tháng đang ở trạng thái \"" + status.getLabel() + "\"");
        }
    }

    /** @return Map thông tin vé kèm trạng thái hiển thị và số ngày còn lại */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("customerId", customerId);
        map.put("customerName", customerName);
        map.put("customerPhone", customerPhone);
        map.put("vehicleId", vehicleId);
        map.put("plate", plate);
        map.put("vehicleType", vehicleType);
        map.put("vehicleTypeLabel", vehicleType.getLabel());
        map.put("startDate", startDate);
        map.put("endDate", endDate);
        map.put("price", price);
        map.put("status", status);
        map.put("displayStatus", displayStatus == null ? status.getLabel() : displayStatus);
        map.put("daysLeft", daysLeft);
        map.put("requestedAt", requestedAt);
        map.put("paidAt", paidAt);
        map.put("confirmedByName", confirmedByName);
        map.put("note", note);
        return map;
    }

    // ----- getter / setter (setter dùng cho Repository khi nạp dữ liệu từ CSDL) -----

    /** @return id khách hàng */
    public long getCustomerId() { return customerId; }
    /** @param customerId id khách hàng */
    public void setCustomerId(long customerId) { this.customerId = customerId; }

    /** @return id xe */
    public long getVehicleId() { return vehicleId; }
    /** @param vehicleId id xe */
    public void setVehicleId(long vehicleId) { this.vehicleId = vehicleId; }

    /** @return biển số tại thời điểm mua vé */
    public String getPlate() { return plate; }
    /** @param plate biển số */
    public void setPlate(String plate) { this.plate = plate; }

    /** @return loại xe */
    public VehicleType getVehicleType() { return vehicleType; }
    /** @param vehicleType loại xe */
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }

    /** @return ngày bắt đầu hiệu lực */
    public LocalDate getStartDate() { return startDate; }
    /** @param startDate ngày bắt đầu hiệu lực */
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    /** @return ngày kết thúc hiệu lực */
    public LocalDate getEndDate() { return endDate; }
    /** @param endDate ngày kết thúc hiệu lực */
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    /** @return giá vé tại thời điểm mua (VNĐ) */
    public long getPrice() { return price; }
    /** @param price giá vé */
    public void setPrice(long price) { this.price = price; }

    /** @return trạng thái lưu trong CSDL */
    public PassStatus getStatus() { return status; }
    /** @param status trạng thái đọc từ CSDL */
    public void setStatus(PassStatus status) { this.status = status; }

    /** @return thời điểm khách đăng ký */
    public LocalDateTime getRequestedAt() { return requestedAt; }
    /** @param requestedAt thời điểm khách đăng ký */
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }

    /** @return id nhân viên xác nhận / từ chối */
    public Long getConfirmedBy() { return confirmedBy; }
    /** @param confirmedBy id nhân viên xác nhận / từ chối */
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }

    /** @return thời điểm thu tiền, {@code null} nếu chưa thanh toán */
    public LocalDateTime getPaidAt() { return paidAt; }
    /** @param paidAt thời điểm thu tiền */
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }

    /** @return ghi chú (lý do từ chối) */
    public String getNote() { return note; }
    /** @param note ghi chú */
    public void setNote(String note) { this.note = note; }

    /** @param customerName họ tên khách (JOIN users) */
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    /** @param customerPhone điện thoại khách (JOIN users) */
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }
    /** @param confirmedByName họ tên nhân viên xác nhận (JOIN users) */
    public void setConfirmedByName(String confirmedByName) { this.confirmedByName = confirmedByName; }
}
