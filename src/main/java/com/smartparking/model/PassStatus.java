package com.smartparking.model;

/** Trạng thái vé tháng (cột {@code monthly_passes.status}). "Hết hạn" không lưu mà tính theo ngày. */
public enum PassStatus {
    /** Khách đã đăng ký, chờ thanh toán tại quầy. */
    PENDING("Chờ thanh toán"),
    /** Nhân viên đã xác nhận thu tiền, vé có hiệu lực trong khoảng start_date..end_date. */
    ACTIVE("Đã thanh toán"),
    /** Nhân viên từ chối (có lý do). */
    REJECTED("Từ chối"),
    /** Khách tự hủy khi còn chờ thanh toán. */
    CANCELLED("Đã hủy");

    private final String label;

    /** @param label tên hiển thị tiếng Việt */
    PassStatus(String label) {
        this.label = label;
    }

    /** @return tên trạng thái hiển thị trên giao diện */
    public String getLabel() {
        return label;
    }
}
