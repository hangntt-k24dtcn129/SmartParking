package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.model.VehicleType;
import com.smartparking.service.SlotService;
import com.smartparking.web.Router;

/**
 * API chỗ đỗ và bảng giá:
 * <ul>
 *   <li>GET    /api/slots - tình trạng bãi + sơ đồ chỗ đỗ (công khai)</li>
 *   <li>GET    /api/pricing - bảng giá (công khai)</li>
 *   <li>POST   /api/slots - thêm chỗ đỗ (zone, code, vehicleType) - quyền MANAGE_SLOTS</li>
 *   <li>POST   /api/slots/{id}/maintenance - bật / tắt bảo trì - quyền MANAGE_SLOTS</li>
 *   <li>DELETE /api/slots/{id} - xóa chỗ đỗ - quyền MANAGE_SLOTS</li>
 * </ul>
 */
public class SlotController extends BaseController {
    private final SlotService slotService;

    /** @param slotService nghiệp vụ chỗ đỗ */
    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        // Công khai: khách vãng lai cũng xem được chỗ trống và bảng giá
        router.get("/api/slots", req -> slotService.overview())
                .get("/api/pricing", req -> slotService.pricing())
                // Quản lý
                .post("/api/slots", req -> {
                    requirePermission(req, Permission.MANAGE_SLOTS);
                    return slotService.create(req.param("zone"), req.param("code"),
                            parseEnum(VehicleType.class, req.param("vehicleType"), "Loại xe"));
                })
                .post("/api/slots/{id}/maintenance", req -> {
                    requirePermission(req, Permission.MANAGE_SLOTS);
                    return slotService.toggleMaintenance(req.longParam("id"));
                })
                .delete("/api/slots/{id}", req -> {
                    requirePermission(req, Permission.MANAGE_SLOTS);
                    slotService.delete(req.longParam("id"));
                    return message("Đã xóa chỗ đỗ");
                });
    }
}
