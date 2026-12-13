package com.smartparking.model;

/** Nhân viên bãi xe: trực cổng, ghi nhận xe vào/ra, thu phí, xác nhận thanh toán vé tháng. */
public class Attendant extends User {

    /** @return {@link Role#ATTENDANT} */
    @Override
    public Role getRole() {
        return Role.ATTENDANT;
    }

    /** @return màn hình "gate" (Cổng vào / ra) */
    @Override
    public String getHomeView() {
        return "gate";
    }
}
