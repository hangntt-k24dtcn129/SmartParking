package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.model.VehicleType;
import com.smartparking.service.ParkingService;
import com.smartparking.web.Router;

/**
 * API tại cổng và lịch sử gửi xe:
 * <ul>
 *   <li>POST /api/sessions/check-in - xe vào (vehicleType, plate), trả vé kèm chỗ gợi ý - quyền OPERATE_GATE</li>
 *   <li>GET  /api/sessions/lookup?q= - tra mã vé / biển số, phí tạm tính - quyền OPERATE_GATE</li>
 *   <li>POST /api/sessions/{id}/check-out - xe ra, chốt phí - quyền OPERATE_GATE</li>
 *   <li>GET  /api/sessions/parked - xe đang trong bãi - quyền VIEW_SESSIONS</li>
 *   <li>GET  /api/sessions/today - xe đã ra hôm nay - quyền VIEW_SESSIONS</li>
 *   <li>GET  /api/sessions/my - lịch sử gửi xe của khách - quyền REQUEST_PASS</li>
 * </ul>
 */
public class ParkingController extends BaseController {
    private final ParkingService parkingService;

    /** @param parkingService nghiệp vụ xe vào / ra */
    public ParkingController(ParkingService parkingService) {
        this.parkingService = parkingService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        // Nhân viên tại cổng
        router.post("/api/sessions/check-in", req -> parkingService.checkIn(
                        requirePermission(req, Permission.OPERATE_GATE),
                        parseEnum(VehicleType.class, req.param("vehicleType"), "Loại xe"),
                        req.param("plate")))
                .get("/api/sessions/lookup", req -> {
                    requirePermission(req, Permission.OPERATE_GATE);
                    return parkingService.lookup(req.param("q"));
                })
                .post("/api/sessions/{id}/check-out", req -> parkingService.checkOut(
                        requirePermission(req, Permission.OPERATE_GATE), req.longParam("id")))
                .get("/api/sessions/parked", req -> {
                    requirePermission(req, Permission.VIEW_SESSIONS);
                    return parkingService.parkedNow();
                })
                .get("/api/sessions/today", req -> {
                    requirePermission(req, Permission.VIEW_SESSIONS);
                    return parkingService.completedToday();
                })
                // Khách hàng
                .get("/api/sessions/my", req -> parkingService.myHistory(requirePermission(req, Permission.REQUEST_PASS)));
    }
}
