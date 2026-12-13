package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.service.ReportService;
import com.smartparking.web.Router;

/**
 * API thống kê:
 * <ul>
 *   <li>GET /api/reports/summary - doanh thu và vận hành - quyền VIEW_REPORTS (chỉ Quản lý)</li>
 * </ul>
 */
public class ReportController extends BaseController {
    private final ReportService reportService;

    /** @param reportService nghiệp vụ thống kê */
    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        router.get("/api/reports/summary", req -> {
            requirePermission(req, Permission.VIEW_REPORTS);
            return reportService.summary();
        });
    }
}
