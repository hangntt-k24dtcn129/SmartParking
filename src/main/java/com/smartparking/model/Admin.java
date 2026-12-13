package com.smartparking.model;

/** Quản lý bãi xe: có mọi quyền của nhân viên, cộng thêm cấu hình chỗ đỗ, tài khoản và xem doanh thu. */
public class Admin extends User {

    /** @return {@link Role#ADMIN} */
    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    /** @return màn hình "reports" (Doanh thu) */
    @Override
    public String getHomeView() {
        return "reports";
    }
}
