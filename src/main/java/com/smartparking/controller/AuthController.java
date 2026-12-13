package com.smartparking.controller;

import com.smartparking.security.SessionManager;
import com.smartparking.service.AuthService;
import com.smartparking.service.UserService;
import com.smartparking.web.HttpApp;
import com.smartparking.web.Request;
import com.smartparking.web.Router;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * API xác thực:
 * <ul>
 *   <li>POST /api/auth/login - đăng nhập (công khai)</li>
 *   <li>POST /api/auth/logout - đăng xuất</li>
 *   <li>POST /api/auth/register - khách vãng lai đăng ký tài khoản khách hàng (công khai)</li>
 *   <li>GET  /api/auth/me - người dùng hiện tại (null nếu là khách)</li>
 *   <li>POST /api/auth/password - đổi mật khẩu (đã đăng nhập)</li>
 * </ul>
 */
public class AuthController extends BaseController {
    private final AuthService authService;
    private final UserService userService;

    /**
     * @param authService đăng nhập / đăng xuất / đăng ký
     * @param userService đổi mật khẩu
     */
    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        router.post("/api/auth/login", this::login)
                .post("/api/auth/logout", this::logout)
                .post("/api/auth/register", this::register)
                .get("/api/auth/me", this::me)
                .post("/api/auth/password", this::changePassword);
    }

    /**
     * Đăng nhập; đặt cookie phiên HttpOnly + SameSite=Strict (thêm Secure khi chạy HTTPS).
     *
     * @param req tham số username, password
     * @return thông tin người dùng
     */
    private Object login(Request req) {
        AuthService.LoginResult result = authService.login(req.param("username"), req.param("password"));
        req.addResponseHeader("Set-Cookie", HttpApp.SESSION_COOKIE + "=" + result.token()
                + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + SessionManager.timeoutSeconds()
                + (req.isSecure() ? "; Secure" : ""));
        return result.user();
    }

    /**
     * Đăng xuất: hủy phiên phía máy chủ và xóa cookie.
     *
     * @param req request hiện tại
     * @return thông báo
     */
    private Object logout(Request req) {
        authService.logout(req.cookie(HttpApp.SESSION_COOKIE));
        req.addResponseHeader("Set-Cookie", HttpApp.SESSION_COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
        return message("Đã đăng xuất");
    }

    /**
     * @param req tham số username, password, fullName, email, phone
     * @return thông báo đăng ký thành công
     */
    private Object register(Request req) {
        authService.registerCustomer(req.param("username"), req.param("password"), req.param("fullName"),
                req.param("email"), req.param("phone"));
        return message("Đăng ký thành công, vui lòng đăng nhập");
    }

    /**
     * @param req request hiện tại
     * @return {"user": người dùng hoặc null}
     */
    private Object me(Request req) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", req.getCurrentUser());
        return m;
    }

    /**
     * @param req tham số oldPassword, newPassword
     * @return thông báo
     */
    private Object changePassword(Request req) {
        userService.changePassword(requireLogin(req), req.param("oldPassword"), req.param("newPassword"));
        return message("Đổi mật khẩu thành công");
    }
}
