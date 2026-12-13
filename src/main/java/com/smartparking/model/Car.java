package com.smartparking.model;

import com.smartparking.pricing.BlockHourlyPricing;
import com.smartparking.pricing.PricingPolicy;

/**
 * Ô tô: tính phí theo giờ (2 giờ đầu 30.000đ, mỗi giờ tiếp theo 10.000đ, tối đa 200.000đ mỗi 24 giờ),
 * vé tháng 1.500.000đ.
 */
public class Car extends MotorVehicle {
    /** Chính sách giá dùng chung cho mọi ô tô. */
    private static final PricingPolicy PRICING = new BlockHourlyPricing(2, 30_000, 10_000, 200_000);

    /** @return {@link VehicleType#CAR} */
    @Override
    public VehicleType getType() {
        return VehicleType.CAR;
    }

    /** @return chính sách tính theo giờ có mức trần */
    @Override
    public PricingPolicy getPricingPolicy() {
        return PRICING;
    }

    /** @return 1.500.000đ */
    @Override
    public long getMonthlyPassPrice() {
        return 1_500_000;
    }
}
