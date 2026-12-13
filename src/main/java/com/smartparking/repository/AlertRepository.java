package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.AlertType;
import com.smartparking.model.SensorAlert;
import com.smartparking.model.VehicleType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Truy cập bảng {@code sensor_alerts} - cảnh báo bất thường từ cảm biến.
 * LEFT JOIN {@code parking_slots} (mã chỗ) và {@code users} (tên nhân viên xử lý).
 */
public class AlertRepository extends AbstractRepository<SensorAlert> {

    /** @param db đối tượng truy cập CSDL */
    public AlertRepository(Database db) {
        super(db);
    }

    /** @return "sensor_alerts" */
    @Override
    protected String tableName() {
        return "sensor_alerts";
    }

    /** @return SELECT kèm mã chỗ và tên người xử lý */
    @Override
    protected String selectSql() {
        return "SELECT t.*, s.code AS slot_code, u.full_name AS resolved_by_name FROM sensor_alerts t " +
                "LEFT JOIN parking_slots s ON s.id = t.slot_id LEFT JOIN users u ON u.id = t.resolved_by";
    }

    /** @return cảnh báo mới nhất lên đầu */
    @Override
    protected String defaultOrder() {
        return " ORDER BY t.created_at DESC, t.id DESC";
    }

    /**
     * @param rs con trỏ kết quả
     * @return cảnh báo
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected SensorAlert mapRow(ResultSet rs) throws SQLException {
        SensorAlert a = new SensorAlert();
        a.setId(rs.getLong("id"));
        a.setType(AlertType.valueOf(rs.getString("alert_type")));
        a.setSlotId(nullableLong(rs, "slot_id"));
        String vt = rs.getString("vehicle_type");
        a.setVehicleType(vt == null ? null : VehicleType.valueOf(vt));
        a.setMessage(rs.getString("message"));
        a.setCreatedAt(toDateTime(rs.getString("created_at")));
        a.setResolvedAt(toDateTime(rs.getString("resolved_at")));
        a.setResolvedBy(nullableLong(rs, "resolved_by"));
        a.setSlotCode(rs.getString("slot_code"));
        a.setResolvedByName(rs.getString("resolved_by_name"));
        return a;
    }

    /**
     * @param a cảnh báo mới
     * @return cảnh báo đã có id
     */
    @Override
    protected SensorAlert insert(SensorAlert a) {
        a.setId(insertAndGetId("INSERT INTO sensor_alerts (alert_type, slot_id, vehicle_type, message, created_at) " +
                "VALUES (?, ?, ?, ?, ?)", a.getType(), a.getSlotId(), a.getVehicleType(), a.getMessage(), a.getCreatedAt()));
        return a;
    }

    /**
     * Cập nhật khi nhân viên xử lý cảnh báo.
     *
     * @param a cảnh báo đã có id
     * @return chính cảnh báo đó
     */
    @Override
    protected SensorAlert update(SensorAlert a) {
        execute("UPDATE sensor_alerts SET resolved_at = ?, resolved_by = ? WHERE id = ?", a.getResolvedAt(), a.getResolvedBy(), a.getId());
        return a;
    }

    /** @return các cảnh báo chưa xử lý */
    public List<SensorAlert> findOpen() {
        return query(selectSql() + " WHERE t.resolved_at IS NULL" + defaultOrder());
    }

    /**
     * @param limit số dòng tối đa
     * @return các cảnh báo đã xử lý gần nhất
     */
    public List<SensorAlert> findRecentResolved(int limit) {
        return query(selectSql() + " WHERE t.resolved_at IS NOT NULL ORDER BY t.resolved_at DESC LIMIT ?", limit);
    }

    /**
     * Kiểm tra đã có cảnh báo cùng loại, cùng đối tượng đang chờ xử lý chưa (tránh tạo trùng mỗi lần quét).
     *
     * @param type        loại cảnh báo
     * @param slotId      id chỗ đỗ hoặc {@code null}
     * @param vehicleType loại xe hoặc {@code null}
     * @return {@code true} nếu đã có cảnh báo mở
     */
    public boolean existsOpen(AlertType type, Long slotId, VehicleType vehicleType) {
        return exists("FROM sensor_alerts WHERE resolved_at IS NULL AND alert_type = ? AND slot_id IS ? AND vehicle_type IS ?",
                type, slotId, vehicleType);
    }

    /** @return số cảnh báo chưa xử lý */
    public long countOpen() {
        return db.queryForLong("SELECT COUNT(*) FROM sensor_alerts WHERE resolved_at IS NULL");
    }

    /**
     * Xóa lịch sử cảnh báo của một chỗ đỗ (trước khi xóa chỗ đỗ, tránh vi phạm khóa ngoại).
     *
     * @param slotId id chỗ đỗ
     */
    public void deleteBySlot(long slotId) {
        execute("DELETE FROM sensor_alerts WHERE slot_id = ?", slotId);
    }
}
