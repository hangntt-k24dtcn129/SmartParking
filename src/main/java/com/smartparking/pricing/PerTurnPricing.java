package com.smartparking.pricing;

import com.smartparking.util.Money;

import java.time.LocalDateTime;

/**
 * Tính phí theo lượt (dùng cho xe đạp, xe máy):
 * <ul>
 *   <li>Lượt đầu: giá ngày nếu vào lúc 6h-18h, giá đêm nếu vào ngoài khung đó.</li>
 *   <li>Gửi quá 24 giờ: mỗi 24 giờ (hoặc phần lẻ) tiếp theo tính thêm 1 lượt giá đêm.</li>
 * </ul>
 * Ví dụ xe máy (5.000 / 10.000): vào 8h, ra 11h => 5.000đ; gửi 30 giờ => 5.000 + 10.000 = 15.000đ.
 */
public class PerTurnPricing extends AbstractPricingPolicy {
    private final long dayRate;
    private final long nightRate;

    /**
     * @param dayRate   giá một lượt ban ngày (VNĐ)
     * @param nightRate giá một lượt ban đêm, cũng là giá mỗi 24 giờ phát sinh thêm (VNĐ)
     */
    public PerTurnPricing(long dayRate, long nightRate) {
        this.dayRate = dayRate;
        this.nightRate = nightRate;
    }

    /**
     * @param checkIn thời điểm vào (quyết định giá lượt đầu)
     * @param minutes tổng số phút gửi
     * @return giá lượt đầu + (số lượt 24 giờ phát sinh) x giá đêm
     */
    @Override
    protected long compute(LocalDateTime checkIn, long minutes) {
        long turns = Math.max(1, (minutes + MINUTES_PER_DAY - 1) / MINUTES_PER_DAY); // làm tròn lên theo 24 giờ
        long first = isDayTime(checkIn) ? dayRate : nightRate;
        return first + (turns - 1) * nightRate;
    }

    /** @return mô tả bảng giá theo lượt */
    @Override
    public String describe() {
        return "Ban ngày (6h–18h) " + Money.format(dayRate) + "/lượt, ban đêm " + Money.format(nightRate)
                + "/lượt; gửi quá 24 giờ tính thêm " + Money.format(nightRate) + " mỗi 24 giờ";
    }
}
