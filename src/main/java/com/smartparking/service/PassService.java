package com.smartparking.service;

import com.smartparking.exception.ForbiddenException;
import com.smartparking.exception.NotFoundException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.MonthlyPass;
import com.smartparking.model.PassStatus;
import com.smartparking.model.User;
import com.smartparking.model.Vehicle;
import com.smartparking.repository.PassRepository;
import com.smartparking.util.Validator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Nghiệp vụ vé tháng (chức năng C03-C06 của khách hàng, A04 của nhân viên):
 * <ul>
 *   <li>Khách hàng đăng ký / gia hạn => vé "Chờ thanh toán".</li>
 *   <li>Khách thanh toán tại quầy => nhân viên xác nhận => vé có hiệu lực.</li>
 *   <li>Gia hạn: vé mới tự nối tiếp ngay sau ngày hết hạn của vé hiện tại (quy tắc BR08).</li>
 * </ul>
 */
public class PassService {
    private final PassRepository passRepository;
    private final VehicleService vehicleService;
    private final Clock clock;

    /**
     * @param passRepository truy cập bảng monthly_passes
     * @param vehicleService kiểm tra quyền sở hữu xe
     * @param clock          đồng hồ (tiêm vào để kiểm thử)
     */
    public PassService(PassRepository passRepository, VehicleService vehicleService, Clock clock) {
        this.passRepository = passRepository;
        this.vehicleService = vehicleService;
        this.clock = clock;
    }

    /** @return ngày hiện tại theo đồng hồ được tiêm */
    private LocalDate today() {
        return LocalDate.now(clock);
    }

    /** @return thời điểm hiện tại (bỏ phần nano giây) */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /**
     * @param user khách hàng
     * @return vé của khách kèm trạng thái hiển thị và số ngày còn lại
     */
    public List<MonthlyPass> myPasses(User user) {
        return passRepository.findByCustomer(VehicleService.asCustomer(user).getId()).stream().map(this::evaluate).toList();
    }

    /**
     * Đăng ký mới hoặc gia hạn vé tháng cho một xe.
     *
     * @param user      khách hàng
     * @param vehicleId id xe (phải thuộc khách)
     * @return vé mới ở trạng thái Chờ thanh toán
     * @throws ValidationException nếu xe đang có vé chờ thanh toán
     */
    public MonthlyPass request(User user, long vehicleId) {
        Vehicle vehicle = vehicleService.getOwned(user, vehicleId);
        if (passRepository.existsPending(vehicleId)) {
            throw new ValidationException("Xe " + vehicle.getPlate() + " đang có vé chờ thanh toán, vui lòng thanh toán hoặc hủy trước");
        }
        // Còn vé chưa hết hạn => bắt đầu ngay sau ngày hết hạn; không có hoặc đã hết hạn => bắt đầu từ hôm nay
        LocalDate start = passRepository.findLatestEndDate(vehicleId)
                .map(end -> end.isBefore(today()) ? today() : end.plusDays(1))
                .orElse(today());
        MonthlyPass pass = MonthlyPass.request(user.getId(), vehicle, start, now());
        return reload(passRepository.save(pass).getId());
    }

    /**
     * Khách hủy vé đang chờ thanh toán.
     *
     * @param user   khách hàng
     * @param passId id vé
     * @return vé sau khi hủy
     * @throws ForbiddenException nếu vé của người khác
     */
    public MonthlyPass cancel(User user, long passId) {
        MonthlyPass pass = load(passId);
        if (pass.getCustomerId() != VehicleService.asCustomer(user).getId()) {
            throw new ForbiddenException("Vé tháng này không thuộc tài khoản của bạn");
        }
        pass.cancel();
        passRepository.save(pass);
        return reload(passId);
    }

    /**
     * Danh sách vé cho nhân viên / quản lý.
     *
     * @param filter PENDING | ACTIVE | REJECTED | CANCELLED | ALL (để trống = ALL)
     * @return danh sách vé đã tính trạng thái hiển thị
     * @throws ValidationException nếu bộ lọc sai
     */
    public List<MonthlyPass> list(String filter) {
        String f = filter == null || filter.isBlank() ? "ALL" : filter.trim().toUpperCase();
        List<MonthlyPass> passes;
        if (f.equals("ALL")) {
            passes = passRepository.findAll();
        } else {
            try {
                passes = passRepository.findByStatus(PassStatus.valueOf(f));
            } catch (IllegalArgumentException e) {
                throw new ValidationException("Bộ lọc không hợp lệ: " + filter);
            }
        }
        return passes.stream().map(this::evaluate).toList();
    }

    /**
     * Nhân viên xác nhận đã thu tiền => vé có hiệu lực, ghi nhận doanh thu tại thời điểm này.
     *
     * @param staff  nhân viên
     * @param passId id vé
     * @return vé sau khi xác nhận
     */
    public MonthlyPass confirmPayment(User staff, long passId) {
        MonthlyPass pass = load(passId);
        pass.confirmPayment(staff.getId(), now());
        passRepository.save(pass);
        return reload(passId);
    }

    /**
     * Nhân viên từ chối vé (bắt buộc có lý do).
     *
     * @param staff  nhân viên
     * @param passId id vé
     * @param reason lý do (tối đa 300 ký tự)
     * @return vé sau khi từ chối
     */
    public MonthlyPass reject(User staff, long passId, String reason) {
        MonthlyPass pass = load(passId);
        pass.reject(staff.getId(), Validator.maxLength(Validator.required(reason, "Lý do từ chối"), 300, "Lý do"));
        passRepository.save(pass);
        return reload(passId);
    }

    /**
     * @param id id vé
     * @return vé
     * @throws NotFoundException nếu không tồn tại
     */
    private MonthlyPass load(long id) {
        return passRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy vé tháng #" + id));
    }

    /**
     * Đọc lại vé từ CSDL (để có đủ cột JOIN) rồi tính trạng thái hiển thị.
     *
     * @param id id vé
     * @return vé đầy đủ thông tin
     */
    private MonthlyPass reload(long id) {
        return evaluate(load(id));
    }

    /**
     * @param pass vé
     * @return chính vé đó sau khi tính trạng thái theo ngày hiện tại
     */
    private MonthlyPass evaluate(MonthlyPass pass) {
        pass.evaluate(today());
        return pass;
    }
}
