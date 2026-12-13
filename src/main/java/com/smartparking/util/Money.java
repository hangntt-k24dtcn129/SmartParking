package com.smartparking.util;

import java.util.Locale;

/** Tiện ích định dạng tiền Việt Nam. */
public final class Money {

    /** Lớp tiện ích, không cho tạo đối tượng. */
    private Money() {
    }

    /**
     * Định dạng số tiền có dấu chấm phân cách hàng nghìn.
     * Dùng {@link Locale#US} cố định để kết quả không phụ thuộc cài đặt ngôn ngữ của máy.
     *
     * @param amount số tiền (VNĐ)
     * @return chuỗi dạng "200.000đ"
     */
    public static String format(long amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + "đ";
    }
}
