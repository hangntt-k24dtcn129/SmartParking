package com.smartparking.model;

/**
 * Factory Pattern: tạo đúng lớp con {@link User} theo vai trò.
 * Dùng khi đọc bảng {@code users} (cột {@code role}) và khi tạo tài khoản mới,
 * nhờ đó nơi khác trong chương trình không cần biết có những lớp con nào.
 */
public final class UserFactory {

    /** Lớp tiện ích, không cho tạo đối tượng. */
    private UserFactory() {
    }

    /**
     * @param role vai trò
     * @return đối tượng {@link Admin}, {@link Attendant} hoặc {@link Customer} mới (chưa có dữ liệu)
     */
    public static User create(Role role) {
        return switch (role) {
            case ADMIN -> new Admin();
            case ATTENDANT -> new Attendant();
            case CUSTOMER -> new Customer();
        };
    }
}
