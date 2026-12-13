package com.smartparking.controller;

import com.smartparking.exception.UnauthorizedException;
import com.smartparking.exception.ValidationException;
import com.smartparking.iot.SensorGatewaySimulator;
import com.smartparking.model.Permission;
import com.smartparking.service.AlertService;
import com.smartparking.service.SensorService;
import com.smartparking.web.Request;
import com.smartparking.web.Router;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * API cảm biến và cảnh báo:
 * <ul>
 *   <li>POST /api/iot/sensors/{code} - <b>API thiết bị</b>: cảm biến / gateway gửi giá trị đo (occupied=1|0).
 *       Xác thực bằng header {@code X-Device-Key} (khóa thiết bị), không dùng phiên đăng nhập.</li>
 *   <li>GET  /api/sensors - danh sách cảm biến, tình trạng kết nối - quyền MONITOR_SENSORS</li>
 *   <li>POST /api/sensors/{code}/simulate - giả lập xe đỗ vào / rời chỗ (occupied) - quyền MONITOR_SENSORS</li>
 *   <li>POST /api/sensors/{code}/signal - giả lập ngắt / khôi phục tín hiệu (online) - quyền MONITOR_SENSORS</li>
 *   <li>GET  /api/alerts - cảnh báo chờ xử lý và đã xử lý - quyền MONITOR_SENSORS</li>
 *   <li>GET  /api/alerts/count - số cảnh báo chờ xử lý (hiện trên menu) - quyền MONITOR_SENSORS</li>
 *   <li>POST /api/alerts/{id}/resolve - đánh dấu đã xử lý - quyền MONITOR_SENSORS</li>
 * </ul>
 */
public class SensorController extends BaseController {
    /** Tên header chứa khóa thiết bị. */
    public static final String DEVICE_KEY_HEADER = "X-Device-Key";

    private final SensorService sensorService;
    private final AlertService alertService;
    private final SensorGatewaySimulator simulator;
    private final byte[] deviceKey;

    /**
     * @param sensorService nhận dữ liệu cảm biến
     * @param alertService  cảnh báo bất thường
     * @param simulator     bộ giả lập gateway, hoặc {@code null} nếu đã tắt (dùng thiết bị thật)
     * @param deviceKey     khóa bí mật thiết bị phải gửi kèm (đọc từ biến môi trường SENSOR_KEY)
     */
    public SensorController(SensorService sensorService, AlertService alertService,
                            SensorGatewaySimulator simulator, String deviceKey) {
        this.sensorService = sensorService;
        this.alertService = alertService;
        this.simulator = simulator;
        this.deviceKey = deviceKey.getBytes(StandardCharsets.UTF_8);
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        // Thiết bị IoT (cảm biến / gateway)
        router.post("/api/iot/sensors/{code}", req -> {
                    requireDevice(req);
                    return sensorService.report(req.param("code"), parseBoolean(req.param("occupied"), "occupied"));
                })
                // Nhân viên: theo dõi và giả lập cảm biến
                .get("/api/sensors", req -> {
                    requirePermission(req, Permission.MONITOR_SENSORS);
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("simulator", simulator != null);
                    data.put("offlineTimeoutMinutes", AlertService.OFFLINE_TIMEOUT.toMinutes());
                    data.put("sensors", sensorService.sensors(simulator == null ? Set.of() : simulator.signalCutCodes()));
                    return data;
                })
                .post("/api/sensors/{code}/simulate", req -> {
                    requirePermission(req, Permission.MONITOR_SENSORS);
                    return requireSimulator().simulateReading(req.param("code"), parseBoolean(req.param("occupied"), "occupied"));
                })
                .post("/api/sensors/{code}/signal", req -> {
                    requirePermission(req, Permission.MONITOR_SENSORS);
                    return requireSimulator().setSignal(req.param("code"), parseBoolean(req.param("online"), "online"));
                })
                // Nhân viên: cảnh báo
                .get("/api/alerts", req -> {
                    requirePermission(req, Permission.MONITOR_SENSORS);
                    return alertService.list();
                })
                .get("/api/alerts/count", req -> {
                    requirePermission(req, Permission.MONITOR_SENSORS);
                    return Map.of("open", alertService.openCount());
                })
                .post("/api/alerts/{id}/resolve", req -> alertService.resolve(
                        requirePermission(req, Permission.MONITOR_SENSORS), req.longParam("id")));
    }

    /**
     * Xác thực thiết bị bằng khóa trong header. So sánh thời gian hằng ({@link MessageDigest#isEqual})
     * để không lộ khóa qua thời gian phản hồi (timing attack).
     *
     * @param req request hiện tại
     * @throws UnauthorizedException nếu thiếu hoặc sai khóa (HTTP 401)
     */
    private void requireDevice(Request req) {
        String key = req.header(DEVICE_KEY_HEADER);
        if (key == null || !MessageDigest.isEqual(deviceKey, key.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("Thiết bị không hợp lệ: thiếu hoặc sai " + DEVICE_KEY_HEADER);
        }
    }

    /**
     * @return bộ giả lập gateway
     * @throws ValidationException nếu bộ giả lập đã tắt (hệ thống đang dùng cảm biến thật)
     */
    private SensorGatewaySimulator requireSimulator() {
        if (simulator == null) throw new ValidationException("Bộ giả lập cảm biến đã tắt (SENSOR_SIMULATOR=false)");
        return simulator;
    }
}
