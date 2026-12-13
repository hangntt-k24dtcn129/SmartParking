package com.smartparking.exception;

/**
 * Không tìm thấy đối tượng được yêu cầu (HTTP 404).
 * Ví dụ: tra mã vé không có xe nào trong bãi, id chỗ đỗ không tồn tại.
 */
public class NotFoundException extends AppException {
    private static final long serialVersionUID = 1L;

    /**
     * @param message thông báo lỗi hiển thị cho người dùng
     */
    public NotFoundException(String message) {
        super(404, message);
    }
}
