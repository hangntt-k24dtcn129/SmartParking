package com.smartparking.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Lớp trừu tượng gốc của mọi thực thể lưu trong CSDL (User, Vehicle, ParkingSlot, MonthlyPass, ParkingSession).
 *
 * <p>Gom thuộc tính chung ({@code id}) và hành vi chung ({@code equals/hashCode}, {@code toMap})
 * để các lớp con tái sử dụng (tính <b>kế thừa</b>). Cài đặt {@link Jsonable} để mọi thực thể
 * đều chuyển được thành JSON.</p>
 */
public abstract class BaseEntity implements Jsonable {
    /** Khóa chính trong CSDL; {@code null} khi đối tượng chưa được lưu. {@code protected} để lớp con dùng trực tiếp. */
    protected Long id;

    /** @return khóa chính, hoặc {@code null} nếu chưa lưu */
    public Long getId() {
        return id;
    }

    /** @param id khóa chính do CSDL sinh ra (Repository gán sau khi INSERT) */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Kiểm tra đối tượng đã được lưu vào CSDL chưa. {@code AbstractRepository.save()} dựa vào đây
     * để quyết định gọi INSERT hay UPDATE.
     *
     * @return {@code true} nếu chưa có id (chưa lưu)
     */
    public boolean isNew() {
        return id == null;
    }

    /**
     * Chuyển thực thể thành Map để trả về JSON. Lớp con ghi đè (override), gọi {@code super.toMap()}
     * rồi bổ sung thuộc tính riêng.
     *
     * @return Map có thứ tự (LinkedHashMap) chứa {@code id}
     */
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        return map;
    }

    /**
     * Hai thực thể bằng nhau khi cùng lớp và cùng id (đã lưu).
     *
     * @param o đối tượng cần so sánh
     * @return {@code true} nếu cùng lớp và cùng id khác null
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BaseEntity other = (BaseEntity) o;
        return id != null && id.equals(other.id);
    }

    /** @return mã băm theo id, nhất quán với {@link #equals(Object)} */
    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
