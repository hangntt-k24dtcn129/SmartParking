package com.smartparking.service;

import com.smartparking.config.Database;
import com.smartparking.exception.NotFoundException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.*;
import com.smartparking.repository.PassRepository;
import com.smartparking.repository.SessionRepository;
import com.smartparking.repository.SlotRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Nghiệp vụ cốt lõi tại cổng (chức năng A01-A03): xe vào - xe ra - tính phí, và lịch sử gửi xe của khách (C07).
 * Xe vào: kiểm tra còn chỗ (theo vé và theo cảm biến), in vé kèm chỗ gợi ý; trạng thái chỗ đỗ do cảm biến cập nhật.
 * Thao tác kiểm tra + ghi chạy trong transaction để hai xe vào cùng lúc không vượt sức chứa.
 * {@link Clock} được tiêm vào (Dependency Injection) để dễ kiểm thử với thời gian giả lập.
 */
public class ParkingService {
    private final Database db;
    private final SessionRepository sessionRepository;
    private final SlotRepository slotRepository;
    private final PassRepository passRepository;
    private final Clock clock;
    /** Khoảng thời gian coi xe vừa vào còn đang tìm chỗ: chỗ đã gợi ý cho xe đó tạm không gợi ý cho xe khác. */
    private static final Duration RESERVE_WINDOW = Duration.ofMinutes(15);
    /** Sinh mã vé ngẫu nhiên (khó đoán, không lộ số lượt xe trong ngày). */
    private final SecureRandom random = new SecureRandom();

    /**
     * @param db                đối tượng CSDL (để mở transaction)
     * @param sessionRepository truy cập lượt gửi
     * @param slotRepository    truy cập chỗ đỗ
     * @param passRepository    tra vé tháng khi xe vào
     * @param clock             đồng hồ
     */
    public ParkingService(Database db, SessionRepository sessionRepository, SlotRepository slotRepository,
                          PassRepository passRepository, Clock clock) {
        this.db = db;
        this.sessionRepository = sessionRepository;
        this.slotRepository = slotRepository;
        this.passRepository = passRepository;
        this.clock = clock;
    }

    /** @return thời điểm hiện tại (bỏ phần nano giây) */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /**
     * Ghi nhận xe vào bãi: chuẩn hóa biển số theo loại xe, chặn xe đang trong bãi, kiểm tra còn chỗ,
     * chọn chỗ gợi ý theo cảm biến, tự nhận diện vé tháng hợp lệ (miễn phí), sinh mã vé. Chạy trong một transaction.
     *
     * <p>Hệ thống <b>không bắt xe đỗ đúng chỗ</b>: vé chỉ in khu và một chỗ gợi ý đang trống.
     * Khách đỗ chỗ nào thì cảm biến ở chỗ đó cập nhật trạng thái ({@link SensorService}).</p>
     *
     * @param staff    nhân viên ghi nhận
     * @param type     loại xe
     * @param rawPlate biển số người dùng nhập (xe đạp được để trống)
     * @return lượt gửi vừa tạo (kèm mã vé, khu và chỗ gợi ý)
     * @throws ValidationException nếu sai biển số, xe đang trong bãi, hoặc khu của loại xe đã hết chỗ
     */
    public ParkingSession checkIn(User staff, VehicleType type, String rawPlate) {
        if (type == null) throw new ValidationException("Vui lòng chọn loại xe");
        Vehicle prototype = VehicleFactory.create(type);
        String normalized = prototype.normalizePlate(rawPlate); // đa hình: xe đạp được để trống

        return db.inTransaction(() -> {
            LocalDateTime now = now();
            if (normalized != null && sessionRepository.isParked(normalized)) {
                throw new ValidationException("Xe " + normalized + " đang ở trong bãi, chưa ghi nhận ra");
            }
            ParkingSlot suggested = suggestSlot(type, now);

            // Xe có vé tháng hợp lệ (đúng biển số, đúng loại xe) => miễn phí lượt này
            Optional<MonthlyPass> pass = normalized == null ? Optional.empty()
                    : passRepository.findValidPass(normalized, now.toLocalDate()).filter(p -> p.getVehicleType() == type);

            String ticket = newTicketCode();
            String plate = normalized != null ? normalized : ticket; // xe đạp vãng lai: dùng mã vé thay biển số
            ParkingSession session = ParkingSession.checkIn(ticket, plate, type, suggested,
                    pass.map(MonthlyPass::getId).orElse(null), staff.getId(), now);
            sessionRepository.save(session);
            return reload(session.getId());
        });
    }

