package com.smartparking.web;

import com.smartparking.exception.AppException;
import com.smartparking.exception.NotFoundException;
import com.smartparking.service.AuthService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Máy chủ HTTP dùng {@code com.sun.net.httpserver} có sẵn trong JDK (không cần Tomcat / Spring).
 * <ul>
 *   <li>{@code /api/...} => {@link Router} => Controller => trả JSON {@code {"ok":..., "data"|"error":...}}</li>
 *   <li>đường dẫn khác => file tĩnh trong thư mục {@code web/} (HTML, CSS, JS)</li>
 * </ul>
 * Mỗi request API: đọc cookie phiên => tra người dùng => tìm route => gọi handler => chuyển kết quả / lỗi thành JSON.
 */
public class HttpApp {
    /** Tên cookie chứa token phiên đăng nhập. */
    public static final String SESSION_COOKIE = "SP_SESSION";
    private static final Logger LOG = Logger.getLogger(HttpApp.class.getName());
    /** Kiểu nội dung theo phần mở rộng file tĩnh. */
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "html", "text/html; charset=utf-8",
            "css", "text/css; charset=utf-8",
            "js", "application/javascript; charset=utf-8",
            "svg", "image/svg+xml",
            "png", "image/png",
            "ico", "image/x-icon",
            "json", "application/json; charset=utf-8");

    private final Router router;
    private final AuthService authService;
    private final Path webRoot;

    /**
     * @param router      bảng định tuyến đã đăng ký các API
     * @param authService tra người dùng theo token phiên
     * @param webRoot     thư mục chứa giao diện (index.html, app.js, style.css)
     */
    public HttpApp(Router router, AuthService authService, Path webRoot) {
        this.router = router;
        this.authService = authService;
        this.webRoot = webRoot.toAbsolutePath().normalize();
    }

    /**
     * Khởi động máy chủ trên mọi địa chỉ mạng của máy, xử lý song song bằng 16 luồng.
     *
     * @param port cổng lắng nghe (mặc định 8080, hoặc biến môi trường PORT khi chạy cloud)
     * @throws IOException nếu cổng đang bị chiếm
     */
    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();
    }

    /**
     * Điểm vào của mọi request: gắn header bảo mật rồi chuyển sang xử lý API hoặc file tĩnh.
     *
     * @param exchange request/response hiện tại
     */
    private void handle(HttpExchange exchange) {
        try {
            addSecurityHeaders(exchange);
            String path = exchange.getRequestURI().getPath();
            if (path.startsWith("/api/")) {
                handleApi(exchange);
            } else {
                serveStatic(exchange, path);
            }
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Lỗi không xử lý được", e);
        } finally {
            exchange.close();
        }
    }

    /**
     * Xử lý request API và trả JSON. Lỗi nghiệp vụ ({@link AppException}) => mã HTTP tương ứng;
     * lỗi bất ngờ => 500 với thông báo chung (chi tiết chỉ ghi log).
     *
     * @param exchange request/response hiện tại
     * @throws IOException lỗi ghi phản hồi
     */
    private void handleApi(HttpExchange exchange) throws IOException {
        Request request = new Request(exchange);
        String token = request.cookie(SESSION_COOKIE);
        if (token != null) authService.currentUser(token).ifPresent(request::setCurrentUser);

        int status = 200;
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            Router.Match match = router.match(request.method(), request.path())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy API " + request.method() + " " + request.path()));
            request.setPathParams(match.params());
            Object data = match.handler().handle(request);
            body.put("ok", true);
            body.put("data", data);
        } catch (AppException e) {
            if (e.getStatus() >= 500) LOG.log(Level.SEVERE, e.getMessage(), e);
            status = e.getStatus();
            body.put("ok", false);
            body.put("error", e.getMessage());
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Lỗi hệ thống", e);
            status = 500;
            body.put("ok", false);
            body.put("error", "Lỗi hệ thống, vui lòng thử lại sau");
        }
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        send(exchange, status, "application/json; charset=utf-8", Json.stringify(body).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Trả file tĩnh trong {@code web/}. "/" => index.html. Chặn truy cập ra ngoài thư mục (Path Traversal).
     *
     * @param exchange request/response hiện tại
     * @param path     đường dẫn yêu cầu
     * @throws IOException lỗi đọc file / ghi phản hồi
     */
    private void serveStatic(HttpExchange exchange, String path) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        if (!method.equals("GET") && !method.equals("HEAD")) {
            send(exchange, 405, "text/plain; charset=utf-8", "Method Not Allowed".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String relative = path.equals("/") ? "index.html" : path.substring(1);
        Path file = webRoot.resolve(relative).normalize();
        // Chặn Path Traversal (vd: /../../etc/passwd)
        if (!file.startsWith(webRoot) || !Files.isRegularFile(file)) {
            send(exchange, 404, "text/plain; charset=utf-8", "404 - Không tìm thấy".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String name = file.getFileName().toString();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        send(exchange, 200, CONTENT_TYPES.getOrDefault(ext, "application/octet-stream"), Files.readAllBytes(file));
    }

    /**
     * Header bảo mật cho mọi phản hồi: chống đoán kiểu nội dung, chống nhúng iframe (clickjacking),
     * Content-Security-Policy chỉ cho chạy script / style của chính trang (chặn XSS inline).
     *
     * @param exchange request/response hiện tại
     */
    private void addSecurityHeaders(HttpExchange exchange) {
        var h = exchange.getResponseHeaders();
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "no-referrer");
        h.set("Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; frame-ancestors 'none'");
    }

    /**
     * Ghi phản hồi.
     *
     * @param exchange    request/response hiện tại
     * @param status      mã HTTP
     * @param contentType kiểu nội dung
     * @param bytes       nội dung (bỏ qua với request HEAD)
     * @throws IOException lỗi ghi phản hồi
     */
    private void send(HttpExchange exchange, int status, String contentType, byte[] bytes) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        if (exchange.getRequestMethod().equalsIgnoreCase("HEAD")) {
            exchange.sendResponseHeaders(status, -1); // HEAD: chỉ trả header, không có body
            return;
        }
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
