package com.smartparking.service;

import com.smartparking.exception.NotFoundException;
import com.smartparking.model.*;
import com.smartparking.repository.AlertRepository;
import com.smartparking.repository.SessionRepository;
import com.smartparking.repository.SlotRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Phát hiện và quản lý cảnh báo bất thường từ cảm biến (chức năng S03). Ba loại bất thường:
 * <ol>
 *   <li>Xe đỗ vào chỗ đang bảo trì ({@link AlertType#MAINTENANCE_OCCUPIED}).</li>
 *   <li>Cảm biến mất tín hiệu quá {@link #OFFLINE_TIMEOUT} ({@link AlertType#SENSOR_OFFLINE}).</li>
 *   <li>Số chỗ cảm biến báo có xe nhiều hơn số vé đang gửi của cùng loại xe ({@link AlertType#UNTICKETED_VEHICLE})
 *       => có xe vào không lấy vé, đỗ sai khu hoặc cảm biến báo sai.</li>
 * </ol>
 * Mỗi bất thường chỉ tạo một cảnh báo mở; nhân viên xử lý xong thì đánh dấu đã xử lý.
 */
public class AlertService {
    /** Thời gian tối đa không nhận được tín hiệu trước khi coi cảm biến là mất kết nối. */
    public static final Duration OFFLINE_TIMEOUT = Duration.ofMinutes(3);

    private final AlertRepository alertRepository;
    private final SlotRepository slotRepository;
    private final SessionRepository sessionRepository;
    private final Clock clock;

    /**
     * @param alertRepository   truy cập bảng sensor_alerts
     * @param slotRepository    đọc trạng thái chỗ đỗ / cảm biến
     * @param sessionRepository đếm số vé đang gửi
     * @param clock             đồng hồ
     */
    public AlertService(AlertRepository alertRepository, SlotRepository slotRepository,
                        SessionRepository sessionRepository, Clock clock) {
        this.alertRepository = alertRepository;
        this.slotRepository = slotRepository;
        this.sessionRepository = sessionRepository;
        this.clock = clock;
    }

    /** @return thời điểm hiện tại (bỏ phần nano giây) */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /**
     * Kiểm tra ngay sau khi nhận một lần đo của cảm biến (gọi từ {@link SensorService}).
     *
     * @param slot chỗ đỗ vừa nhận tín hiệu
     */
    public void onReading(ParkingSlot slot) {
        checkMaintenance(slot);
        if (slot.isSensorOccupied()) checkUnticketed(slot.getVehicleType());
    }

    /**
     * Quét toàn bộ bãi tìm bất thường (gọi định kỳ và mỗi lần mở màn hình Cảnh báo).
     *
     * @return số cảnh báo đang chờ xử lý sau khi quét
     */
    public long scan() {
        LocalDateTime now = now();
        for (ParkingSlot slot : slotRepository.findAll()) {
            if (slot.isSensorOffline(now, OFFLINE_TIMEOUT)) {
                raise(AlertType.SENSOR_OFFLINE, slot, slot.getVehicleType(), "Cảm biến chỗ " + slot.getCode()
                        + " không gửi tín hiệu từ " + (slot.getSensorSeenAt() == null ? "khi lắp đặt" : slot.getSensorSeenAt().toLocalTime())
                        + " => kiểm tra nguồn / kết nối, tạm theo dõi chỗ này bằng mắt");
            }
            checkMaintenance(slot);
        }
        for (VehicleType type : VehicleType.values()) checkUnticketed(type);
        return alertRepository.countOpen();
    }

    /**
     * @return Map gồm "open" (cảnh báo chờ xử lý, đã quét mới nhất) và "resolved" (20 cảnh báo đã xử lý gần nhất)
     */
    public Map<String, Object> list() {
        scan();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("open", alertRepository.findOpen());
        result.put("resolved", alertRepository.findRecentResolved(20));
        return result;
    }

    /**
     * Nhân viên đánh dấu đã xử lý một cảnh báo.
     *
     * @param staff   nhân viên xử lý
     * @param alertId id cảnh báo
     * @return cảnh báo sau khi cập nhật
     * @throws NotFoundException nếu không có cảnh báo
     */
    public SensorAlert resolve(User staff, long alertId) {
        SensorAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cảnh báo #" + alertId));
        alert.resolve(staff.getId(), now());
        return alertRepository.save(alert);
    }

    /** @return số cảnh báo đang chờ xử lý (hiển thị trên menu) */
    public long openCount() {
        return alertRepository.countOpen();
    }

    /** @param slot chỗ đỗ cần kiểm tra có xe đỗ vào khi đang bảo trì không */
    private void checkMaintenance(ParkingSlot slot) {
        if (slot.isOccupiedInMaintenance()) {
            raise(AlertType.MAINTENANCE_OCCUPIED, slot, slot.getVehicleType(),
                    "Cảm biến báo có xe ở chỗ " + slot.getCode() + " đang bảo trì => yêu cầu khách chuyển xe sang chỗ khác");
        }
    }

    /**
     * So sánh số chỗ có xe theo cảm biến với số vé đang gửi của một loại xe.
     * Ít hơn là bình thường (xe vừa qua cổng, đang tìm chỗ); nhiều hơn là bất thường.
     *
     * @param type loại xe
     */
    private void checkUnticketed(VehicleType type) {
        long occupied = slotRepository.countSensorOccupied(type);
        long tickets = sessionRepository.countParked(type);
        if (occupied > tickets) {
            raise(AlertType.UNTICKETED_VEHICLE, null, type, "Khu " + type.getLabel().toLowerCase() + ": cảm biến báo "
                    + occupied + " chỗ có xe nhưng chỉ có " + tickets + " vé đang gửi => kiểm tra xe không lấy vé, "
                    + "xe đỗ sai khu hoặc cảm biến báo sai");
        }
    }

    /**
     * Tạo cảnh báo nếu chưa có cảnh báo mở cùng loại, cùng đối tượng.
     *
     * @param type        loại cảnh báo
     * @param slot        chỗ đỗ liên quan (có thể {@code null} với cảnh báo theo khu)
     * @param vehicleType loại xe liên quan
     * @param message     nội dung
     */
    private void raise(AlertType type, ParkingSlot slot, VehicleType vehicleType, String message) {
        Long slotId = slot == null ? null : slot.getId();
        if (alertRepository.existsOpen(type, slotId, vehicleType)) return;
        alertRepository.save(SensorAlert.raise(type, slot, vehicleType, message, now()));
    }
}
