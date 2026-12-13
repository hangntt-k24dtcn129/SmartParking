package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.MonthlyPass;
import com.smartparking.model.PassStatus;
import com.smartparking.model.VehicleType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Truy cập bảng {@code monthly_passes} - vé tháng. JOIN bảng {@code users} để lấy tên khách và nhân viên. */
public class PassRepository extends AbstractRepository<MonthlyPass> {

    /** @param db đối tượng truy cập CSDL */
    public PassRepository(Database db) {
        super(db);
    }

    /** @return "monthly_passes" */
    @Override
    protected String tableName() {
        return "monthly_passes";
    }

    /** @return SELECT kèm JOIN users (khách hàng) và LEFT JOIN users (nhân viên xác nhận) */
    @Override
    protected String selectSql() {
        return "SELECT t.*, c.full_name AS customer_name, c.phone AS customer_phone, s.full_name AS confirmed_by_name " +
                "FROM monthly_passes t JOIN users c ON c.id = t.customer_id LEFT JOIN users s ON s.id = t.confirmed_by";
    }

    /** @return vé mới nhất lên đầu */
    @Override
    protected String defaultOrder() {
        return " ORDER BY t.id DESC";
    }

    /**
     * @param rs con trỏ kết quả
     * @return vé tháng
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected MonthlyPass mapRow(ResultSet rs) throws SQLException {
        MonthlyPass p = new MonthlyPass();
        p.setId(rs.getLong("id"));
        p.setCustomerId(rs.getLong("customer_id"));
        p.setVehicleId(rs.getLong("vehicle_id"));
        p.setPlate(rs.getString("plate"));
        p.setVehicleType(VehicleType.valueOf(rs.getString("vehicle_type")));
        p.setStartDate(toDate(rs.getString("start_date")));
        p.setEndDate(toDate(rs.getString("end_date")));
        p.setPrice(rs.getLong("price"));
        p.setStatus(PassStatus.valueOf(rs.getString("status")));
        p.setRequestedAt(toDateTime(rs.getString("requested_at")));
        p.setConfirmedBy(nullableLong(rs, "confirmed_by"));
        p.setPaidAt(toDateTime(rs.getString("paid_at")));
        p.setNote(rs.getString("note"));
        p.setCustomerName(rs.getString("customer_name"));
        p.setCustomerPhone(rs.getString("customer_phone"));
        p.setConfirmedByName(rs.getString("confirmed_by_name"));
        return p;
    }

    /**
     * @param p vé mới
     * @return vé đã có id
     */
    @Override
    protected MonthlyPass insert(MonthlyPass p) {
        p.setId(insertAndGetId(
                "INSERT INTO monthly_passes (customer_id, vehicle_id, plate, vehicle_type, start_date, end_date, price, " +
                        "status, requested_at, confirmed_by, paid_at, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                p.getCustomerId(), p.getVehicleId(), p.getPlate(), p.getVehicleType(), p.getStartDate(), p.getEndDate(),
                p.getPrice(), p.getStatus(), p.getRequestedAt(), p.getConfirmedBy(), p.getPaidAt(), p.getNote()));
        return p;
    }

    /**
     * Chỉ cập nhật các cột thay đổi theo vòng đời (trạng thái, người xác nhận, thời điểm thu tiền, ghi chú).
     *
     * @param p vé đã có id
     * @return chính vé đó
     */
    @Override
    protected MonthlyPass update(MonthlyPass p) {
        execute("UPDATE monthly_passes SET status = ?, confirmed_by = ?, paid_at = ?, note = ? WHERE id = ?",
                p.getStatus(), p.getConfirmedBy(), p.getPaidAt(), p.getNote(), p.getId());
        return p;
    }

    /**
     * @param customerId id khách hàng
     * @return vé của khách, mới nhất trước
     */
    public List<MonthlyPass> findByCustomer(long customerId) {
        return query(selectSql() + " WHERE t.customer_id = ?" + defaultOrder(), customerId);
    }

    /**
     * @param status trạng thái cần lọc
     * @return vé theo trạng thái, mới nhất trước
     */
    public List<MonthlyPass> findByStatus(PassStatus status) {
        return query(selectSql() + " WHERE t.status = ?" + defaultOrder(), status);
    }

    /**
     * Tìm vé đã thanh toán có hiệu lực trong ngày cho biển số (dùng khi xe vào cổng).
     *
     * @param plate biển số đã chuẩn hóa
     * @param date  ngày cần kiểm tra
     * @return vé hợp lệ nếu có
     */
    public Optional<MonthlyPass> findValidPass(String plate, LocalDate date) {
        return queryOne(selectSql() + " WHERE t.plate = ? AND t.status = 'ACTIVE' AND t.start_date <= ? AND t.end_date >= ?",
                plate, date, date);
    }

    /**
     * Ngày kết thúc xa nhất trong các vé đã thanh toán / chờ thanh toán của xe,
     * để vé gia hạn nối tiếp ngay sau đó.
     *
     * @param vehicleId id xe
     * @return ngày kết thúc, hoặc rỗng nếu xe chưa có vé
     */
    public Optional<LocalDate> findLatestEndDate(long vehicleId) {
        return db.queryForString("SELECT MAX(end_date) FROM monthly_passes WHERE vehicle_id = ? " +
                "AND status IN ('ACTIVE', 'PENDING')", vehicleId).map(LocalDate::parse);
    }

    /**
     * @param vehicleId id xe
     * @return {@code true} nếu xe đang có vé chờ thanh toán
     */
    public boolean existsPending(long vehicleId) {
        return exists("FROM monthly_passes WHERE vehicle_id = ? AND status = 'PENDING'", vehicleId);
    }

    /**
     * @param vehicleId id xe
     * @return {@code true} nếu xe đã có bất kỳ vé nào (không cho xóa xe)
     */
    public boolean existsByVehicle(long vehicleId) {
        return exists("FROM monthly_passes WHERE vehicle_id = ?", vehicleId);
    }
}
