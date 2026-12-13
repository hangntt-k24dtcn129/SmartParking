package com.smartparking.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Băm mật khẩu bằng PBKDF2-HMAC-SHA256 với salt ngẫu nhiên 16 byte, 100.000 vòng lặp.
 * Định dạng lưu trong cột {@code users.password_hash}: {@code pbkdf2$<số vòng lặp>$<salt base64>$<hash base64>}.
 * CSDL bị lộ cũng không đọc ngược được mật khẩu gốc; mỗi người có salt riêng nên không dò bằng bảng băm sẵn được.
 * Chỉ dùng thư viện có sẵn trong JDK ({@code javax.crypto}), không gọi API bên ngoài.
 */
public class PasswordHasher {
    private static final int ITERATIONS = 100_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    /** Bộ sinh số ngẫu nhiên an toàn mật mã (dùng cho salt). */
    private final SecureRandom random = new SecureRandom();

    /**
     * Băm mật khẩu mới.
     *
     * @param password mật khẩu gốc
     * @return chuỗi băm kèm thông số để lưu CSDL
     */
    public String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, ITERATIONS);
        Base64.Encoder b64 = Base64.getEncoder();
        return "pbkdf2$" + ITERATIONS + "$" + b64.encodeToString(salt) + "$" + b64.encodeToString(hash);
    }

    /**
     * Kiểm tra mật khẩu khi đăng nhập: băm lại với đúng salt và số vòng lặp đã lưu rồi so sánh.
     *
     * @param password mật khẩu người dùng nhập
     * @param stored   chuỗi băm lưu trong CSDL
     * @return {@code true} nếu khớp; {@code false} nếu sai hoặc chuỗi lưu bị hỏng (không ném lỗi)
     */
    public boolean verify(String password, String stored) {
        if (password == null || stored == null) return false;
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !parts[0].equals("pbkdf2")) return false;
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(password.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expected, actual); // so sánh thời gian hằng, chống timing attack
        } catch (IllegalArgumentException e) { // gồm NumberFormatException và lỗi Base64
            return false;
        }
    }

    /**
     * Thực hiện thuật toán PBKDF2.
     *
     * @param password   mật khẩu dạng mảng ký tự
     * @param salt       salt
     * @param iterations số vòng lặp
     * @return khóa dẫn xuất 256 bit
     */
    private byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không băm được mật khẩu", e);
        }
    }
}
