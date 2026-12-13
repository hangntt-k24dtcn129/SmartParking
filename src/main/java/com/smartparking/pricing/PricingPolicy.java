package com.smartparking.pricing;

import java.time.LocalDateTime;

/**
 * Strategy Pattern: "cách tính phí gửi xe" là một chiến lược có thể thay thế.
 * Mỗi lớp con của {@code Vehicle} gắn với một chiến lược; thêm cách tính mới
 * (vd giá giờ cao điểm) chỉ cần viết lớp mới cài đặt interface này, không sửa code cũ.
 */
public interface PricingPolicy {

    /**
     * Tính phí gửi xe.
     *
     * @param checkIn  thời điểm vào
     * @param checkOut thời điểm ra (không được trước {@code checkIn})
     * @return số tiền phải thu (VNĐ)
     */
    long calculate(LocalDateTime checkIn, LocalDateTime checkOut);

    /**
     * Mô tả cách tính bằng tiếng Việt, dùng để sinh bảng giá trên giao diện.
     *
     * @return chuỗi mô tả, vd "2 giờ đầu 30.000đ, mỗi giờ tiếp theo 10.000đ; tối đa 200.000đ mỗi 24 giờ"
     */
    String describe();
}
