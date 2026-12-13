package com.smartparking.model;

import com.smartparking.exception.ValidationException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Lớp trừu tượng trung gian cho xe có biển số (xe máy, ô tô).
 * Gom phần kiểm tra biển số dùng chung để 2 lớp con {@link Motorbike} và {@link Car} không phải viết lại.
 */
public abstract class MotorVehicle extends Vehicle {
    /** Biển số VN sau khi bỏ dấu "-", ".", khoảng trắng: 51F12345, 59X123456, 30A12345. */
    private static final Pattern PLATE = Pattern.compile("^[0-9]{2}[A-Z]{1,2}[0-9]{4,6}$");

    /**
     * Bắt buộc có biển số; chuyển chữ hoa, bỏ dấu chấm / gạch / khoảng trắng rồi kiểm tra định dạng.
     *
     * @param raw biển số người dùng nhập, vd "51f-123.45"
     * @return biển số chuẩn hóa, vd "51F12345"
     * @throws ValidationException nếu để trống hoặc sai định dạng
     */
    @Override
    public String normalizePlate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(getType().getLabel() + " bắt buộc phải có biển số");
        }
        String plate = raw.toUpperCase(Locale.ROOT).replaceAll("[\\s.\\-]", "");
        if (!PLATE.matcher(plate).matches()) {
            throw new ValidationException("Biển số \"" + raw.trim() + "\" không đúng định dạng (vd: 51F-123.45, 59X1-234.56)");
        }
        return plate;
    }
}
