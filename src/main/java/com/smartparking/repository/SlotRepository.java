package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.ParkingSlot;
import com.smartparking.model.SlotStatus;
import com.smartparking.model.VehicleType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/** Truy cập bảng {@code parking_slots} - danh sách chỗ đỗ, trạng thái và dữ liệu cảm biến. */
public class SlotRepository extends AbstractRepository<ParkingSlot> {

    /** @param db đối tượng truy cập CSDL */
    public SlotRepository(Database db) {
        super(db);
    }

    /** @return "parking_slots" */
    @Override
    protected String tableName() {
        return "parking_slots";
    }

    /** @return sắp xếp theo khu rồi mã chỗ (để vẽ sơ đồ bãi) */
    @Override
    protected String defaultOrder() {
        return " ORDER BY t.zone, t.code";
    }

    /**
     * @param rs con trỏ kết quả
     * @return chỗ đỗ (trạng thái, cảm biến nạp qua {@link ParkingSlot#loadState})
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected ParkingSlot mapRow(ResultSet rs) throws SQLException {
        ParkingSlot s = new ParkingSlot(rs.getString("code"), rs.getString("zone"),
                VehicleType.valueOf(rs.getString("vehicle_type")));
        s.setId(rs.getLong("id"));
        s.loadState(SlotStatus.valueOf(rs.getString("status")), rs.getInt("sensor_occupied") == 1,
                toDateTime(rs.getString("sensor_seen_at")));
        return s;
    }

    /**
     * @param s chỗ đỗ mới
     * @return chỗ đỗ đã có id
     */
    @Override
    protected ParkingSlot insert(ParkingSlot s) {
        s.setId(insertAndGetId("INSERT INTO parking_slots (code, zone, vehicle_type, status, sensor_occupied, sensor_seen_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?)",
                s.getCode(), s.getZone(), s.getVehicleType(), s.getStatus(), s.isSensorOccupied(), s.getSensorSeenAt()));
        return s;
    }

    /**
     * @param s chỗ đỗ đã có id
     * @return chính chỗ đỗ đó
     */
    @Override
    protected ParkingSlot update(ParkingSlot s) {
        execute("UPDATE parking_slots SET code = ?, zone = ?, vehicle_type = ?, status = ?, sensor_occupied = ?, " +
                        "sensor_seen_at = ? WHERE id = ?",
                s.getCode(), s.getZone(), s.getVehicleType(), s.getStatus(), s.isSensorOccupied(), s.getSensorSeenAt(), s.getId());
        return s;
    }

    /**
     * Chọn chỗ gợi ý cho xe vào: chỗ cảm biến đang báo trống, đúng loại xe. Ưu tiên chỗ chưa được gợi ý
     * cho xe nào vào gần đây (xe đó có thể đang trên đường đến chỗ, cảm biến chưa kịp báo có xe),
     * sau đó theo khu, mã chỗ.
     *
     * @param type          loại xe
     * @param reservedSince mốc thời gian: chỗ đã gợi ý cho xe vào sau mốc này (và chưa ra) bị xếp sau
     * @return chỗ gợi ý, hoặc rỗng nếu cảm biến báo khu đã kín
     */
    public Optional<ParkingSlot> findSuggestion(VehicleType type, LocalDateTime reservedSince) {
        return queryOne(selectSql() + " WHERE t.vehicle_type = ? AND t.status = 'AVAILABLE' ORDER BY " +
                "EXISTS(SELECT 1 FROM parking_sessions p WHERE p.slot_id = t.id AND p.status = 'PARKED' " +
                "AND p.check_in_time >= ?), t.zone, t.code LIMIT 1", type, reservedSince);
    }

    /**
     * @param type loại xe
     * @return số chỗ đang sử dụng được (không bảo trì) của loại xe => sức chứa để chặn xe vào khi đầy
     */
    public long countUsable(VehicleType type) {
        return db.queryForLong("SELECT COUNT(*) FROM parking_slots WHERE vehicle_type = ? AND status <> 'MAINTENANCE'", type);
    }

    /**
     * @param type loại xe
     * @return số chỗ cảm biến đang báo có xe (kể cả chỗ bảo trì) của loại xe
     */
    public long countSensorOccupied(VehicleType type) {
        return db.queryForLong("SELECT COUNT(*) FROM parking_slots WHERE vehicle_type = ? AND sensor_occupied = 1", type);
    }

    /**
     * @param code mã chỗ (không phân biệt hoa thường)
     * @return chỗ đỗ nếu có
     */
    public Optional<ParkingSlot> findByCode(String code) {
        return queryOne(selectSql() + " WHERE lower(t.code) = lower(?)", code);
    }

    /**
     * @param slotId id chỗ đỗ
     * @return {@code true} nếu chỗ đã từng được gợi ý cho lượt gửi (không được xóa, chỉ chuyển bảo trì)
     */
    public boolean hasSessions(long slotId) {
        return exists("FROM parking_sessions WHERE slot_id = ?", slotId);
    }
}
