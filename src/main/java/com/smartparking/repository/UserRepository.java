package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.Role;
import com.smartparking.model.User;
import com.smartparking.model.UserFactory;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Truy cập bảng {@code users}. Ba lớp con Admin / Attendant / Customer lưu chung một bảng
 * (Single Table Inheritance), phân biệt bằng cột {@code role}.
 */
public class UserRepository extends AbstractRepository<User> {

    /** @param db đối tượng truy cập CSDL */
    public UserRepository(Database db) {
        super(db);
    }

    /** @return "users" */
    @Override
    protected String tableName() {
        return "users";
    }

    /** @return sắp xếp theo vai trò rồi tên đăng nhập */
    @Override
    protected String defaultOrder() {
        return " ORDER BY t.role, t.username";
    }

    /**
     * Đọc một dòng: dùng {@link UserFactory} tạo đúng lớp con theo cột {@code role}, rồi gán thuộc tính.
     *
     * @param rs con trỏ kết quả
     * @return Admin, Attendant hoặc Customer
     * @throws SQLException lỗi JDBC
     */
    @Override
    protected User mapRow(ResultSet rs) throws SQLException {
        User user = UserFactory.create(Role.valueOf(rs.getString("role")));
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPhone(rs.getString("phone"));
        user.setActive(rs.getInt("active") == 1);
        user.setCreatedAt(toDateTime(rs.getString("created_at")));
        return user;
    }

    /**
     * @param u người dùng mới (cột {@code role} lấy từ {@code u.getRole()} - đa hình)
     * @return người dùng đã có id
     */
    @Override
    protected User insert(User u) {
        if (u.getCreatedAt() == null) u.setCreatedAt(LocalDateTime.now());
        u.setId(insertAndGetId(
                "INSERT INTO users (username, password_hash, full_name, email, phone, role, active, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                u.getUsername(), u.getPasswordHash(), u.getFullName(), u.getEmail(), u.getPhone(),
                u.getRole(), u.isActive(), u.getCreatedAt()));
        return u;
    }

    /**
     * Cập nhật thông tin, mật khẩu, trạng thái khóa (không cho đổi vai trò).
     *
     * @param u người dùng đã có id
     * @return chính người dùng đó
     */
    @Override
    protected User update(User u) {
        execute("UPDATE users SET username = ?, password_hash = ?, full_name = ?, email = ?, phone = ?, active = ? WHERE id = ?",
                u.getUsername(), u.getPasswordHash(), u.getFullName(), u.getEmail(), u.getPhone(), u.isActive(), u.getId());
        return u;
    }

    /**
     * Tìm theo tên đăng nhập, không phân biệt hoa thường (dùng khi đăng nhập và kiểm tra trùng).
     *
     * @param username tên đăng nhập
     * @return người dùng nếu có
     */
    public Optional<User> findByUsername(String username) {
        return queryOne(selectSql() + " WHERE lower(t.username) = lower(?)", username);
    }
}
