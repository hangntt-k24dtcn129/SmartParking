package com.smartparking.model;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Lớp TRỪU TƯỢNG người dùng - không thể tạo trực tiếp ({@code new User()} là lỗi biên dịch).
 * Ba lớp con {@link Admin}, {@link Attendant}, {@link Customer} bắt buộc cài đặt
 * {@link #getRole()} và {@link #getHomeView()}.
 *
 * <ul>
 *   <li><b>Đóng gói:</b> thuộc tính {@code private}, truy cập qua getter/setter; {@code passwordHash} không bao giờ xuất ra {@link #toMap()}.</li>
 *   <li><b>Kế thừa:</b> các lớp con dùng lại toàn bộ thuộc tính và hành vi chung.</li>
 *   <li><b>Đa hình:</b> {@link #hasPermission(Permission)} gọi {@link #getRole()}; kết quả khác nhau tùy đối tượng thực tế.</li>
 * </ul>
 * Lưu trong bảng {@code users} theo kỹ thuật Single Table Inheritance (cột {@code role}).
 */
public abstract class User extends BaseEntity {
    private String username;
    private String passwordHash;
    private String fullName;
    private String email;
    private String phone;
    private boolean active = true;
    private LocalDateTime createdAt;

    /**
     * Vai trò của người dùng - mỗi lớp con tự trả về vai trò của mình.
     *
     * @return {@link Role#ADMIN}, {@link Role#ATTENDANT} hoặc {@link Role#CUSTOMER}
     */
    public abstract Role getRole();

    /**
     * Màn hình mặc định sau khi đăng nhập - mỗi vai trò một màn hình.
     *
     * @return tên màn hình trong giao diện SPA (vd "gate", "reports", "passes")
     */
    public abstract String getHomeView();

    /**
     * Kiểm tra người dùng có một quyền hay không. Tài khoản bị khóa thì mất toàn bộ quyền.
     *
     * @param permission quyền cần kiểm tra
     * @return {@code true} nếu tài khoản đang hoạt động và vai trò có quyền đó
     */
    public boolean hasPermission(Permission permission) {
        return active && getRole().hasPermission(permission);
    }

    /**
     * Xuất thông tin người dùng ra JSON (kèm vai trò, danh sách quyền, màn hình mặc định).
     * Cố ý không xuất {@code passwordHash}.
     *
     * @return Map thông tin người dùng
     */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = super.toMap();
        map.put("username", username);
        map.put("fullName", fullName);
        map.put("email", email);
        map.put("phone", phone);
        map.put("role", getRole());
        map.put("roleLabel", getRole().getLabel());
        map.put("active", active);
        map.put("createdAt", createdAt);
        map.put("homeView", getHomeView());
        map.put("permissions", getRole().getPermissions());
        return map;
    }

    // ----- getter / setter -----

    /** @return tên đăng nhập */
    public String getUsername() { return username; }
    /** @param username tên đăng nhập (đã kiểm tra định dạng ở {@code Validator}) */
    public void setUsername(String username) { this.username = username; }

    /** @return chuỗi băm PBKDF2 của mật khẩu (không phải mật khẩu gốc) */
    public String getPasswordHash() { return passwordHash; }
    /** @param passwordHash chuỗi băm do {@code PasswordHasher} tạo ra */
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    /** @return họ tên */
    public String getFullName() { return fullName; }
    /** @param fullName họ tên */
    public void setFullName(String fullName) { this.fullName = fullName; }

    /** @return email, có thể {@code null} */
    public String getEmail() { return email; }
    /** @param email email (có thể {@code null}) */
    public void setEmail(String email) { this.email = email; }

    /** @return số điện thoại, có thể {@code null} */
    public String getPhone() { return phone; }
    /** @param phone số điện thoại (có thể {@code null}) */
    public void setPhone(String phone) { this.phone = phone; }

    /** @return {@code true} nếu tài khoản đang hoạt động, {@code false} nếu bị khóa */
    public boolean isActive() { return active; }
    /** @param active trạng thái hoạt động (Quản lý khóa / mở khóa) */
    public void setActive(boolean active) { this.active = active; }

    /** @return thời điểm tạo tài khoản */
    public LocalDateTime getCreatedAt() { return createdAt; }
    /** @param createdAt thời điểm tạo tài khoản */
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