    /**
     * Tìm xe đang trong bãi theo mã vé hoặc biển số (gõ có hay không có dấu chấm, gạch đều được),
     * kèm phí tạm tính nếu xe ra ngay.
     *
     * @param query mã vé hoặc biển số
     * @return lượt gửi đang PARKED
     * @throws NotFoundException nếu không có xe phù hợp trong bãi
     */
    public ParkingSession lookup(String query) {
        if (query == null || query.isBlank()) throw new ValidationException("Nhập mã vé hoặc biển số");
        String ticket = query.trim().toUpperCase(Locale.ROOT);
        String plate = ticket.replaceAll("[\\s.\\-]", "");
        ParkingSession s = sessionRepository.findParkedByTicketOrPlate(ticket, plate)
                .orElseThrow(() -> new NotFoundException("Không có xe nào trong bãi với mã vé / biển số \"" + query.trim() + "\""));
        return evaluate(s);
    }

    /**
     * Ghi nhận xe ra: tính phí theo loại xe (đa hình), chốt lượt gửi. Chỗ đỗ không cần "giải phóng" thủ công:
     * khi xe rời chỗ, cảm biến tự báo trống.
     *
     * @param staff     nhân viên ghi nhận
     * @param sessionId id lượt gửi
     * @return lượt gửi đã hoàn tất (kèm phí đã thu)
     * @throws ValidationException nếu lượt đã được xử lý ra trước đó
     */
    public ParkingSession checkOut(User staff, long sessionId) {
        return db.inTransaction(() -> {
            LocalDateTime now = now();
            ParkingSession session = load(sessionId);
            long fee = session.previewFee(now);
            session.checkOut(staff.getId(), now, fee);
            sessionRepository.save(session);
            return reload(sessionId);
        });
    }

    /** @return các xe đang trong bãi kèm thời gian gửi và phí tạm tính */
    public List<ParkingSession> parkedNow() {
        return sessionRepository.findParked().stream().map(this::evaluate).toList();
    }

    /** @return các xe đã ra trong ngày hôm nay */
    public List<ParkingSession> completedToday() {
        return sessionRepository.findCompletedOn(now().toLocalDate()).stream().map(this::evaluate).toList();
    }

    /**
     * @param user khách hàng
     * @return lịch sử gửi xe của các xe thuộc khách
     */
    public List<ParkingSession> myHistory(User user) {
        return sessionRepository.findByOwner(VehicleService.asCustomer(user).getId()).stream().map(this::evaluate).toList();
    }

    /**
     * Kiểm tra còn chỗ rồi chọn chỗ gợi ý. Hai lớp kiểm tra:
     * <ol>
     *   <li>Theo vé: số xe đang gửi phải nhỏ hơn số chỗ dùng được (tính cả xe đã qua cổng nhưng chưa vào chỗ).</li>
     *   <li>Theo cảm biến: phải còn ít nhất một chỗ cảm biến báo trống.</li>
     * </ol>
     *
     * @param type loại xe
     * @param now  thời điểm xe vào
     * @return chỗ gợi ý in trên vé
     * @throws ValidationException nếu khu của loại xe đã hết chỗ
     */
    private ParkingSlot suggestSlot(VehicleType type, LocalDateTime now) {
        long capacity = slotRepository.countUsable(type);
        long parked = sessionRepository.countParked(type);
        if (parked >= capacity) {
            throw new ValidationException("Bãi đã hết chỗ cho " + type.getLabel().toLowerCase()
                    + " (" + parked + "/" + capacity + " xe đang gửi)");
        }
        return slotRepository.findSuggestion(type, now.minus(RESERVE_WINDOW))
                .orElseThrow(() -> new ValidationException("Cảm biến báo khu " + type.getLabel().toLowerCase()
                        + " đã kín chỗ dù còn vé trống => kiểm tra màn hình Cảnh báo (xe không vé / cảm biến lỗi)"));
    }

    /** @return mã vé dạng "T" + 6 chữ số, chưa từng được dùng */
    private String newTicketCode() {
        String code;
        do {
            code = String.format("T%06d", random.nextInt(1_000_000));
        } while (sessionRepository.ticketExists(code));
        return code;
    }

    /**
     * @param id id lượt gửi
     * @return lượt gửi
     * @throws NotFoundException nếu không tồn tại
     */
    private ParkingSession load(long id) {
        return sessionRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy lượt gửi #" + id));
    }

    /**
     * @param id id lượt gửi
     * @return lượt gửi đọc lại từ CSDL (đủ cột JOIN) và đã tính phí hiện tại
     */
    private ParkingSession reload(long id) {
        return evaluate(load(id));
    }

    /**
     * @param s lượt gửi
     * @return chính lượt gửi đó sau khi tính thời gian gửi và phí theo thời điểm hiện tại
     */
    private ParkingSession evaluate(ParkingSession s) {
        s.evaluate(now());
        return s;
    }
}
