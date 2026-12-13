package com.smartparking.config;

import com.smartparking.model.*;
import com.smartparking.repository.*;
import com.smartparking.service.UserService;
import com.smartparking.service.UserService.NewUser;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Nạp dữ liệu mẫu khi CSDL còn trống, phục vụ demo và kiểm thử. Biển số, tên người đều là dữ liệu giả.
 * Thời gian xe vào được tính lùi từ thời điểm nạp, nên muốn số liệu khớp kịch bản demo
 * (vd ô tô 51G12345 gửi 5 giờ 10 phút) thì nạp lại ngay trước buổi trình bày.
 *
 * <p><b>Tối ưu:</b> toàn bộ việc nạp chạy trong MỘT transaction (khoảng 150 câu INSERT dùng chung một kết nối),
 * nhanh hơn nhiều so với mở kết nối cho từng câu và không để lại dữ liệu dở dang nếu lỗi giữa chừng.</p>
 */
public class DataSeeder {
    private final Database db;
    private final UserService userService;
    private final UserRepository userRepository;
    private final SlotRepository slotRepository;
    private final VehicleRepository vehicleRepository;
    private final PassRepository passRepository;
    private final SessionRepository sessionRepository;
    private final Clock clock;

    /** Chỗ đỗ đã tạo, tra theo mã (A-01...). */
    private final Map<String, ParkingSlot> slots = new HashMap<>();
    /** Bộ đếm mã vé cho dữ liệu mẫu (tiền tố "S" để không trùng mã vé thật "T..."). */
    private int ticketSeq = 1;
    /** Thời điểm nạp dữ liệu (cảm biến mẫu coi như vừa gửi tín hiệu lúc này). */
    private LocalDateTime seedTime;

    /**
     * @param db                đối tượng CSDL (để mở transaction)
     * @param userService       tạo tài khoản (dùng lại logic băm mật khẩu)
     * @param userRepository    kiểm tra CSDL đã có dữ liệu chưa
     * @param slotRepository    tạo chỗ đỗ
     * @param vehicleRepository tạo xe của khách
     * @param passRepository    tạo vé tháng
     * @param sessionRepository tạo lượt gửi xe
     * @param clock             đồng hồ
     */
    public DataSeeder(Database db, UserService userService, UserRepository userRepository, SlotRepository slotRepository,
                      VehicleRepository vehicleRepository, PassRepository passRepository,
                      SessionRepository sessionRepository, Clock clock) {
        this.db = db;
        this.userService = userService;
        this.userRepository = userRepository;
        this.slotRepository = slotRepository;
        this.vehicleRepository = vehicleRepository;
        this.passRepository = passRepository;
        this.sessionRepository = sessionRepository;
        this.clock = clock;
    }

    /** Nạp dữ liệu mẫu nếu bảng users còn trống (lần chạy đầu tiên hoặc sau khi xóa file CSDL). */
    public void seedIfEmpty() {
        if (userRepository.count() > 0) return;
        System.out.println("CSDL trống => nạp dữ liệu mẫu...");
        db.inTransaction(() -> {
            seed();
            return null;
        });
        System.out.println("Đã nạp dữ liệu mẫu: 4 tài khoản, 38 chỗ đỗ, 3 xe khách hàng, 3 vé tháng, 6 xe đang gửi.");
    }

