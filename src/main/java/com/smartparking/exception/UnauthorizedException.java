package com.smartparking.exception;

/**
 * Chưa đăng nhập, phiên hết hạn hoặc đăng nhập sai (HTTP 401).
 * Giao diện nhận mã này sẽ tự quay về trạng thái "Khách".
 */
public class UnauthorizedException extends AppException {
    private static final long serialVersionUID = 1L;

    /**
     * @param message thông báo lỗi hiển thị cho người dùng
     */
    public UnauthorizedException(String message) {
        super(401, message);
    }
}
