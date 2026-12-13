package com.smartparking.exception;

/**
 * Lớp cha của mọi lỗi nghiệp vụ trong hệ thống. Mỗi lớp con gắn với một mã HTTP cố định.
 *
 * <p>Thể hiện <b>kế thừa và đa hình</b>: tầng web ({@code HttpApp}) chỉ cần bắt {@code AppException}
 * rồi gọi {@link #getStatus()} để biết trả về mã 400, 401, 403, 404 hay 500, không cần biết lớp con cụ thể.
 * Là {@link RuntimeException} nên tầng Service không phải khai báo {@code throws}.</p>
 */
public class AppException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Mã trạng thái HTTP sẽ trả về cho trình duyệt. */
    private final int status;

    /**
     * Tạo lỗi nghiệp vụ.
     *
     * @param status  mã HTTP (vd 400)
     * @param message thông báo tiếng Việt hiển thị cho người dùng
     */
    public AppException(int status, String message) {
        super(message);
        this.status = status;
    }

    /**
     * Tạo lỗi nghiệp vụ có kèm nguyên nhân gốc (để ghi log).
     *
     * @param status  mã HTTP
     * @param message thông báo cho người dùng
     * @param cause   lỗi gốc (vd {@code SQLException})
     */
    public AppException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    /**
     * @return mã trạng thái HTTP tương ứng với lỗi
     */
    public int getStatus() {
        return status;
    }
}
