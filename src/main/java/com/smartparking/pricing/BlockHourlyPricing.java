package com.smartparking.pricing;

import com.smartparking.util.Money;

import java.time.LocalDateTime;

/**
 * Tính phí theo giờ (dùng cho ô tô):
 * <ul>
 *   <li>Block đầu (vd 2 giờ) giá cố định; mỗi giờ tiếp theo (chưa tròn giờ tính tròn) cộng thêm.</li>
 *   <li>Mỗi 24 giờ không vượt quá mức trần {@code dailyCap}.</li>
 * </ul>
 * Ví dụ (2 giờ, 30.000, 10.000, 200.000): gửi 5 giờ 10 phút => 30.000 + 4 x 10.000 = 70.000đ;
 * gửi 26 giờ => 200.000 (ngày đầu, chạm trần) + 30.000 (2 giờ lẻ) = 230.000đ.
 */
public class BlockHourlyPricing extends AbstractPricingPolicy {
    private final int firstBlockHours;
    private final long firstBlockPrice;
    private final long extraHourPrice;
    private final long dailyCap;

    /**
     * @param firstBlockHours số giờ của block đầu
     * @param firstBlockPrice giá block đầu (VNĐ)
     * @param extraHourPrice  giá mỗi giờ tiếp theo (VNĐ)
     * @param dailyCap        mức trần cho mỗi 24 giờ (VNĐ)
     */
    public BlockHourlyPricing(int firstBlockHours, long firstBlockPrice, long extraHourPrice, long dailyCap) {
        this.firstBlockHours = firstBlockHours;
        this.firstBlockPrice = firstBlockPrice;
        this.extraHourPrice = extraHourPrice;
        this.dailyCap = dailyCap;
    }

    /**
     * Chia tổng thời gian thành các ngày trọn vẹn (mỗi ngày tính bằng mức trần) và phần lẻ.
     *
     * @param checkIn thời điểm vào (không dùng, giá không phân biệt ngày/đêm)
     * @param minutes tổng số phút gửi
     * @return tổng phí (VNĐ)
     */
    @Override
    protected long compute(LocalDateTime checkIn, long minutes) {
        long fullDays = minutes / MINUTES_PER_DAY;
        long remainder = minutes % MINUTES_PER_DAY;
        long total = fullDays * dailyCap;
        if (remainder > 0 || fullDays == 0) {
            total += feeWithinOneDay(remainder);
        }
        return total;
    }

    /**
     * Phí cho một khoảng thời gian dưới 24 giờ.
     *
     * @param minutes số phút (0 .. 1439)
     * @return block đầu + số giờ phát sinh x giá giờ, không vượt mức trần
     */
    private long feeWithinOneDay(long minutes) {
        long extraMinutes = Math.max(0, minutes - firstBlockHours * 60L);
        long extraHours = (extraMinutes + 59) / 60; // chưa tròn giờ thì tính tròn
        return Math.min(dailyCap, firstBlockPrice + extraHours * extraHourPrice);
    }

    /** @return mô tả bảng giá theo giờ */
    @Override
    public String describe() {
        return firstBlockHours + " giờ đầu " + Money.format(firstBlockPrice) + ", mỗi giờ tiếp theo "
                + Money.format(extraHourPrice) + "; tối đa " + Money.format(dailyCap) + " mỗi 24 giờ";
    }
}
