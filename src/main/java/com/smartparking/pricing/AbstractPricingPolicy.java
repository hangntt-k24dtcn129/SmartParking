package com.smartparking.pricing;

import com.smartparking.exception.ValidationException;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Template Method Pattern: bước kiểm tra dữ liệu và quy đổi ra số phút được viết MỘT lần
 * trong {@link #calculate(LocalDateTime, LocalDateTime)} ({@code final}, lớp con không ghi đè được);
 * lớp con chỉ cài đặt phần tính tiền riêng trong {@link #compute(LocalDateTime, long)}.
 */
public abstract class AbstractPricingPolicy implements PricingPolicy {
    /** Số phút trong 24 giờ. */
    protected static final int MINUTES_PER_DAY = 24 * 60;

    /**
     * Khung thuật toán cố định: kiểm tra đầu vào => đổi ra số phút => gọi {@link #compute}.
     *
     * @param checkIn  thời điểm vào
     * @param checkOut thời điểm ra
     * @return số tiền phải thu (VNĐ)
     * @throws ValidationException nếu thiếu thời gian hoặc giờ ra trước giờ vào
     */
    @Override
    public final long calculate(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (checkIn == null || checkOut == null) {
            throw new ValidationException("Thiếu thời gian vào hoặc ra");
        }
        if (checkOut.isBefore(checkIn)) {
            throw new ValidationException("Thời gian ra không được trước thời gian vào");
        }
        long minutes = Duration.between(checkIn, checkOut).toMinutes();
        return compute(checkIn, minutes);
    }

    /**
     * Bước riêng của từng chính sách giá.
     *
     * @param checkIn thời điểm vào (để xét ngày / đêm)
     * @param minutes tổng số phút gửi (đã kiểm tra hợp lệ, không âm)
     * @return số tiền phải thu (VNĐ)
     */
    protected abstract long compute(LocalDateTime checkIn, long minutes);

    /**
     * @param time thời điểm cần xét
     * @return {@code true} nếu thuộc khung ban ngày 6h00 - 17h59
     */
    protected static boolean isDayTime(LocalDateTime time) {
        int h = time.getHour();
        return h >= 6 && h < 18;
    }
}
