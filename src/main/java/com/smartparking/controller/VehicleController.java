package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.model.VehicleType;
import com.smartparking.service.VehicleService;
import com.smartparking.web.Router;

/**
 * API xe của khách hàng (quyền {@link Permission#MANAGE_OWN_VEHICLES}):
 * <ul>
 *   <li>GET    /api/vehicles/my - xe của tôi</li>
 *   <li>POST   /api/vehicles - đăng ký xe (vehicleType, plate, brand, color)</li>
 *   <li>DELETE /api/vehicles/{id} - xóa xe</li>
 * </ul>
 */
public class VehicleController extends BaseController {
    private final VehicleService vehicleService;

    /** @param vehicleService nghiệp vụ xe của khách */
    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        router.get("/api/vehicles/my", req ->
                        vehicleService.myVehicles(requirePermission(req, Permission.MANAGE_OWN_VEHICLES)))
                .post("/api/vehicles", req -> vehicleService.add(
                        requirePermission(req, Permission.MANAGE_OWN_VEHICLES),
                        parseEnum(VehicleType.class, req.param("vehicleType"), "Loại xe"),
                        req.param("plate"), req.param("brand"), req.param("color")))
                .delete("/api/vehicles/{id}", req -> {
                    vehicleService.delete(requirePermission(req, Permission.MANAGE_OWN_VEHICLES), req.longParam("id"));
                    return message("Đã xóa xe");
                });
    }
}
