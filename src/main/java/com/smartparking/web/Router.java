package com.smartparking.web;

import java.util.*;

/**
 * Bộ định tuyến: ánh xạ (phương thức HTTP, mẫu đường dẫn có tham số như {@code /api/slots/{id}}) => hàm xử lý.
 * Các phương thức {@link #get}, {@link #post}... trả về chính Router để viết nối tiếp (fluent interface).
 */
public class Router {

    /** Hàm xử lý một API (functional interface - Controller truyền vào bằng lambda hoặc method reference). */
    @FunctionalInterface
    public interface Handler {
        /**
         * @param request request đã có người dùng hiện tại và tham số đường dẫn
         * @return dữ liệu trả về (sẽ được chuyển thành JSON)
         * @throws Exception lỗi nghiệp vụ hoặc lỗi bất ngờ (HttpApp chuyển thành mã HTTP)
         */
        Object handle(Request request) throws Exception;
    }

    /**
     * Kết quả khớp route.
     *
     * @param handler hàm xử lý
     * @param params  tham số lấy từ đường dẫn, vd {"id": "5"}
     */
    public record Match(Handler handler, Map<String, String> params) {
    }

    /**
     * Một route đã đăng ký.
     *
     * @param method  phương thức HTTP
     * @param parts   các đoạn đường dẫn đã tách sẵn (tối ưu: tách một lần khi đăng ký)
     * @param handler hàm xử lý
     */
    private record Route(String method, String[] parts, Handler handler) {
    }

    private final List<Route> routes = new ArrayList<>();

    /**
     * @param path    mẫu đường dẫn
     * @param handler hàm xử lý
     * @return chính Router (để nối tiếp)
     */
    public Router get(String path, Handler handler) { return add("GET", path, handler); }

    /**
     * @param path    mẫu đường dẫn
     * @param handler hàm xử lý
     * @return chính Router
     */
    public Router post(String path, Handler handler) { return add("POST", path, handler); }

    /**
     * @param path    mẫu đường dẫn
     * @param handler hàm xử lý
     * @return chính Router
     */
    public Router put(String path, Handler handler) { return add("PUT", path, handler); }

    /**
     * @param path    mẫu đường dẫn
     * @param handler hàm xử lý
     * @return chính Router
     */
    public Router delete(String path, Handler handler) { return add("DELETE", path, handler); }

    /**
     * @param method  phương thức HTTP
     * @param path    mẫu đường dẫn
     * @param handler hàm xử lý
     * @return chính Router
     */
    private Router add(String method, String path, Handler handler) {
        routes.add(new Route(method, split(path), handler));
        return this;
    }

    /**
     * Tìm route khớp với request. Đoạn dạng {@code {ten}} khớp mọi giá trị và được lưu vào params.
     *
     * @param method phương thức HTTP
     * @param path   đường dẫn thực tế
     * @return route khớp đầu tiên (theo thứ tự đăng ký), hoặc rỗng
     */
    public Optional<Match> match(String method, String path) {
        String[] actual = split(path);
        for (Route route : routes) {
            if (!route.method().equals(method) || route.parts().length != actual.length) continue;
            Map<String, String> params = new HashMap<>();
            boolean ok = true;
            for (int i = 0; i < actual.length; i++) {
                String expected = route.parts()[i];
                if (expected.startsWith("{") && expected.endsWith("}")) {
                    params.put(expected.substring(1, expected.length() - 1), actual[i]);
                } else if (!expected.equals(actual[i])) {
                    ok = false;
                    break;
                }
            }
            if (ok) return Optional.of(new Match(route.handler(), params));
        }
        return Optional.empty();
    }

    /**
     * @param path đường dẫn
     * @return các đoạn khác rỗng giữa các dấu "/"
     */
    private static String[] split(String path) {
        return Arrays.stream(path.split("/")).filter(s -> !s.isEmpty()).toArray(String[]::new);
    }
}
