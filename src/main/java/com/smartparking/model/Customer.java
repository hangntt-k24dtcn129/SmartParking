package com.smartparking.model;

/** Khách hàng có tài khoản: đăng ký xe, mua / gia hạn vé tháng, xem lịch sử gửi xe. */
public class Customer extends User {
    /** Mỗi khách hàng đăng ký tối đa 5 xe (quy tắc BR10). */
    public static final int MAX_VEHICLES = 5;

    /** @return {@link Role#CUSTOMER} */
    @Override
    public Role getRole() {
        return Role.CUSTOMER;
    }

    /** @return màn hình "passes" (Vé tháng của tôi) */
    @Override
    public String getHomeView() {
        return "passes";
    }

    /**
     * Quy tắc nghiệp vụ nằm ngay trong đối tượng (đóng gói hành vi cùng dữ liệu).
     *
     * @param currentVehicles số xe khách đang có
     * @return {@code true} nếu còn được đăng ký thêm xe
     */
    public boolean canAddVehicle(long currentVehicles) {
        return currentVehicles < MAX_VEHICLES;
    }
}
