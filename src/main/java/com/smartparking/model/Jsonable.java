package com.smartparking.model;

import java.util.Map;

/**
 * Hợp đồng (interface): đối tượng nào cài đặt thì chuyển được thành JSON để trả về giao diện.
 * Lớp {@code web.Json} chỉ làm việc với interface này, không cần biết lớp cụ thể (tính <b>trừu tượng</b>).
 */
public interface Jsonable {

    /**
     * @return các thuộc tính cần xuất ra JSON, theo thứ tự hiển thị (không chứa dữ liệu nhạy cảm như mật khẩu)
     */
    Map<String, Object> toMap();
}
