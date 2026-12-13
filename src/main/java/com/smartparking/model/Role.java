package com.smartparking.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static com.smartparking.model.Permission.*;

/**
 * Vai trò người dùng và tập quyền tương ứng (enum có thuộc tính và phương thức).
 * Tập quyền được bọc {@code unmodifiableSet} nên không thể bị sửa lúc chạy.
 */
public enum Role {
    /** Quản lý có toàn bộ quyền vận hành, trừ các chức năng riêng của khách hàng. */
    ADMIN("Quản lý bãi xe", EnumSet.complementOf(EnumSet.of(MANAGE_OWN_VEHICLES, REQUEST_PASS))),
    /** Nhân viên trực cổng. */
    ATTENDANT("Nhân viên bãi xe", EnumSet.of(OPERATE_GATE, PROCESS_PASSES, VIEW_SESSIONS, MONITOR_SENSORS)),
    /** Khách hàng có tài khoản. */
    CUSTOMER("Khách hàng", EnumSet.of(MANAGE_OWN_VEHICLES, REQUEST_PASS));

    private final String label;
    private final Set<Permission> permissions;

    /**
     * @param label       tên hiển thị tiếng Việt
     * @param permissions tập quyền của vai trò
     */
    Role(String label, Set<Permission> permissions) {
        this.label = label;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    /** @return tên vai trò hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }

    /** @return tập quyền (chỉ đọc) của vai trò */
    public Set<Permission> getPermissions() {
        return permissions;
    }

    /**
     * @param permission quyền cần kiểm tra
     * @return {@code true} nếu vai trò có quyền đó
     */
    public boolean hasPermission(Permission permission) {
        return permissions.contains(permission);
    }
}
