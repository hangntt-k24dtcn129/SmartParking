package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.service.PassService;
import com.smartparking.web.Router;

/**
 * API vé tháng:
 * <ul>
 *   <li>GET  /api/passes/my - vé của tôi - quyền REQUEST_PASS (khách hàng)</li>
 *   <li>POST /api/passes - mua / gia hạn vé (vehicleId) - quyền REQUEST_PASS</li>
 *   <li>POST /api/passes/{id}/cancel - hủy vé chờ thanh toán - quyền REQUEST_PASS</li>
 *   <li>GET  /api/passes?status= - danh sách vé - quyền PROCESS_PASSES (nhân viên, quản lý)</li>
 *   <li>POST /api/passes/{id}/confirm - xác nhận đã thu tiền - quyền PROCESS_PASSES</li>
 *   <li>POST /api/passes/{id}/reject - từ chối (reason) - quyền PROCESS_PASSES</li>
 * </ul>
 */
public class PassController extends BaseController {
    private final PassService passService;

    /** @param passService nghiệp vụ vé tháng */
    public PassController(PassService passService) {
        this.passService = passService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        // Khách hàng
        router.get("/api/passes/my", req -> passService.myPasses(requirePermission(req, Permission.REQUEST_PASS)))
                .post("/api/passes", req -> passService.request(
                        requirePermission(req, Permission.REQUEST_PASS), req.longParam("vehicleId")))
                .post("/api/passes/{id}/cancel", req -> passService.cancel(
                        requirePermission(req, Permission.REQUEST_PASS), req.longParam("id")));
        // Nhân viên / Quản lý
        router.get("/api/passes", req -> {
                    requirePermission(req, Permission.PROCESS_PASSES);
                    return passService.list(req.param("status"));
                })
                .post("/api/passes/{id}/confirm", req -> passService.confirmPayment(
                        requirePermission(req, Permission.PROCESS_PASSES), req.longParam("id")))
                .post("/api/passes/{id}/reject", req -> passService.reject(
                        requirePermission(req, Permission.PROCESS_PASSES), req.longParam("id"), req.param("reason")));
    }
}
