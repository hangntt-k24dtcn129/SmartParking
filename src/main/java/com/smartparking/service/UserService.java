package com.smartparking.service;

import com.smartparking.exception.NotFoundException;
import com.smartparking.exception.ValidationException;
import com.smartparking.model.Role;
import com.smartparking.model.User;
import com.smartparking.model.UserFactory;
import com.smartparking.repository.UserRepository;
import com.smartparking.security.PasswordHasher;
import com.smartparking.security.SessionManager;
import com.smartparking.util.Validator;

import java.util.List;

/** Nghiệp vụ quản lý tài khoản (chức năng M03 của Quản lý, C01/A01 đổi mật khẩu của mọi vai trò). */
public class UserService {
    private final UserRepository userRepository;
    private final PasswordHasher hasher;
    private final SessionManager sessions;

    /**
     * @param userRepository truy cập bảng users
     * @param hasher         băm mật khẩu
     * @param sessions       quản lý phiên (để đăng xuất người bị khóa)
     */
    public UserService(UserRepository userRepository, PasswordHasher hasher, SessionManager sessions) {
        this.userRepository = userRepository;
        this.hasher = hasher;
        this.sessions = sessions;
    }

    /**
     * Dữ liệu tạo tài khoản (record - lớp dữ liệu bất biến, Java 16+).
     *
     * @param role     vai trò
     * @param username tên đăng nhập
     * @param password mật khẩu gốc
     * @param fullName họ tên
     * @param email    email (không bắt buộc)
     * @param phone    điện thoại (không bắt buộc)
     */
    public record NewUser(Role role, String username, String password, String fullName, String email, String phone) {
    }

    /** @return mọi tài khoản, sắp theo vai trò rồi tên đăng nhập */
    public List<User> findAll() {
        return userRepository.findAll();
    }

    /**
     * @param id id người dùng
     * @return người dùng
     * @throws NotFoundException nếu không tồn tại
     */
    public User getById(long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng #" + id));
    }

    /**
     * Tạo tài khoản mới: kiểm tra dữ liệu, chống trùng tên đăng nhập, băm mật khẩu, tạo đúng lớp con theo vai trò.
     *
     * @param cmd dữ liệu tài khoản
     * @return tài khoản đã lưu
     * @throws ValidationException nếu dữ liệu sai hoặc trùng tên đăng nhập
     */
    public User create(NewUser cmd) {
        if (cmd.role() == null) throw new ValidationException("Vai trò không hợp lệ");
        String username = Validator.username(cmd.username());
        if (userRepository.findByUsername(username).isPresent()) {
            throw new ValidationException("Tên đăng nhập \"" + username + "\" đã tồn tại");
        }
        User user = UserFactory.create(cmd.role());
        user.setUsername(username);
        user.setPasswordHash(hasher.hash(Validator.password(cmd.password())));
        user.setFullName(Validator.maxLength(Validator.required(cmd.fullName(), "Họ tên"), 100, "Họ tên"));
        user.setEmail(Validator.email(cmd.email()));
        user.setPhone(Validator.phone(cmd.phone()));
        return userRepository.save(user);
    }

    /**
     * Khóa / mở khóa tài khoản. Khóa xong thì đăng xuất ngay mọi phiên của người đó.
     *
     * @param actor  quản lý đang thao tác
     * @param userId id tài khoản cần khóa / mở
     * @return tài khoản sau khi đổi trạng thái
     * @throws ValidationException nếu tự khóa chính mình
     */
    public User toggleActive(User actor, long userId) {
        if (actor.getId() == userId) throw new ValidationException("Không thể tự khóa tài khoản của chính mình");
        User user = getById(userId);
        user.setActive(!user.isActive());
        userRepository.save(user);
        if (!user.isActive()) sessions.invalidateUser(userId);
        return user;
    }

    /**
     * Quản lý đặt lại mật khẩu cho người dùng quên mật khẩu; đăng xuất mọi phiên cũ.
     *
     * @param userId      id tài khoản
     * @param newPassword mật khẩu mới
     * @return tài khoản đã cập nhật
     */
    public User resetPassword(long userId, String newPassword) {
        User user = getById(userId);
        user.setPasswordHash(hasher.hash(Validator.password(newPassword)));
        userRepository.save(user);
        sessions.invalidateUser(userId);
        return user;
    }

    /**
     * Người dùng tự đổi mật khẩu (phải nhập đúng mật khẩu cũ).
     *
     * @param user        người dùng đang đăng nhập
     * @param oldPassword mật khẩu hiện tại
     * @param newPassword mật khẩu mới
     * @throws ValidationException nếu mật khẩu hiện tại sai hoặc mật khẩu mới không hợp lệ
     */
    public void changePassword(User user, String oldPassword, String newPassword) {
        if (!hasher.verify(oldPassword, user.getPasswordHash())) {
            throw new ValidationException("Mật khẩu hiện tại không đúng");
        }
        user.setPasswordHash(hasher.hash(Validator.password(newPassword)));
        userRepository.save(user);
    }
}
