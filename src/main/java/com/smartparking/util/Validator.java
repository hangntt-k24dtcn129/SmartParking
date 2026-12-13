package com.smartparking.util;

import com.smartparking.exception.ValidationException;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Các hàm kiểm tra dữ liệu đầu vào và xử lý chuỗi dùng chung cho tầng Service.
 * Mọi hàm kiểm tra đều ném {@link ValidationException} (HTTP 400) kèm thông báo tiếng Việt khi dữ liệu sai.
 * Các {@link Pattern} được biên dịch sẵn một lần ({@code static final}) để không biên dịch lại mỗi lần gọi.
 */
public final class Validator {
    private static final Pattern USERNAME = Pattern.compile("^[a-zA-Z0-9_.]{3,30}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^[0-9+ ]{8,15}$");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}");

    /** Lớp tiện ích, không cho tạo đối tượng. */
    private Validator() {
    }

    /**
     * Bắt buộc nhập.
     *
     * @param value giá trị người dùng nhập
     * @param label tên trường (để ghép thông báo lỗi)
     * @return giá trị đã cắt khoảng trắng hai đầu
     */
    public static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " không được để trống");
        }
        return value.trim();
    }

    /**
     * Giới hạn độ dài.
     *
     * @param value giá trị (có thể {@code null})
     * @param max   số ký tự tối đa
     * @param label tên trường
     * @return chính giá trị đầu vào
     */
    public static String maxLength(String value, int max, String label) {
        if (value != null && value.length() > max) {
            throw new ValidationException(label + " tối đa " + max + " ký tự");
        }
        return value;
    }

    /**
     * Trường không bắt buộc: chuỗi rỗng được đổi thành {@code null} để lưu CSDL gọn.
     *
     * @param value giá trị người dùng nhập
     * @return giá trị đã cắt khoảng trắng, hoặc {@code null} nếu để trống
     */
    public static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * @param value tên đăng nhập
     * @return tên đăng nhập hợp lệ (3-30 ký tự: chữ không dấu, số, dấu _ hoặc .)
     */
    public static String username(String value) {
        String v = required(value, "Tên đăng nhập");
        if (!USERNAME.matcher(v).matches()) {
            throw new ValidationException("Tên đăng nhập 3-30 ký tự, chỉ gồm chữ không dấu, số, dấu _ hoặc .");
        }
        return v;
    }

    /**
     * @param value mật khẩu
     * @return mật khẩu hợp lệ (6-100 ký tự; giữ nguyên, không cắt khoảng trắng)
     */
    public static String password(String value) {
        if (value == null || value.length() < 6) {
            throw new ValidationException("Mật khẩu phải có ít nhất 6 ký tự");
        }
        if (value.length() > 100) {
            throw new ValidationException("Mật khẩu quá dài");
        }
        return value;
    }

    /**
     * @param value email (không bắt buộc)
     * @return email hợp lệ hoặc {@code null}
     */
    public static String email(String value) {
        String v = optional(value);
        if (v != null && !EMAIL.matcher(v).matches()) {
            throw new ValidationException("Email không hợp lệ");
        }
        return v;
    }

    /**
     * @param value số điện thoại (không bắt buộc)
     * @return số điện thoại hợp lệ (8-15 ký tự số, dấu +, khoảng trắng) hoặc {@code null}
     */
    public static String phone(String value) {
        String v = optional(value);
        if (v != null && !PHONE.matcher(v).matches()) {
            throw new ValidationException("Số điện thoại không hợp lệ");
        }
        return v;
    }

    /**
     * Bỏ dấu tiếng Việt và đổi chữ thường, phục vụ so khớp không phân biệt dấu ("lap trinh" khớp "Lập trình").
     *
     * @param s chuỗi gốc (có thể {@code null})
     * @return chuỗi không dấu, chữ thường, đã cắt khoảng trắng
     */
    public static String normalize(String s) {
        if (s == null) return "";
        String noMarks = COMBINING_MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return noMarks.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).trim();
    }
}
