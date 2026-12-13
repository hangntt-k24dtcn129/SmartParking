package com.smartparking.service;

import com.smartparking.exception.ForbiddenException;
import com.smartparking.exception.NotFoundException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.Customer;
import com.smartparking.model.User;
import com.smartparking.model.Vehicle;
import com.smartparking.model.VehicleFactory;
import com.smartparking.model.VehicleType;
import com.smartparking.repository.PassRepository;
import com.smartparking.repository.SessionRepository;
import com.smartparking.repository.VehicleRepository;
import com.smartparking.util.Validator;

import java.util.List;

/** Khách hàng quản lý danh sách xe của mình (chức năng C02). */
public class VehicleService {
    private final VehicleRepository vehicleRepository;
    private final PassRepository passRepository;
    private final SessionRepository sessionRepository;

    /**
     * @param vehicleRepository truy cập bảng vehicles
     * @param passRepository    kiểm tra xe đã có vé tháng chưa
     * @param sessionRepository kiểm tra xe có đang trong bãi không
     */
    public VehicleService(VehicleRepository vehicleRepository, PassRepository passRepository,
                          SessionRepository sessionRepository) {
        this.vehicleRepository = vehicleRepository;
        this.passRepository = passRepository;
        this.sessionRepository = sessionRepository;
    }

    /**
     * @param user khách hàng đang đăng nhập
     * @return các xe của khách
     */
    public List<Vehicle> myVehicles(User user) {
        return vehicleRepository.findByOwner(asCustomer(user).getId());
    }

    /**
     * Đăng ký xe mới. Biển số được kiểm tra theo đúng loại xe (đa hình qua {@link Vehicle#normalizePlate}).
     *
     * @param user     khách hàng
     * @param type     loại xe
     * @param rawPlate biển số / mã tem người dùng nhập
     * @param brand    hãng xe (không bắt buộc)
     * @param color    màu xe (không bắt buộc)
     * @return xe đã lưu
     * @throws ValidationException nếu quá 5 xe, sai biển số, xe đạp thiếu mã tem hoặc biển số đã được đăng ký
     */
    public Vehicle add(User user, VehicleType type, String rawPlate, String brand, String color) {
        Customer customer = asCustomer(user);
        if (type == null) throw new ValidationException("Vui lòng chọn loại xe");
        if (!customer.canAddVehicle(vehicleRepository.countByOwner(customer.getId()))) {
            throw new ValidationException("Mỗi khách hàng đăng ký tối đa " + Customer.MAX_VEHICLES + " xe");
        }
        Vehicle vehicle = VehicleFactory.create(type);
        String plate = vehicle.normalizePlate(rawPlate); // đa hình: mỗi loại xe kiểm tra biển số theo cách riêng
        if (plate == null) {
            throw new ValidationException("Xe đạp cần nhập mã tem do bãi xe cấp để đăng ký vé tháng");
        }
        if (vehicleRepository.findByPlate(plate).isPresent()) {
            throw new ValidationException("Xe " + plate + " đã được đăng ký trong hệ thống");
        }
        vehicle.setOwnerId(customer.getId());
        vehicle.setPlate(plate);
        vehicle.setBrand(Validator.maxLength(Validator.optional(brand), 50, "Hãng xe"));
        vehicle.setColor(Validator.maxLength(Validator.optional(color), 30, "Màu xe"));
        return vehicleRepository.save(vehicle);
    }

    /**
     * Xóa xe khỏi tài khoản.
     *
     * @param user      khách hàng
     * @param vehicleId id xe
     * @throws ValidationException nếu xe đã có lịch sử vé tháng hoặc đang trong bãi
     */
    public void delete(User user, long vehicleId) {
        Vehicle vehicle = getOwned(user, vehicleId);
        if (passRepository.existsByVehicle(vehicleId)) {
            throw new ValidationException("Xe " + vehicle.getPlate() + " đã có lịch sử vé tháng nên không thể xóa");
        }
        if (sessionRepository.isParked(vehicle.getPlate())) {
            throw new ValidationException("Xe " + vehicle.getPlate() + " đang gửi trong bãi, không thể xóa");
        }
        vehicleRepository.deleteById(vehicleId);
    }

    /**
     * Lấy xe và kiểm tra quyền sở hữu (khách chỉ thao tác trên xe của mình).
     *
     * @param user      khách hàng
     * @param vehicleId id xe
     * @return xe thuộc khách
     * @throws NotFoundException  nếu xe không tồn tại
     * @throws ForbiddenException nếu xe của người khác
     */
    public Vehicle getOwned(User user, long vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy xe #" + vehicleId));
        if (!vehicle.getOwnerId().equals(asCustomer(user).getId())) {
            throw new ForbiddenException("Xe này không thuộc tài khoản của bạn");
        }
        return vehicle;
    }

    /**
     * Kiểm tra kiểu đối tượng: chỉ {@link Customer} mới dùng được các chức năng của khách hàng.
     * Dùng chung cho {@code PassService} và {@code ParkingService} (phạm vi package).
     *
     * @param user người dùng
     * @return chính người dùng đó dưới kiểu Customer
     * @throws ForbiddenException nếu không phải khách hàng
     */
    static Customer asCustomer(User user) {
        if (user instanceof Customer customer) return customer;
        throw new ForbiddenException("Chức năng này chỉ dành cho khách hàng");
    }
}
