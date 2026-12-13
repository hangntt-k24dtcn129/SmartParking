package com.smartparking.iot;

import com.smartparking.exception.ValidationException;
import com.smartparking.model.ParkingSlot;
import com.smartparking.service.AlertService;
import com.smartparking.service.SensorService;

import java.time.Duration;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bộ giả lập gateway cảm biến, dùng khi demo trên máy không có thiết bị thật.
 *
 * <p>Ngoài thực tế, mỗi chỗ đỗ có một cảm biến (siêu âm / từ trường); một gateway gom tín hiệu của
 * nhiều cảm biến rồi gọi API thiết bị {@code POST /api/iot/sensors/{code}} của hệ thống.
 * Lớp này đóng vai gateway đó:</p>
 * <ul>
 *   <li>Định kỳ gửi tín hiệu "còn sống" cho mọi cảm biến (giữ nguyên giá trị đo) và quét cảnh báo.</li>
 *   <li>Cho nhân viên bấm trên màn hình "Cảm biến" để mô phỏng xe đỗ vào / rời chỗ.</li>
 *   <li>Cho ngắt tín hiệu một cảm biến để mô phỏng cảm biến hỏng => sau {@link AlertService#OFFLINE_TIMEOUT} sinh cảnh báo.</li>
 * </ul>
 * Khi lắp thiết bị thật, tắt bộ giả lập bằng biến môi trường {@code SENSOR_SIMULATOR=false}.
 */
public class SensorGatewaySimulator {
    private static final Logger LOG = Logger.getLogger(SensorGatewaySimulator.class.getName());

    private final SensorService sensorService;
    private final AlertService alertService;
    /** Mã các cảm biến đang bị ngắt tín hiệu (an toàn khi nhiều luồng cùng đọc / ghi). */
    private final Set<String> signalCut = ConcurrentHashMap.newKeySet();
    private ScheduledExecutorService scheduler;

    /**
     * @param sensorService nhận dữ liệu cảm biến
     * @param alertService  quét bất thường định kỳ
     */
    public SensorGatewaySimulator(SensorService sensorService, AlertService alertService) {
        this.sensorService = sensorService;
        this.alertService = alertService;
    }

    /**
     * Bắt đầu gửi heartbeat định kỳ trên một luồng nền (daemon, tự dừng khi ứng dụng tắt).
     * Lần đầu chạy ngay khi khởi động để cảm biến của CSDL cũ không bị coi là mất tín hiệu.
     *
     * @param interval chu kỳ gửi tín hiệu
     */
    public void start(Duration interval) {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sensor-gateway-simulator");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(this::tick, 0, interval.toSeconds(), TimeUnit.SECONDS);
    }

    /** Một chu kỳ: gửi heartbeat cho các cảm biến còn tín hiệu rồi quét cảnh báo. Lỗi chỉ ghi log để luồng nền không chết. */
    void tick() {
        try {
            sensorService.heartbeatAll(Set.copyOf(signalCut));
            alertService.scan();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Gateway giả lập gửi tín hiệu lỗi", e);
        }
    }

    /**
     * Mô phỏng cảm biến báo xe đỗ vào / rời một chỗ.
     *
     * @param slotCode mã chỗ đỗ
     * @param occupied {@code true} = có xe
     * @return chỗ đỗ sau khi cập nhật
     * @throws ValidationException nếu cảm biến đang bị ngắt tín hiệu (không thể gửi dữ liệu)
     */
    public ParkingSlot simulateReading(String slotCode, boolean occupied) {
        String code = sensorService.find(slotCode).getCode();
        if (signalCut.contains(code)) {
            throw new ValidationException("Cảm biến " + code + " đang bị ngắt tín hiệu, hãy khôi phục tín hiệu trước");
        }
        return sensorService.report(code, occupied);
    }

    /**
     * Ngắt hoặc khôi phục tín hiệu của một cảm biến. Khôi phục thì gửi ngay một lần đo để cập nhật trạng thái kết nối.
     *
     * @param slotCode mã chỗ đỗ
     * @param online   {@code true} = khôi phục, {@code false} = ngắt
     * @return chỗ đỗ hiện tại
     */
    public ParkingSlot setSignal(String slotCode, boolean online) {
        ParkingSlot slot = sensorService.find(slotCode);
        if (online) {
            signalCut.remove(slot.getCode());
            return sensorService.report(slot.getCode(), slot.isSensorOccupied());
        }
        signalCut.add(slot.getCode());
        return slot;
    }

    /** @return bản sao danh sách mã cảm biến đang bị ngắt tín hiệu (sắp xếp) */
    public Set<String> signalCutCodes() {
        return new TreeSet<>(signalCut);
    }
}
