package com.smartparking;

import com.smartparking.config.DataSeeder;
import com.smartparking.config.Database;
import com.smartparking.controller.*;
import com.smartparking.iot.SensorGatewaySimulator;
import com.smartparking.repository.*;
import com.smartparking.security.PasswordHasher;
import com.smartparking.security.SessionManager;
import com.smartparking.service.*;
import com.smartparking.web.HttpApp;
import com.smartparking.web.Router;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

/**
 * Điểm khởi động của SmartParking. Lắp ráp các đối tượng theo kiến trúc phân lớp
 * (Composition Root - tự tiêm phụ thuộc qua constructor, không cần framework):
 *
 * <pre>
 *   Trình duyệt => HttpApp/Router => Controller => Service => Repository => Database (SQLite)
 * </pre>
 *
 * Cấu hình qua biến môi trường: {@code PORT} (mặc định 8080), {@code DB_PATH} (mặc định data/smartparking.db),
 * {@code SENSOR_KEY} (khóa thiết bị cho API cảm biến), {@code SENSOR_SIMULATOR} (mặc định true = bật bộ giả lập
 * gateway cảm biến); qua thuộc tính JVM: {@code -Dapp.home} (thư mục gốc chứa db/ và web/, mặc định thư mục hiện tại).
 */
public class App {
    /** Khóa thiết bị mặc định chỉ dùng khi demo; triển khai thật phải đặt biến môi trường SENSOR_KEY. */
    static final String DEMO_SENSOR_KEY = "demo-sensor-key";

    /**
     * Khởi động ứng dụng: tạo CSDL và bảng, nạp dữ liệu mẫu nếu trống, đăng ký API, mở máy chủ HTTP.
     *
     * @param args không dùng
     * @throws Exception nếu không mở được cổng hoặc file CSDL
     */
    public static void main(String[] args) throws Exception {
        Path home = Path.of(System.getProperty("app.home", ".")).toAbsolutePath().normalize();
        int port = Integer.parseInt(env("PORT", "8080"));
        String dbPath = env("DB_PATH", home.resolve("data").resolve("smartparking.db").toString());
        Clock clock = Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"));

        String sensorKey = env("SENSOR_KEY", DEMO_SENSOR_KEY);
        boolean simulatorOn = !"false".equalsIgnoreCase(env("SENSOR_SIMULATOR", "true"));

        // 1. Hạ tầng
        Database db = Database.init(dbPath);
        db.runScript(home.resolve("db").resolve("schema.sql"));
        upgradeOldDatabase(db);
        PasswordHasher hasher = new PasswordHasher();
        SessionManager sessions = new SessionManager();

        // 2. Repository (truy cập dữ liệu)
        UserRepository userRepo = new UserRepository(db);
        VehicleRepository vehicleRepo = new VehicleRepository(db);
        SlotRepository slotRepo = new SlotRepository(db);
        PassRepository passRepo = new PassRepository(db);
        SessionRepository sessionRepo = new SessionRepository(db);
        AlertRepository alertRepo = new AlertRepository(db);

        // 3. Service (nghiệp vụ)
        UserService userService = new UserService(userRepo, hasher, sessions);
        AuthService authService = new AuthService(userRepo, userService, hasher, sessions);
        VehicleService vehicleService = new VehicleService(vehicleRepo, passRepo, sessionRepo);
        PassService passService = new PassService(passRepo, vehicleService, clock);
        ParkingService parkingService = new ParkingService(db, sessionRepo, slotRepo, passRepo, clock);
        SlotService slotService = new SlotService(slotRepo, alertRepo);
        ReportService reportService = new ReportService(db, clock);
        AlertService alertService = new AlertService(alertRepo, slotRepo, sessionRepo, clock);
        SensorService sensorService = new SensorService(db, slotRepo, alertService, clock);

        new DataSeeder(db, userService, userRepo, slotRepo, vehicleRepo, passRepo, sessionRepo, clock).seedIfEmpty();

        // 4. Cảm biến: bộ giả lập gateway (demo) hoặc thiết bị thật gọi API /api/iot/sensors/{code}
        SensorGatewaySimulator simulator = null;
        if (simulatorOn) {
            simulator = new SensorGatewaySimulator(sensorService, alertService);
            simulator.start(Duration.ofSeconds(60));
        }

        // 5. Controller + Router (API)
        Router router = new Router();
        List<BaseController> controllers = List.of(
                new AuthController(authService, userService),
                new SlotController(slotService),
                new VehicleController(vehicleService),
                new PassController(passService),
                new ParkingController(parkingService),
                new UserController(userService),
                new ReportController(reportService),
                new SensorController(sensorService, alertService, simulator, sensorKey));
        controllers.forEach(c -> c.registerRoutes(router)); // đa hình: mỗi controller tự đăng ký route của mình

        // 6. Web server
        new HttpApp(router, authService, home.resolve("web")).start(port);
        System.out.println("==============================================");
        System.out.println(" SmartParking đang chạy tại http://localhost:" + port);
        System.out.println(" CSDL: " + Path.of(dbPath).toAbsolutePath());
        System.out.println(" Cảm biến: " + (simulatorOn ? "bộ giả lập gateway đang chạy" : "chờ thiết bị thật gọi /api/iot/sensors/{code}"));
        if (sensorKey.equals(DEMO_SENSOR_KEY)) {
            System.out.println(" Lưu ý: đang dùng khóa thiết bị demo, đặt biến môi trường SENSOR_KEY khi triển khai thật");
        }
        System.out.println(" Nhấn Ctrl + C để dừng");
        System.out.println("==============================================");
    }

    /**
     * Nâng cấp CSDL tạo từ phiên bản chưa có cảm biến: thêm 2 cột cảm biến vào {@code parking_slots}
     * và coi các chỗ đang "có xe" là cảm biến đang báo có xe, để dữ liệu cũ vẫn dùng được.
     *
     * @param db đối tượng CSDL
     */
    private static void upgradeOldDatabase(Database db) {
        boolean added = db.addColumnIfMissing("parking_slots", "sensor_occupied", "INTEGER NOT NULL DEFAULT 0");
        db.addColumnIfMissing("parking_slots", "sensor_seen_at", "TEXT");
        if (added) {
            db.update("UPDATE parking_slots SET sensor_occupied = 1 WHERE status = 'OCCUPIED'");
            System.out.println("Đã nâng cấp CSDL cũ: thêm dữ liệu cảm biến cho bảng parking_slots");
        }
    }

    /**
     * @param name         tên biến môi trường
     * @param defaultValue giá trị mặc định
     * @return giá trị biến môi trường, hoặc mặc định nếu không đặt / để trống
     */
    private static String env(String name, String defaultValue) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? defaultValue : v;
    }
}
