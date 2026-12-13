package com.smartparking.exception;

/**
 * Dữ liệu đầu vào sai hoặc thao tác vi phạm quy tắc nghiệp vụ (HTTP 400).
 * Ví dụ: biển số sai định dạng, xe đang trong bãi mà vẫn ghi nhận vào, gia hạn vé lần thứ 2.
 */
public class ValidationException extends AppException {
    private static final long serialVersionUID = 1L;

    /**
     * @param message thông báo lỗi tiếng Việt hiển thị cho người dùng
     */
    public ValidationException(String message) {
        super(400, message);
    }
}
