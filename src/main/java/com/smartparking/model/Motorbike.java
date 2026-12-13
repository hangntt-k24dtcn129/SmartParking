package com.smartparking.model;

import com.smartparking.pricing.PerTurnPricing;
import com.smartparking.pricing.PricingPolicy;

/** Xe máy: tính phí theo lượt (ban ngày 5.000đ, ban đêm 10.000đ), vé tháng 120.000đ. */
public class Motorbike extends MotorVehicle {
    /** Chính sách giá dùng chung cho mọi xe máy ({@code static final}: tạo 1 lần, không tạo lại mỗi xe). */
    private static final PricingPolicy PRICING = new PerTurnPricing(5_000, 10_000);

    /** @return {@link VehicleType#MOTORBIKE} */
    @Override
    public VehicleType getType() {
        return VehicleType.MOTORBIKE;
    }

    /** @return chính sách tính theo lượt ngày/đêm */
    @Override
    public PricingPolicy getPricingPolicy() {
        return PRICING;
    }

    /** @return 120.000đ */
    @Override
    public long getMonthlyPassPrice() {
        return 120_000;
    }
}
