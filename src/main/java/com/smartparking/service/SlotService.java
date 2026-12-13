package com.smartparking.service;

import com.smartparking.exception.NotFoundException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.*;
import com.smartparking.repository.AlertRepository;
import com.smartparking.repository.SlotRepository;
import com.smartparking.util.Validator;

import java.util.*;

/** Sơ đồ chỗ đỗ, tình trạng chỗ trống, bảng giá (G01-G03) và quản lý chỗ đỗ (M02). */
public class SlotService {
    private final SlotRepository slotRepository;
    private final AlertRepository alertRepository;

    /**
     * @param slotRepository  truy cập bảng parking_slots
     * @param alertRepository xóa lịch sử cảnh báo khi xóa chỗ đỗ
     */
    public SlotService(SlotRepository slotRepository, AlertRepository alertRepository) {
        this.slotRepository = slotRepository;
        this.alertRepository = alertRepository;
    }

    /**
     * Tình trạng bãi xe theo dữ liệu cảm biến: danh sách chỗ và bảng tổng hợp theo loại xe. Công khai cho cả khách vãng lai.
     * Tối ưu: duyệt danh sách chỗ MỘT lần và đếm vào mảng theo loại xe (thay vì lọc lại 3 lần cho mỗi loại).
     *
     * @return Map gồm "summary" (theo loại xe: total, available, occupied, maintenance) và "slots" (từng chỗ)
     */
    public Map<String, Object> overview() {
        List<ParkingSlot> slots = slotRepository.findAll();
        Map<VehicleType, long[]> counts = new EnumMap<>(VehicleType.class); // [tổng, trống, có xe]
        for (VehicleType type : VehicleType.values()) counts.put(type, new long[3]);
        for (ParkingSlot s : slots) {
            long[] c = counts.get(s.getVehicleType());
            c[0]++;
            if (s.getStatus() == SlotStatus.AVAILABLE) c[1]++;
            else if (s.getStatus() == SlotStatus.OCCUPIED) c[2]++;
        }
        List<Map<String, Object>> summary = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            long[] c = counts.get(type);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("vehicleType", type);
            row.put("label", type.getLabel());
            row.put("total", c[0]);
            row.put("available", c[1]);
            row.put("occupied", c[2]);
            row.put("maintenance", c[0] - c[1] - c[2]);
            summary.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("slots", slots);
        return result;
    }

    /**
     * Bảng giá lấy trực tiếp từ các lớp xe (đa hình) => sửa giá trong lớp xe là bảng giá tự cập nhật.
     *
     * @return mỗi loại xe một dòng: tên, mô tả giá lượt/giờ, giá vé tháng
     */
    public List<Map<String, Object>> pricing() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            Vehicle v = VehicleFactory.create(type);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("vehicleType", type);
            row.put("label", type.getLabel());
            row.put("pricing", v.getPricingPolicy().describe());
            row.put("monthlyPassPrice", v.getMonthlyPassPrice());
            rows.add(row);
        }
        return rows;
    }

    /**
     * Thêm chỗ đỗ mới.
     *
     * @param zone khu (tối đa 20 ký tự)
     * @param code mã chỗ (tối đa 20 ký tự, không trùng)
     * @param type loại xe được đỗ
     * @return chỗ đỗ đã lưu (trạng thái Trống)
     * @throws ValidationException nếu thiếu dữ liệu hoặc trùng mã
     */
    public ParkingSlot create(String zone, String code, VehicleType type) {
        String z = Validator.maxLength(Validator.required(zone, "Khu"), 20, "Khu").toUpperCase();
        String c = Validator.maxLength(Validator.required(code, "Mã chỗ"), 20, "Mã chỗ").toUpperCase();
        if (type == null) throw new ValidationException("Vui lòng chọn loại xe");
        if (slotRepository.findByCode(c).isPresent()) throw new ValidationException("Mã chỗ " + c + " đã tồn tại");
        return slotRepository.save(new ParkingSlot(c, z, type));
    }

    /**
     * Bật / tắt bảo trì một chỗ (quy tắc kiểm tra nằm trong {@link ParkingSlot#toggleMaintenance()}).
     *
     * @param id id chỗ đỗ
     * @return chỗ đỗ sau khi đổi trạng thái
     */
    public ParkingSlot toggleMaintenance(long id) {
        ParkingSlot slot = get(id);
        slot.toggleMaintenance();
        return slotRepository.save(slot);
    }

    /**
     * Xóa chỗ đỗ (quy tắc BR11).
     *
     * @param id id chỗ đỗ
     * @throws ValidationException nếu cảm biến báo đang có xe hoặc chỗ đã có lịch sử gửi xe
     */
    public void delete(long id) {
        ParkingSlot slot = get(id);
        if (slot.isSensorOccupied()) throw new ValidationException("Cảm biến báo chỗ " + slot.getCode() + " đang có xe");
        if (slotRepository.hasSessions(id)) {
            throw new ValidationException("Chỗ " + slot.getCode() + " đã có lịch sử gửi xe, hãy chuyển sang Bảo trì thay vì xóa");
        }
        alertRepository.deleteBySlot(id);
        slotRepository.deleteById(id);
    }

    /**
     * @param id id chỗ đỗ
     * @return chỗ đỗ
     * @throws NotFoundException nếu không tồn tại
     */
    private ParkingSlot get(long id) {
        return slotRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy chỗ đỗ #" + id));
    }
}
