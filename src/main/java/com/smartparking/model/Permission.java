package com.smartparking.model;

/**
 * Các quyền trong hệ thống theo mô hình RBAC (Role Based Access Control).
 * Mỗi {@link Role} giữ một tập quyền; Controller kiểm tra quyền trước khi gọi Service.
 * Các chức năng công khai (xem chỗ trống, bảng giá) không cần quyền.
 */
public enum Permission {
    /** Khách hàng: đăng ký / xóa xe của mình. */
    MANAGE_OWN_VEHICLES,
    /** Khách hàng: mua / gia hạn / hủy vé tháng, xem lịch sử gửi xe. */
    REQUEST_PASS,
    /** Nhân viên: ghi nhận xe vào, xe ra, tra cứu và thu phí. */
    OPERATE_GATE,
    /** Nhân viên: xác nhận thanh toán hoặc từ chối vé tháng. */
    PROCESS_PASSES,
    /** Nhân viên: xem danh sách xe đang trong bãi và xe đã ra trong ngày. */
    VIEW_SESSIONS,
    /** Nhân viên: theo dõi cảm biến, giả lập tín hiệu (demo), xem và xử lý cảnh báo bất thường. */
    MONITOR_SENSORS,
    /** Quản lý: thêm chỗ đỗ, bật/tắt bảo trì, xóa chỗ đỗ. */
    MANAGE_SLOTS,
    /** Quản lý: tạo tài khoản, khóa / mở khóa, đặt lại mật khẩu. */
    MANAGE_USERS,
    /** Quản lý: xem thống kê doanh thu và vận hành. */
    VIEW_REPORTS
}
