package com.smartparking.controller;

import com.smartparking.exception.ForbiddenException;
import com.smartparking.exception.UnauthorizedException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.Permission;
import com.smartparking.model.User;
import com.smartparking.web.Request;
import com.smartparking.web.Router;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lớp cha trừu tượng của mọi Controller: gom các hàm kiểm tra đăng nhập / phân quyền dùng chung.
 * Mỗi Controller con tự khai báo các API của mình trong {@link #registerRoutes(Router)}
 * ({@code App} gọi lần lượt cho từng controller - đa hình).
 * Controller chỉ đọc tham số, kiểm tra quyền rồi gọi Service; không chứa nghiệp vụ.
 */
public abstract class BaseController {

    /**
     * Đăng ký các API của controller vào bộ định tuyến.
     *
     * @param router bộ định tuyến dùng chung
     */
    public abstract void registerRoutes(Router router);

    /**
     * @param request request hiện tại
     * @return người dùng đang đăng nhập
     * @throws UnauthorizedException nếu chưa đăng nhập (HTTP 401)
     */
    protected User requireLogin(Request request) {
        User user = request.getCurrentUser();
        if (user == null) throw new UnauthorizedException("Vui lòng đăng nhập để sử dụng chức năng này");
        return user;
    }

    /**
     * Kiểm tra quyền theo RBAC ở phía máy chủ (không tin vào việc ẩn nút trên giao diện).
     *
     * @param request    request hiện tại
     * @param permission quyền cần có
     * @return người dùng đang đăng nhập (đã đủ quyền)
     * @throws ForbiddenException nếu không đủ quyền (HTTP 403)
     */
    protected User requirePermission(Request request, Permission permission) {
        User user = requireLogin(request);
        if (!user.hasPermission(permission)) {
            throw new ForbiddenException("Bạn không có quyền thực hiện chức năng này");
        }
        return user;
    }

    /**
     * @param text thông báo
     * @return dữ liệu trả về dạng {"message": text}
     */
    protected static Map<String, Object> message(String text) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("message", text);
        return m;
    }

    /**
     * Đọc giá trị đúng / sai từ tham số (thiết bị IoT thường gửi 1/0, giao diện gửi true/false).
     *
     * @param value chuỗi gửi lên
     * @param label tên trường (để ghép thông báo lỗi)
     * @return {@code true} với "1", "true", "on", "yes"; {@code false} với "0", "false", "off", "no"
     * @throws ValidationException nếu thiếu hoặc không đọc được
     */
    protected static boolean parseBoolean(String value, String label) {
        String v = value == null ? "" : value.trim().toLowerCase();
        return switch (v) {
            case "1", "true", "on", "yes" -> true;
            case "0", "false", "off", "no" -> false;
            default -> throw new ValidationException(label + " phải là 1/0 hoặc true/false");
        };
    }

    /**
     * Chuyển chuỗi thành enum (Generic method dùng chung cho mọi enum), sai giá trị thì báo lỗi dễ hiểu.
     *
     * @param type  lớp enum
     * @param value chuỗi người dùng gửi lên (không phân biệt hoa thường)
     * @param label tên trường (để ghép thông báo lỗi)
     * @param <E>   kiểu enum
     * @return hằng enum, hoặc {@code null} nếu để trống
     * @throws ValidationException nếu giá trị không thuộc enum
     */
    protected static <E extends Enum<E>> E parseEnum(Class<E> type, String value, String label) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidationException(label + " không hợp lệ");
        }
    }
}
