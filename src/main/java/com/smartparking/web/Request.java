package com.smartparking.web;

import com.smartparking.exception.ValidationException;
import com.smartparking.model.User;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Bọc {@link HttpExchange} thành đối tượng dễ dùng cho Controller: đọc tham số (đường dẫn, form, query string),
 * cookie, header và người dùng đang đăng nhập. Body chỉ được đọc một lần khi cần (lazy).
 */
public class Request {
    /** Giới hạn kích thước body 1 MB, chống gửi dữ liệu quá lớn làm cạn bộ nhớ. */
    private static final int MAX_BODY_BYTES = 1_048_576;

    private final HttpExchange exchange;
    private final Map<String, String> query;
    private Map<String, String> form;
    private Map<String, String> pathParams = Map.of();
    private User currentUser;

    /** @param exchange request gốc của JDK HttpServer */
    public Request(HttpExchange exchange) {
        this.exchange = exchange;
        this.query = parseUrlEncoded(exchange.getRequestURI().getRawQuery());
    }

    /** @return phương thức HTTP viết hoa (GET, POST, PUT, DELETE) */
    public String method() {
        return exchange.getRequestMethod().toUpperCase();
    }

    /** @return đường dẫn, vd "/api/sessions/5/check-out" */
    public String path() {
        return exchange.getRequestURI().getPath();
    }

    /**
     * @param name tên header
     * @return giá trị đầu tiên của header, hoặc {@code null}
     */
    public String header(String name) {
        return exchange.getRequestHeaders().getFirst(name);
    }

    /** @return tham số trong body dạng application/x-www-form-urlencoded (đọc một lần, lưu lại) */
    private Map<String, String> form() {
        if (form == null) {
            if (method().equals("GET")) {
                form = Map.of();
            } else {
                try {
                    byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES);
                    form = parseUrlEncoded(new String(body, StandardCharsets.UTF_8));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
        return form;
    }

    /**
     * Tìm tham số theo thứ tự ưu tiên: đường dẫn ({id}) => body form => query string.
     *
     * @param name tên tham số
     * @return giá trị, hoặc {@code null} nếu không có
     */
    public String param(String name) {
        if (pathParams.containsKey(name)) return pathParams.get(name);
        String v = form().get(name);
        return v != null ? v : query.get(name);
    }

    /**
     * @param name tên tham số bắt buộc là số nguyên
     * @return giá trị số
     * @throws ValidationException nếu thiếu hoặc không phải số
     */
    public long longParam(String name) {
        String v = param(name);
        try {
            return Long.parseLong(v == null ? "" : v.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Tham số " + name + " không hợp lệ");
        }
    }

    /**
     * Đọc giá trị cookie từ header "Cookie".
     *
     * @param name tên cookie
     * @return giá trị, hoặc {@code null}
     */
    public String cookie(String name) {
        String header = header("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) return kv[1];
        }
        return null;
    }

    /**
     * Thêm header vào phản hồi (vd Set-Cookie khi đăng nhập).
     *
     * @param name  tên header
     * @param value giá trị
     */
    public void addResponseHeader(String name, String value) {
        exchange.getResponseHeaders().add(name, value);
    }

    /** @return {@code true} nếu chạy sau HTTPS proxy (Render...) => bật cờ Secure cho cookie */
    public boolean isSecure() {
        return "https".equalsIgnoreCase(header("X-Forwarded-Proto"));
    }

    /** @param pathParams tham số lấy từ đường dẫn (do {@link HttpApp} gán sau khi khớp route) */
    void setPathParams(Map<String, String> pathParams) {
        this.pathParams = pathParams;
    }

    /** @return người dùng đang đăng nhập, hoặc {@code null} nếu là khách */
    public User getCurrentUser() {
        return currentUser;
    }

    /** @param currentUser người dùng tra được từ cookie phiên */
    void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    /**
     * Tách chuỗi dạng "a=1&b=x%20y" thành Map, giải mã URL theo UTF-8.
     *
     * @param raw chuỗi gốc (có thể {@code null})
     * @return Map tên => giá trị
     */
    static Map<String, String> parseUrlEncoded(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String value = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(key, value);
        }
        return map;
    }
}
