package com.smartparking.service;

import com.smartparking.config.Database;
import com.smartparking.model.VehicleType;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Thống kê doanh thu và vận hành cho Quản lý (chức năng M04).
 *
 * <p><b>Tối ưu:</b> bản đầu chạy 33 câu truy vấn mỗi lần mở trang (mỗi ngày, mỗi loại xe một câu).
 * Bản này chỉ chạy 5 câu: lấy doanh thu / lượt vào đã GROUP BY theo (ngày, loại xe) trong khoảng thời gian cần,
 * rồi cộng dồn trong Java để ra số liệu hôm nay, tháng này, 7 ngày gần nhất và theo loại xe.</p>
 */
public class ReportService {
    private final Database db;
    private final Clock clock;

    /**
     * @param db    đối tượng truy cập CSDL
     * @param clock đồng hồ (tiêm vào để kiểm thử với ngày giả lập)
     */
    public ReportService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    /**
     * Một ô số liệu đã gộp theo (ngày, loại xe).
     *
     * @param day   ngày "yyyy-MM-dd"
     * @param type  loại xe
     * @param value giá trị (tiền hoặc số lượt)
     */
    private record Cell(String day, VehicleType type, long value) {
    }

    /**
     * Tổng hợp số liệu cho trang Doanh thu.
     *
     * @return Map gồm: revenueToday, revenueMonth, sessionRevenueMonth, passRevenueMonth, parkedNow, entriesToday,
     *         activePasses, pendingPasses, customers, last7Days (danh sách theo ngày), byType (theo loại xe), byZone (theo khu)
     */
    public Map<String, Object> summary() {
        LocalDate today = LocalDate.now(clock);
        String day = today.toString();
        String month = day.substring(0, 7);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate weekStart = today.minusDays(6);
        String from = (weekStart.isBefore(monthStart) ? weekStart : monthStart).toString();

        // ---- 3 truy vấn gộp theo (ngày, loại xe) thay cho 30 truy vấn lẻ ----
        List<Cell> sessionRevenue = grouped("SELECT substr(check_out_time, 1, 10), vehicle_type, SUM(fee) FROM parking_sessions "
                + "WHERE status = 'COMPLETED' AND check_out_time >= ? GROUP BY 1, 2", from);
        List<Cell> passRevenue = grouped("SELECT substr(paid_at, 1, 10), vehicle_type, SUM(price) FROM monthly_passes "
                + "WHERE paid_at IS NOT NULL AND paid_at >= ? GROUP BY 1, 2", from);
        List<Cell> entries = grouped("SELECT substr(check_in_time, 1, 10), vehicle_type, COUNT(*) FROM parking_sessions "
                + "WHERE check_in_time >= ? GROUP BY 1, 2", monthStart.toString());

        long sessionToday = sum(sessionRevenue, c -> c.day().equals(day));
        long passToday = sum(passRevenue, c -> c.day().equals(day));
        long sessionMonth = sum(sessionRevenue, c -> c.day().startsWith(month));
        long passMonth = sum(passRevenue, c -> c.day().startsWith(month));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("today", today);
        m.put("revenueToday", sessionToday + passToday);
        m.put("revenueMonth", sessionMonth + passMonth);
        m.put("sessionRevenueMonth", sessionMonth);
        m.put("passRevenueMonth", passMonth);
        m.put("entriesToday", sum(entries, c -> c.day().equals(day)));

        // ---- 1 truy vấn cho các chỉ số đếm hiện tại ----
        Map<String, Object> counts = db.queryForList(
                "SELECT (SELECT COUNT(*) FROM parking_sessions WHERE status = 'PARKED') AS parkedNow, "
                        + "(SELECT COUNT(*) FROM monthly_passes WHERE status = 'ACTIVE' AND start_date <= ? AND end_date >= ?) AS activePasses, "
                        + "(SELECT COUNT(*) FROM monthly_passes WHERE status = 'PENDING') AS pendingPasses, "
                        + "(SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER') AS customers", today, today).get(0);
        for (String key : List.of("parkedNow", "activePasses", "pendingPasses", "customers")) {
            m.put(key, ((Number) counts.get(key)).longValue());
        }

        // ---- Doanh thu 7 ngày gần nhất (vé lượt + vé tháng), tính từ dữ liệu đã có ----
        List<Map<String, Object>> last7 = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String d = today.minusDays(i).toString();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", d);
            row.put("sessions", sum(sessionRevenue, c -> c.day().equals(d)));
            row.put("passes", sum(passRevenue, c -> c.day().equals(d)));
            last7.add(row);
        }
        m.put("last7Days", last7);

        // ---- Tháng này theo loại xe ----
        List<Map<String, Object>> byType = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("label", type.getLabel());
            row.put("sessions", sum(sessionRevenue, c -> c.type() == type && c.day().startsWith(month)));
            row.put("passes", sum(passRevenue, c -> c.type() == type && c.day().startsWith(month)));
            row.put("count", sum(entries, c -> c.type() == type));
            byType.add(row);
        }
        m.put("byType", byType);

        // ---- Tỷ lệ lấp đầy theo khu ----
        m.put("byZone", db.queryForList(
                "SELECT zone, vehicle_type AS vehicleType, COUNT(*) AS total, " +
                        "SUM(CASE WHEN status = 'OCCUPIED' THEN 1 ELSE 0 END) AS occupied " +
                        "FROM parking_slots GROUP BY zone, vehicle_type ORDER BY zone"));
        return m;
    }

    /**
     * Chạy câu truy vấn trả về 3 cột (ngày, loại xe, giá trị) và chuyển thành danh sách {@link Cell}.
     *
     * @param sql    câu SELECT ... GROUP BY 1, 2
     * @param params giá trị tham số
     * @return danh sách ô số liệu
     */
    private List<Cell> grouped(String sql, Object... params) {
        List<Cell> cells = new ArrayList<>();
        for (Map<String, Object> row : db.queryForList(sql, params)) {
            Object[] v = row.values().toArray();
            cells.add(new Cell((String) v[0], VehicleType.valueOf((String) v[1]), ((Number) v[2]).longValue()));
        }
        return cells;
    }

    /**
     * Cộng giá trị các ô thỏa điều kiện.
     *
     * @param cells  danh sách ô
     * @param filter điều kiện chọn
     * @return tổng giá trị
     */
    private static long sum(List<Cell> cells, Predicate<Cell> filter) {
        return cells.stream().filter(filter).mapToLong(Cell::value).sum();
    }
}
