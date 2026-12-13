package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.Vehicle;
import com.smartparking.model.VehicleFactory;
import com.smartparking.model.VehicleType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Truy cập bảng {@code vehicles} - xe do khách hàng đăng ký (để mua vé tháng).
 * Bicycle / Motorbike / Car lưu chung một bảng, phân biệt bằng cột {@code vehicle_type}.
 */
public class VehicleRepository extends AbstractRepository<Vehicle> {

    /** @param db đối tượng truy cập CSDL */
    public VehicleRepository(Database db) {
        super(db);
    }

    /** @return "vehicles" */
    @Override
    protected String tableName() {
        return "vehicles";
    }

    /**
     * Đọc một dòng: {@link VehicleFactory} tạo đúng lớp con Bicycle / Motorbike / Car theo cột {@code vehicle_type}.
     *
     * @param rs con trỏ kết quả
     * @return đối tượng xe
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected Vehicle mapRow(ResultSet rs) throws SQLException {
        Vehicle v = VehicleFactory.create(VehicleType.valueOf(rs.getString("vehicle_type")));
        v.setId(rs.getLong("id"));
        v.setOwnerId(nullableLong(rs, "owner_id"));
        v.setPlate(rs.getString("plate"));
        v.setBrand(rs.getString("brand"));
        v.setColor(rs.getString("color"));
        v.setCreatedAt(toDateTime(rs.getString("created_at")));
        return v;
    }

    /**
     * @param v xe mới
     * @return xe đã có id
     */
    @Override
    protected Vehicle insert(Vehicle v) {
        if (v.getCreatedAt() == null) v.setCreatedAt(LocalDateTime.now());
        v.setId(insertAndGetId(
                "INSERT INTO vehicles (owner_id, plate, vehicle_type, brand, color, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                v.getOwnerId(), v.getPlate(), v.getType(), v.getBrand(), v.getColor(), v.getCreatedAt()));
        return v;
    }

    /**
     * @param v xe đã có id (không cho đổi loại xe và chủ xe)
     * @return chính xe đó
     */
    @Override
    protected Vehicle update(Vehicle v) {
        execute("UPDATE vehicles SET plate = ?, brand = ?, color = ? WHERE id = ?",
                v.getPlate(), v.getBrand(), v.getColor(), v.getId());
        return v;
    }

    /**
     * @param ownerId id khách hàng
     * @return danh sách xe của khách, theo thứ tự đăng ký
     */
    public List<Vehicle> findByOwner(long ownerId) {
        return query(selectSql() + " WHERE t.owner_id = ? ORDER BY t.id", ownerId);
    }

    /**
     * @param plate biển số đã chuẩn hóa
     * @return xe nếu biển số đã được đăng ký
     */
    public Optional<Vehicle> findByPlate(String plate) {
        return queryOne(selectSql() + " WHERE t.plate = ?", plate);
    }

    /**
     * @param ownerId id khách hàng
     * @return số xe khách đã đăng ký (để kiểm tra giới hạn 5 xe)
     */
    public long countByOwner(long ownerId) {
        return db.queryForLong("SELECT COUNT(*) FROM vehicles WHERE owner_id = ?", ownerId);
    }
}
