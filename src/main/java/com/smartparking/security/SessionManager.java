package com.smartparking.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Quản lý phiên đăng nhập trong bộ nhớ: mỗi lần đăng nhập sinh một token ngẫu nhiên 256 bit,
 * lưu ở cookie HttpOnly phía trình duyệt. Phiên hết hạn sau 8 giờ không hoạt động (sliding expiration).
 * Dùng {@link ConcurrentHashMap} vì nhiều luồng HTTP truy cập đồng thời.
 */
public class SessionManager {
    private static final Duration TIMEOUT = Duration.ofHours(8);
    /** Chu kỳ dọn các phiên đã hết hạn (tối ưu bộ nhớ khi máy chủ chạy lâu ngày). */
    private static final Duration CLEANUP_INTERVAL = Duration.ofMinutes(10);

    /**
     * Một phiên đăng nhập (record - lớp dữ liệu bất biến).
     *
     * @param userId    id người dùng
     * @param expiresAt thời điểm hết hạn
     */
    private record Session(long userId, Instant expiresAt) {
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final AtomicLong lastCleanup = new AtomicLong(System.currentTimeMillis());

    /**
     * Tạo phiên mới sau khi đăng nhập thành công.
     *
     * @param userId id người dùng
     * @return token (chuỗi Base64 URL-safe) để đặt vào cookie
     */
    public String create(long userId) {
        cleanupIfDue();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(userId, Instant.now().plus(TIMEOUT)));
        return token;
    }

    /**
     * Tra người dùng theo token và gia hạn phiên thêm 8 giờ nếu còn hiệu lực.
     *
     * @param token token lấy từ cookie (có thể {@code null})
     * @return id người dùng, hoặc rỗng nếu token không tồn tại / đã hết hạn
     */
    public Optional<Long> resolve(String token) {
        if (token == null) return Optional.empty();
        Session session = sessions.get(token);
        if (session == null) return Optional.empty();
        if (session.expiresAt().isBefore(Instant.now())) {
            sessions.remove(token);
            return Optional.empty();
        }
        sessions.put(token, new Session(session.userId(), Instant.now().plus(TIMEOUT)));
        return Optional.of(session.userId());
    }

    /**
     * Hủy một phiên (đăng xuất).
     *
     * @param token token cần hủy (bỏ qua nếu {@code null})
     */
    public void invalidate(String token) {
        if (token != null) sessions.remove(token);
    }

    /**
     * Đăng xuất mọi phiên của một người dùng (khi khóa tài khoản hoặc đặt lại mật khẩu).
     *
     * @param userId id người dùng
     */
    public void invalidateUser(long userId) {
        sessions.values().removeIf(s -> s.userId() == userId);
    }

    /** @return thời gian sống của phiên tính bằng giây (dùng cho thuộc tính Max-Age của cookie) */
    public static long timeoutSeconds() {
        return TIMEOUT.toSeconds();
    }

    /**
     * Xóa các phiên đã hết hạn, tối đa một lần mỗi {@link #CLEANUP_INTERVAL}.
     * Không cần luồng nền riêng: việc dọn được "ké" vào lần đăng nhập kế tiếp.
     */
    private void cleanupIfDue() {
        long now = System.currentTimeMillis();
        long last = lastCleanup.get();
        if (now - last < CLEANUP_INTERVAL.toMillis() || !lastCleanup.compareAndSet(last, now)) return;
        Instant instant = Instant.ofEpochMilli(now);
        sessions.values().removeIf(s -> s.expiresAt().isBefore(instant));
    }
}
