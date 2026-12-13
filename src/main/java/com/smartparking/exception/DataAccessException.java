package com.smartparking.exception;

/**
 * Bọc {@link java.sql.SQLException} (checked exception) thành lỗi runtime (HTTP 500)
 * để tầng Service không phụ thuộc vào JDBC. Chi tiết lỗi gốc chỉ ghi vào log máy chủ,
 * người dùng chỉ thấy thông báo chung (không lộ cấu trúc CSDL).
 */
public class DataAccessException extends AppException {
    private static final long serialVersionUID = 1L;

    /**
     * @param cause lỗi gốc từ JDBC
     */
    public DataAccessException(Throwable cause) {
        super(500, "Lỗi truy cập cơ sở dữ liệu", cause);
    }
}