    /** Tạo toàn bộ dữ liệu mẫu (chạy bên trong transaction của {@link #seedIfEmpty()}). */
    private void seed() {
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        LocalDate today = now.toLocalDate();
        seedTime = now;

        // ---- Tài khoản ----
        userService.create(new NewUser(Role.ADMIN, "admin", "admin123", "Trần Quản Lý", "admin@smartparking.local", "0902000001"));
        User staff = userService.create(new NewUser(Role.ATTENDANT, "nhanvien", "nhanvien123", "Lê Văn Bảo", "baove@smartparking.local", "0902000002"));
        User kh1 = userService.create(new NewUser(Role.CUSTOMER, "khachhang", "khachhang123", "Nguyễn Văn Khách", "khach1@mail.local", "0902000003"));
        User kh2 = userService.create(new NewUser(Role.CUSTOMER, "khachhang2", "khachhang2", "Phạm Thị Gửi", "khach2@mail.local", "0902000004"));

        // ---- Chỗ đỗ: khu A xe máy, khu B ô tô, khu C xe đạp ----
        createSlots("A", VehicleType.MOTORBIKE, 20);
        createSlots("B", VehicleType.CAR, 10);
        createSlots("C", VehicleType.BICYCLE, 8);
        maintenance("A-20");
        maintenance("B-10");

        // ---- Xe và vé tháng của khách hàng ----
        Vehicle bike1 = vehicle(kh1, VehicleType.MOTORBIKE, "59X123456", "Honda Vision", "Đen");
        Vehicle car1 = vehicle(kh1, VehicleType.CAR, "51F67890", "Toyota Vios", "Trắng");
        Vehicle bike2 = vehicle(kh2, VehicleType.MOTORBIKE, "29B155555", "Yamaha Sirius", "Xanh");

        paidPass(kh1, bike1, today.minusDays(10), staff, now.minusDays(10));             // còn hiệu lực khoảng 20 ngày
        passRepository.save(MonthlyPass.request(kh1.getId(), car1, today, now.minusHours(1))); // chờ thanh toán
        paidPass(kh2, bike2, today.minusMonths(1).plusDays(3), staff, now.minusDays(27)); // sắp hết hạn (còn 3 ngày)

        // ---- Xe đang trong bãi (mỗi xe đỗ đúng chỗ gợi ý => cảm biến chỗ đó báo có xe) ----
        Long pass1 = passRepository.findValidPass("59X123456", today).map(MonthlyPass::getId).orElse(null);
        parked("59X123456", VehicleType.MOTORBIKE, "A-01", pass1, now.minusHours(2), staff);
        parked("43C12345", VehicleType.MOTORBIKE, "A-02", null, now.minusMinutes(65), staff);
        parked("60B112233", VehicleType.MOTORBIKE, "A-03", null, now.minusHours(3), staff);
        parked("51G12345", VehicleType.CAR, "B-01", null, now.minusMinutes(310), staff);   // 5 giờ 10 phút => 70.000đ
        parked("30A99887", VehicleType.CAR, "B-02", null, now.minusHours(26), staff);      // quá 24 giờ => có mức trần
        parked(null, VehicleType.BICYCLE, "C-01", null, now.minusHours(4), staff);

        // ---- Lịch sử 7 ngày để có số liệu thống kê ----
        int[] bikesPerDay = {12, 9, 15, 11, 14, 18, 6};
        int[] carsPerDay = {3, 2, 4, 3, 5, 6, 2};
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            int idx = 6 - i;
            for (int j = 0; j < bikesPerDay[idx]; j++) {
                LocalDateTime in = i == 0 ? now.minusHours(7).plusMinutes(j * 10L) : day.atTime(7, 0).plusMinutes(j * 40L);
                completed(String.format("%02dK%05d", 50 + j % 9, 10_000 + idx * 100 + j), VehicleType.MOTORBIKE, "A-1" + (j % 9),
                        in, in.plusHours(3), staff);
            }
            for (int j = 0; j < carsPerDay[idx]; j++) {
                LocalDateTime in = i == 0 ? now.minusHours(8).plusMinutes(j * 15L) : day.atTime(8, 0).plusMinutes(j * 70L);
                completed(String.format("51H%05d", 20_000 + idx * 100 + j), VehicleType.CAR, "B-0" + (3 + j % 6),
                        in, in.plusMinutes(150 + j * 45L), staff);
            }
        }
    }

    /**
     * @param zone  khu
     * @param type  loại xe của khu
     * @param count số chỗ (mã A-01 .. A-nn), mỗi chỗ có cảm biến đang báo trống
     */
    private void createSlots(String zone, VehicleType type, int count) {
        for (int i = 1; i <= count; i++) {
            String code = String.format("%s-%02d", zone, i);
            ParkingSlot slot = new ParkingSlot(code, zone, type);
            slot.applySensorReading(false, seedTime);
            slots.put(code, slotRepository.save(slot));
        }
    }

    /** @param code mã chỗ cần chuyển sang bảo trì */
    private void maintenance(String code) {
        ParkingSlot s = slots.get(code);
        s.toggleMaintenance();
        slotRepository.save(s);
    }

    /**
     * @param owner khách hàng
     * @param type  loại xe
     * @param plate biển số đã chuẩn hóa
     * @param brand hãng
     * @param color màu
     * @return xe đã lưu
     */
    private Vehicle vehicle(User owner, VehicleType type, String plate, String brand, String color) {
        Vehicle v = VehicleFactory.create(type);
        v.setOwnerId(owner.getId());
        v.setPlate(plate);
        v.setBrand(brand);
        v.setColor(color);
        return vehicleRepository.save(v);
    }

    /**
     * Tạo vé tháng đã thanh toán.
     *
     * @param owner  khách hàng
     * @param v      xe
     * @param start  ngày bắt đầu
     * @param staff  nhân viên xác nhận
     * @param paidAt thời điểm thu tiền
     */
    private void paidPass(User owner, Vehicle v, LocalDate start, User staff, LocalDateTime paidAt) {
        MonthlyPass p = MonthlyPass.request(owner.getId(), v, start, paidAt.minusHours(2));
        p.confirmPayment(staff.getId(), paidAt);
        passRepository.save(p);
    }

    /**
     * Tạo xe đang trong bãi: lượt gửi với chỗ gợi ý, xe đỗ vào đúng chỗ đó nên cảm biến báo có xe.
     *
     * @param plate    biển số ({@code null} = xe đạp vãng lai, dùng mã vé)
     * @param type     loại xe
     * @param slotCode mã chỗ
     * @param passId   id vé tháng hoặc {@code null}
     * @param in       thời điểm vào
     * @param staff    nhân viên ghi nhận
     */
    private void parked(String plate, VehicleType type, String slotCode, Long passId, LocalDateTime in, User staff) {
        ParkingSlot slot = slots.get(slotCode);
        String ticket = nextTicket();
        sessionRepository.save(ParkingSession.checkIn(ticket, plate == null ? ticket : plate, type, slot, passId, staff.getId(), in));
        slot.applySensorReading(true, seedTime);
        slotRepository.save(slot);
    }

    /**
     * Tạo lượt gửi đã hoàn tất (phí tính bằng chính chính sách giá của loại xe).
     *
     * @param plate    biển số
     * @param type     loại xe
     * @param slotCode mã chỗ
     * @param in       thời điểm vào
     * @param out      thời điểm ra
     * @param staff    nhân viên
     */
    private void completed(String plate, VehicleType type, String slotCode, LocalDateTime in, LocalDateTime out, User staff) {
        ParkingSlot slot = slots.get(slotCode);
        ParkingSession s = ParkingSession.checkIn(nextTicket(), plate, type, slot, null, staff.getId(), in);
        s.checkOut(staff.getId(), out, VehicleFactory.create(type).calculateFee(in, out));
        sessionRepository.save(s);
    }

    /** @return mã vé mẫu kế tiếp, dạng "S000001" */
    private String nextTicket() {
        return String.format("S%06d", ticketSeq++);
    }
}
