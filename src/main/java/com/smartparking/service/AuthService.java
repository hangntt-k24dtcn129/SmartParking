package com.smartparking.service;

import com.smartparking.exception.ForbiddenException;
import com.smartparking.exception.UnauthorizedException;
import com.smartparking.model.Role;
import com.smartparking.model.User;
import com.smartparking.repository.UserRepository;
import com.smartparking.security.PasswordHasher;
import com.smartparking.security.SessionManager;

import java.util.Optional;

/** Xác thực: đăng nhập, đăng xuất, đăng ký tài khoản khách hàng, tra người dùng theo phiên. */
public class AuthService {
    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordHasher hasher;
    private final SessionManager sessions;

    /**
     * @param userRepository truy cập bảng users
     * @param userService    dùng lại logic tạo tài khoản khi đăng ký
     * @param hasher         kiểm tra mật khẩu
     * @param sessions       tạo / hủy phiên đăng nhập
     */
    public AuthService(UserRepository userRepository, UserService userService,
                       PasswordHasher hasher, SessionManager sessions) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.hasher = hasher;
        this.sessions = sessions;
    }

    /**
     * Kết quả đăng nhập.
     *
     * @param token token phiên (đặt vào cookie)
     * @param user  người dùng đã đăng nhập
     */
    public record LoginResult(String token, User user) {
    }

    /**
     * Đăng nhập. Sai tên hoặc sai mật khẩu đều trả cùng một thông báo để không lộ tài khoản nào tồn tại.
     *
     * @param username tên đăng nhập
     * @param password mật khẩu
     * @return token phiên và thông tin người dùng
     * @throws UnauthorizedException nếu sai thông tin
     * @throws ForbiddenException    nếu tài khoản bị khóa
     */
    public LoginResult login(String username, String password) {
        User user = userRepository.findByUsername(username == null ? "" : username.trim())
                .filter(u -> hasher.verify(password, u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Sai tên đăng nhập hoặc mật khẩu"));
        if (!user.isActive()) {
            throw new ForbiddenException("Tài khoản đã bị khóa, vui lòng liên hệ quản lý bãi xe");
        }
        return new LoginResult(sessions.create(user.getId()), user);
    }

    /** @param token token phiên cần hủy */
    public void logout(String token) {
        sessions.invalidate(token);
    }

    /**
     * Khách tự đăng ký luôn là Khách hàng; tài khoản nhân viên / quản lý do Quản lý tạo.
     *
     * @param username tên đăng nhập
     * @param password mật khẩu
     * @param fullName họ tên
     * @param email    email (không bắt buộc)
     * @param phone    điện thoại (không bắt buộc)
     * @return tài khoản khách hàng mới
     */
    public User registerCustomer(String username, String password, String fullName, String email, String phone) {
        return userService.create(new UserService.NewUser(Role.CUSTOMER, username, password, fullName, email, phone));
    }

    /**
     * Tra người dùng đang đăng nhập theo token (gọi ở mỗi request API).
     *
     * @param token token lấy từ cookie
     * @return người dùng nếu phiên còn hạn và tài khoản chưa bị khóa
     */
    public Optional<User> currentUser(String token) {
        return sessions.resolve(token).flatMap(userRepository::findById).filter(User::isActive);
    }
}
