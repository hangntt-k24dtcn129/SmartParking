package com.smartparking.exception;

/**
 * Đã đăng nhập nhưng không đủ quyền thực hiện chức năng (HTTP 403).
 * Ví dụ: khách hàng gọi API ghi nhận xe vào, hoặc thao tác trên vé tháng của người khác.
 */
public class ForbiddenException extends AppException {
    private static final long serialVersionUID = 1L;

    /**
     * @param message thông báo lỗi hiển thị cho người dùng
     */
    public ForbiddenException(String message) {
        super(403, message);
    }
}
