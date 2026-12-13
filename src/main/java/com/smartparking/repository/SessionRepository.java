package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.ParkingSession;
import com.smartparking.model.SessionStatus;
import com.smartparking.model.VehicleType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Truy cập bảng {@code parking_sessions} - các lượt gửi xe.
 * JOIN {@code parking_slots} (mã chỗ gợi ý, khu) và {@code users} (tên nhân viên ghi nhận vào / ra).
 */
public class SessionRepository extends AbstractRepository<ParkingSession> {

    /** @param db đối tượng truy cập CSDL */
    public SessionRepository(Database db) {
        super(db);
    }

    /** @return "parking_sessions" */
    @Override
    protected String tableName() {
        return "parking_sessions";
    }

    /** @return SELECT kèm JOIN chỗ đỗ và hai lần LEFT JOIN users */
    @Override
    protected String selectSql() {
        return "SELECT t.*, s.code AS slot_code, s.zone AS zone, ui.full_name AS check_in_by_name, " +
                "uo.full_name AS check_out_by_name FROM parking_sessions t " +
                "JOIN parking_slots s ON s.id = t.slot_id " +
                "LEFT JOIN users ui ON ui.id = t.check_in_by LEFT JOIN users uo ON uo.id = t.check_out_by";
    }

    /** @return xe vào gần nhất lên đầu */
    @Override
    protected String defaultOrder() {
        return " ORDER BY t.check_in_time DESC";
    }

    /**
     * @param rs con trỏ kết quả
     * @return lượt gửi xe
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected ParkingSession mapRow(ResultSet rs) throws SQLException {
        ParkingSession s = new ParkingSession();
        s.setId(rs.getLong("id"));
        s.setTicketCode(rs.getString("ticket_code"));
        s.setPlate(rs.getString("plate"));
        s.setVehicleType(VehicleType.valueOf(rs.getString("vehicle_type")));
        s.setSlotId(rs.getLong("slot_id"));
        s.setPassId(nullableLong(rs, "pass_id"));
        s.setCheckInTime(toDateTime(rs.getString("check_in_time")));
        s.setCheckOutTime(toDateTime(rs.getString("check_out_time")));
        s.setFee(rs.getLong("fee"));
        s.setStatus(SessionStatus.valueOf(rs.getString("status")));
        s.setCheckInBy(nullableLong(rs, "check_in_by"));
        s.setCheckOutBy(nullableLong(rs, "check_out_by"));
        s.setSlotCode(rs.getString("slot_code"));
        s.setZone(rs.getString("zone"));
        s.setCheckInByName(rs.getString("check_in_by_name"));
        s.setCheckOutByName(rs.getString("check_out_by_name"));
        return s;
    }

    /**
     * @param s lượt gửi mới (xe vào)
     * @return lượt gửi đã có id
     */
    @Override
    protected ParkingSession insert(ParkingSession s) {
        s.setId(insertAndGetId(
                "INSERT INTO parking_sessions (ticket_code, plate, vehicle_type, slot_id, pass_id, check_in_time, " +
                        "check_out_time, fee, status, check_in_by, check_out_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                s.getTicketCode(), s.getPlate(), s.getVehicleType(), s.getSlotId(), s.getPassId(), s.getCheckInTime(),
                s.getCheckOutTime(), s.getFee(), s.getStatus(), s.getCheckInBy(), s.getCheckOutBy()));
        return s;
    }

    /**
     * Cập nhật khi xe ra: giờ ra, phí, trạng thái, nhân viên ghi nhận.
     *
     * @param s lượt gửi đã có id
     * @return chính lượt gửi đó
     */
    @Override
    protected ParkingSession update(ParkingSession s) {
        execute("UPDATE parking_sessions SET check_out_time = ?, fee = ?, status = ?, check_out_by = ? WHERE id = ?",
                s.getCheckOutTime(), s.getFee(), s.getStatus(), s.getCheckOutBy(), s.getId());
        return s;
    }

    /** @return các xe đang trong bãi */
    public List<ParkingSession> findParked() {
        return query(selectSql() + " WHERE t.status = 'PARKED'" + defaultOrder());
    }

    /**
     * @param date ngày cần xem
     * @return các lượt đã ra trong ngày (theo giờ ra), ra gần nhất trước
     */
    public List<ParkingSession> findCompletedOn(LocalDate date) {
        return query(selectSql() + " WHERE t.status = 'COMPLETED' AND substr(t.check_out_time, 1, 10) = ?" +
                " ORDER BY t.check_out_time DESC", date);
    }

    /**
     * Tìm xe đang trong bãi theo mã vé hoặc biển số (dùng ở cổng ra).
     *
     * @param ticketCode mã vé (chữ hoa)
     * @param plate      biển số đã bỏ dấu chấm, gạch
     * @return lượt gửi đang PARKED nếu có
     */
    public Optional<ParkingSession> findParkedByTicketOrPlate(String ticketCode, String plate) {
        return queryOne(selectSql() + " WHERE t.status = 'PARKED' AND (t.ticket_code = ? OR t.plate = ?)", ticketCode, plate);
    }

    /**
     * @param plate biển số
     * @return {@code true} nếu xe đang trong bãi (chặn ghi nhận vào lần 2)
     */
    public boolean isParked(String plate) {
        return exists("FROM parking_sessions WHERE status = 'PARKED' AND plate = ?", plate);
    }

    /**
     * @param type loại xe
     * @return số xe loại đó đang trong bãi (số vé chưa ra)
     */
    public long countParked(VehicleType type) {
        return db.queryForLong("SELECT COUNT(*) FROM parking_sessions WHERE status = 'PARKED' AND vehicle_type = ?", type);
    }

    /**
     * @param code mã vé
     * @return {@code true} nếu mã vé đã được dùng
     */
    public boolean ticketExists(String code) {
        return exists("FROM parking_sessions WHERE ticket_code = ?", code);
    }

    /**
     * Lịch sử gửi xe của các xe thuộc một khách hàng (100 lượt gần nhất).
     *
     * @param ownerId id khách hàng
     * @return danh sách lượt gửi
     */
    public List<ParkingSession> findByOwner(long ownerId) {
        return query(selectSql() + " WHERE t.plate IN (SELECT plate FROM vehicles WHERE owner_id = ?)" + defaultOrder()
                + " LIMIT 100", ownerId);
    }
}
