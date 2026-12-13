package com.smartparking.model;

import com.smartparking.exception.ValidationException;
import com.smartparking.pricing.PerTurnPricing;
import com.smartparking.pricing.PricingPolicy;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Xe đạp: không có biển số. Khách vãng lai có thể để trống (hệ thống dùng mã vé thay thế);
 * khách mua vé tháng thì dán tem có mã riêng (vd: XD-0001).
 * Vì vậy {@link #normalizePlate(String)} được GHI ĐÈ khác hẳn {@link MotorVehicle}.
 * Giá: 2.000đ/lượt ban ngày, 4.000đ/lượt ban đêm; vé tháng 50.000đ.
 */
public class Bicycle extends Vehicle {
    /** Chính sách giá dùng chung cho mọi xe đạp. */
    private static final PricingPolicy PRICING = new PerTurnPricing(2_000, 4_000);
    /** Mã tem: chữ, số, dấu gạch, 3-15 ký tự. */
    private static final Pattern STICKER = Pattern.compile("^[A-Z0-9\\-]{3,15}$");

    /** @return {@link VehicleType#BICYCLE} */
    @Override
    public VehicleType getType() {
        return VehicleType.BICYCLE;
    }

    /** @return chính sách tính theo lượt ngày/đêm */
    @Override
    public PricingPolicy getPricingPolicy() {
        return PRICING;
    }

    /** @return 50.000đ */
    @Override
    public long getMonthlyPassPrice() {
        return 50_000;
    }

    /**
     * Cho phép để trống (xe đạp vãng lai); nếu có nhập thì phải là mã tem hợp lệ.
     *
     * @param raw mã tem người dùng nhập
     * @return mã tem chữ hoa, hoặc {@code null} nếu để trống
     * @throws ValidationException nếu mã tem sai định dạng
     */
    @Override
    public String normalizePlate(String raw) {
        if (raw == null || raw.isBlank()) return null; // cho phép để trống
        String code = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s", "");
        if (!STICKER.matcher(code).matches()) {
            throw new ValidationException("Mã tem xe đạp chỉ gồm chữ, số, dấu - (3-15 ký tự)");
        }
        return code;
    }
}
