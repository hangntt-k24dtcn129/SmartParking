package com.smartparking.controller;

import com.smartparking.model.Permission;
import com.smartparking.model.Role;
import com.smartparking.service.UserService;
import com.smartparking.web.Request;
import com.smartparking.web.Router;

/**
 * API quản lý tài khoản (quyền {@link Permission#MANAGE_USERS} - chỉ Quản lý):
 * <ul>
 *   <li>GET  /api/users - danh sách tài khoản</li>
 *   <li>POST /api/users - tạo tài khoản (role, username, password, fullName, email, phone)</li>
 *   <li>POST /api/users/{id}/toggle-active - khóa / mở khóa</li>
 *   <li>POST /api/users/{id}/reset-password - đặt lại mật khẩu (password)</li>
 * </ul>
 */
public class UserController extends BaseController {
    private final UserService userService;

    /** @param userService nghiệp vụ tài khoản */
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** {@inheritDoc} */
    @Override
    public void registerRoutes(Router router) {
        router.get("/api/users", req -> {
                    requirePermission(req, Permission.MANAGE_USERS);
                    return userService.findAll();
                })
                .post("/api/users", this::create)
                .post("/api/users/{id}/toggle-active", req -> userService.toggleActive(
                        requirePermission(req, Permission.MANAGE_USERS), req.longParam("id")))
                .post("/api/users/{id}/reset-password", req -> {
                    requirePermission(req, Permission.MANAGE_USERS);
                    userService.resetPassword(req.longParam("id"), req.param("password"));
                    return message("Đã đặt lại mật khẩu");
                });
    }

    /**
     * @param req tham số role, username, password, fullName, email, phone
     * @return tài khoản vừa tạo
     */
    private Object create(Request req) {
        requirePermission(req, Permission.MANAGE_USERS);
        return userService.create(new UserService.NewUser(parseEnum(Role.class, req.param("role"), "Vai trò"),
                req.param("username"), req.param("password"), req.param("fullName"), req.param("email"), req.param("phone")));
    }
}
