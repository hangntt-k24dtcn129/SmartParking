package com.smartparking.config;

import com.smartparking.exception.DataAccessException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

/**
 * Lớp truy cập CSDL SQLite qua JDBC (driver {@code org.xerial:sqlite-jdbc} - thư viện ngoài duy nhất của dự án).
 *
 * <p><b>Singleton Pattern:</b> cả ứng dụng dùng chung một đối tượng Database (constructor {@code private},
 * lấy qua {@link #init(String)} / {@link #getInstance()}).</p>
 *
 * <p>Cung cấp: mở kết nối, chạy script tạo bảng, giao dịch (transaction) và các hàm truy vấn tiện ích.
 * Mọi câu SQL đều chạy bằng {@link PreparedStatement} với tham số "?" để chống SQL Injection.</p>
 */
public final class Database {
    private static Database instance;

    private final String url;
    private final Properties properties = new Properties();
    /** Mỗi luồng (mỗi request HTTP) có thể đang mở một transaction riêng. */
    private final ThreadLocal<Connection> currentTransaction = new ThreadLocal<>();

    /**
     * Một đoạn công việc chạy trên một kết nối JDBC (functional interface, dùng với lambda).
     *
     * @param <T> kiểu kết quả trả về
     */
    @FunctionalInterface
    public interface SqlWork<T> {
        /**
         * @param connection kết nối JDBC đang mở
         * @return kết quả của công việc
         * @throws SQLException lỗi JDBC (được bọc thành {@link DataAccessException})
         */
        T apply(Connection connection) throws SQLException;
    }

    /**
     * Cấu hình kết nối SQLite. {@code private} để buộc dùng {@link #init(String)} (Singleton).
     *
     * @param filePath đường dẫn file CSDL (tự tạo thư mục cha nếu chưa có)
     */
    private Database(String filePath) {
        try {
            Path parent = Path.of(filePath).toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
        } catch (IOException e) {
            throw new IllegalStateException("Không tạo được thư mục dữ liệu", e);
        }
        this.url = "jdbc:sqlite:" + filePath;
        properties.setProperty("foreign_keys", "true");          // bật kiểm tra khóa ngoại
        properties.setProperty("busy_timeout", "5000");          // chờ tối đa 5 giây khi CSDL đang bị khóa
        properties.setProperty("transaction_mode", "IMMEDIATE"); // khóa ghi ngay khi bắt đầu transaction => tránh 2 cổng xếp trùng chỗ
        properties.setProperty("journal_mode", "WAL");           // tối ưu: đọc không bị chặn khi đang ghi
        properties.setProperty("synchronous", "NORMAL");         // an toàn với WAL, ghi nhanh hơn FULL
    }

    /**
     * Khởi tạo Singleton (gọi một lần trong {@code App.main}).
     *
     * @param filePath đường dẫn file CSDL
     * @return đối tượng Database duy nhất
     */
    public static synchronized Database init(String filePath) {
        if (instance == null) {
            instance = new Database(filePath);
        }
        return instance;
    }

    /**
     * @return đối tượng Database đã khởi tạo
     * @throws IllegalStateException nếu chưa gọi {@link #init(String)}
     */
    public static Database getInstance() {
        if (instance == null) throw new IllegalStateException("Database chưa được khởi tạo");
        return instance;
    }

    /**
     * @return kết nối JDBC mới theo cấu hình
     * @throws SQLException nếu không mở được file CSDL
     */
    private Connection open() throws SQLException {
        return DriverManager.getConnection(url, properties);
    }

    /**
     * Chạy công việc trên kết nối của transaction hiện tại (nếu đang trong {@link #inTransaction})
     * hoặc trên một kết nối mới, tự đóng sau khi xong.
     *
     * @param work công việc cần chạy
     * @param <T>  kiểu kết quả
     * @return kết quả của công việc
     * @throws DataAccessException nếu có lỗi JDBC
     */
    public <T> T withConnection(SqlWork<T> work) {
        try {
            Connection tx = currentTransaction.get();
            if (tx != null) {
                return work.apply(tx);
            }
            try (Connection connection = open()) {
                return work.apply(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    /**
     * Chạy nhiều thao tác trong một transaction: hoặc cùng thành công (COMMIT), hoặc cùng bị hủy (ROLLBACK)
     * khi có lỗi. Dùng cho nghiệp vụ đổi nhiều bảng, vd xe vào (thêm lượt gửi + đổi trạng thái chỗ đỗ).
     * Gọi lồng nhau thì dùng chung transaction bên ngoài.
     *
     * @param work các thao tác (gọi Repository bên trong)
     * @param <T>  kiểu kết quả
     * @return kết quả của work
     */
    public <T> T inTransaction(Supplier<T> work) {
        if (currentTransaction.get() != null) {
            return work.get();
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            currentTransaction.set(connection);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                currentTransaction.remove();
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    /**
     * Chạy file script SQL (tạo bảng, chỉ mục) khi khởi động. Bỏ dòng chú thích "--", tách lệnh theo dấu ";".
     * Các lệnh đều là {@code CREATE ... IF NOT EXISTS} nên chạy lại nhiều lần vẫn an toàn.
     *
     * @param scriptFile đường dẫn file .sql
     */
    public void runScript(Path scriptFile) {
        String script;
        try {
            script = Files.readString(scriptFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file " + scriptFile, e);
        }
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) cleaned.append(line).append('\n');
        }
        withConnection(connection -> {
            try (Statement st = connection.createStatement()) {
                for (String sql : cleaned.toString().split(";")) {
                    if (!sql.isBlank()) st.execute(sql);
                }
            }
            return null;
        });
    }

    /**
     * Nâng cấp CSDL tạo từ phiên bản cũ: thêm cột nếu bảng chưa có ({@code CREATE TABLE IF NOT EXISTS}
     * không sửa bảng đã tồn tại). Dùng khi bổ sung tính năng mà vẫn giữ dữ liệu cũ.
     *
     * @param table      tên bảng
     * @param column     tên cột cần có
     * @param definition kiểu và ràng buộc của cột, vd {@code "INTEGER NOT NULL DEFAULT 0"}
     * @return {@code true} nếu vừa thêm cột (CSDL cũ), {@code false} nếu cột đã có sẵn
     */
    public boolean addColumnIfMissing(String table, String column, String definition) {
        return withConnection(connection -> {
            try (Statement st = connection.createStatement()) {
                try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
                    while (rs.next()) {
                        if (rs.getString("name").equalsIgnoreCase(column)) return false;
                    }
                }
                st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
                return true;
            }
        });
    }

    /**
     * Chạy một câu INSERT / UPDATE / DELETE không gắn với Repository nào (vd câu nâng cấp dữ liệu).
     *
     * @param sql    câu lệnh có tham số "?"
     * @param params giá trị tham số
     * @return số dòng bị ảnh hưởng
     */
    public int update(String sql, Object... params) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                bind(ps, params);
                return ps.executeUpdate();
            }
        });
    }

    /**
     * Gán tham số cho câu lệnh theo thứ tự dấu "?". Tự chuyển kiểu Java sang kiểu lưu trong SQLite:
     * ngày giờ => chuỗi ISO-8601, enum => tên hằng, boolean => 0/1.
     *
     * @param ps     câu lệnh đã chuẩn bị
     * @param params các giá trị tham số
     * @throws SQLException lỗi JDBC
     */
    public static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            int index = i + 1;
            if (p == null) {
                ps.setNull(index, Types.NULL);
            } else if (p instanceof LocalDateTime dt) {
                ps.setString(index, dt.withNano(0).toString());
            } else if (p instanceof LocalDate d) {
                ps.setString(index, d.toString());
            } else if (p instanceof Enum<?> e) {
                ps.setString(index, e.name());
            } else if (p instanceof Boolean b) {
                ps.setInt(index, b ? 1 : 0);
            } else {
                ps.setObject(index, p);
            }
        }
    }

    /**
     * Truy vấn trả về danh sách dòng dạng Map tên cột => giá trị (dùng cho báo cáo thống kê).
     *
     * @param sql    câu SELECT có tham số "?"
     * @param params giá trị tham số
     * @return danh sách dòng (giữ thứ tự cột)
     */
    public List<Map<String, Object>> queryForList(String sql, Object... params) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    ResultSetMetaData md = rs.getMetaData();
                    List<Map<String, Object>> rows = new ArrayList<>();
                    while (rs.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= md.getColumnCount(); i++) {
                            row.put(md.getColumnLabel(i), rs.getObject(i));
                        }
                        rows.add(row);
                    }
                    return rows;
                }
            }
        });
    }

    /**
     * Truy vấn trả về một số (COUNT, SUM, EXISTS...).
     *
     * @param sql    câu SELECT trả về 1 cột số
     * @param params giá trị tham số
     * @return giá trị cột đầu tiên của dòng đầu tiên, hoặc 0 nếu không có dòng
     */
    public long queryForLong(String sql, Object... params) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0L;
                }
            }
        });
    }

    /**
     * Truy vấn trả về một chuỗi (vd MAX của cột ngày).
     *
     * @param sql    câu SELECT trả về 1 cột
     * @param params giá trị tham số
     * @return giá trị cột đầu tiên của dòng đầu tiên, hoặc rỗng nếu không có / NULL
     */
    public Optional<String> queryForString(String sql, Object... params) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.ofNullable(rs.getString(1)) : Optional.<String>empty();
                }
            }
        });
    }
}
