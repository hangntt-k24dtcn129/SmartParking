package com.smartparking.repository;

import com.smartparking.config.Database;
import com.smartparking.model.BaseEntity;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lớp trừu tượng cài đặt sẵn phần CRUD lặp lại cho mọi bảng (Template Method Pattern).
 * Lớp con chỉ cần khai báo: tên bảng ({@link #tableName()}), cách đọc 1 dòng ({@link #mapRow(ResultSet)}),
 * câu lệnh {@link #insert(BaseEntity)} / {@link #update(BaseEntity)}, và (tùy chọn) câu SELECT có JOIN.
 * Mọi câu SQL đều dùng {@link PreparedStatement} với tham số "?" để chống SQL Injection.
 *
 * @param <T> kiểu thực thể
 */
public abstract class AbstractRepository<T extends BaseEntity> implements Repository<T> {
    /** Đối tượng truy cập CSDL dùng chung. */
    protected final Database db;

    /** @param db đối tượng truy cập CSDL */
    protected AbstractRepository(Database db) {
        this.db = db;
    }

    /** @return tên bảng trong CSDL */
    protected abstract String tableName();

    /**
     * Chuyển một dòng kết quả thành đối tượng Java.
     *
     * @param rs con trỏ đang đứng ở dòng cần đọc
     * @return thực thể tương ứng
     * @throws SQLException lỗi JDBC
     */
    protected abstract T mapRow(ResultSet rs) throws SQLException;

    /**
     * Thêm mới vào CSDL và gán id được sinh ra.
     *
     * @param entity thực thể chưa có id
     * @return thực thể đã có id
     */
    protected abstract T insert(T entity);

    /**
     * Cập nhật các cột được phép sửa.
     *
     * @param entity thực thể đã có id
     * @return chính thực thể đó
     */
    protected abstract T update(T entity);

    /**
     * Câu SELECT gốc, alias bảng chính là "t". Lớp con ghi đè để JOIN thêm bảng (lấy tên người, mã chỗ...).
     *
     * @return câu SELECT chưa có WHERE / ORDER BY
     */
    protected String selectSql() {
        return "SELECT t.* FROM " + tableName() + " t";
    }

    /** @return mệnh đề ORDER BY mặc định khi liệt kê */
    protected String defaultOrder() {
        return " ORDER BY t.id";
    }

    /** {@inheritDoc} */
    @Override
    public Optional<T> findById(long id) {
        return queryOne(selectSql() + " WHERE t.id = ?", id);
    }

    /** {@inheritDoc} */
    @Override
    public List<T> findAll() {
        return query(selectSql() + defaultOrder());
    }

    /** {@inheritDoc} Dựa vào {@link BaseEntity#isNew()} để chọn INSERT hay UPDATE. */
    @Override
    public T save(T entity) {
        return entity.isNew() ? insert(entity) : update(entity);
    }

    /** {@inheritDoc} */
    @Override
    public boolean deleteById(long id) {
        return execute("DELETE FROM " + tableName() + " WHERE id = ?", id) > 0;
    }

    /** {@inheritDoc} */
    @Override
    public long count() {
        return db.queryForLong("SELECT COUNT(*) FROM " + tableName());
    }

    // ----------------- tiện ích cho lớp con -----------------

    /**
     * Chạy câu SELECT và chuyển mọi dòng thành đối tượng bằng {@link #mapRow(ResultSet)}.
     *
     * @param sql    câu SELECT có tham số "?"
     * @param params giá trị tham số
     * @return danh sách thực thể (rỗng nếu không có dòng nào)
     */
    protected List<T> query(String sql, Object... params) {
        return db.withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                Database.bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    List<T> list = new ArrayList<>();
                    while (rs.next()) list.add(mapRow(rs));
                    return list;
                }
            }
        });
    }

    /**
     * Như {@link #query(String, Object...)} nhưng chỉ lấy dòng đầu tiên.
     *
     * @param sql    câu SELECT
     * @param params giá trị tham số
     * @return thực thể đầu tiên, hoặc rỗng
     */
    protected Optional<T> queryOne(String sql, Object... params) {
        List<T> list = query(sql, params);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /**
     * Chạy câu INSERT / UPDATE / DELETE.
     *
     * @param sql    câu lệnh có tham số "?"
     * @param params giá trị tham số
     * @return số dòng bị ảnh hưởng
     */
    protected int execute(String sql, Object... params) {
        return db.withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                Database.bind(ps, params);
                return ps.executeUpdate();
            }
        });
    }

    /**
     * Chạy câu INSERT rồi lấy khóa chính vừa sinh (cùng một kết nối nên {@code last_insert_rowid()} chính xác).
     *
     * @param sql    câu INSERT
     * @param params giá trị tham số
     * @return id vừa được sinh
     */
    protected long insertAndGetId(String sql, Object... params) {
        return db.withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                Database.bind(ps, params);
                ps.executeUpdate();
            }
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    /**
     * Kiểm tra có ít nhất một dòng thỏa điều kiện. Dùng {@code EXISTS} thay cho {@code COUNT(*)}
     * để SQLite dừng ngay khi gặp dòng đầu tiên (tối ưu).
     *
     * @param fromWhere phần "FROM ... WHERE ..." của câu truy vấn
     * @param params    giá trị tham số
     * @return {@code true} nếu tồn tại
     */
    protected boolean exists(String fromWhere, Object... params) {
        return db.queryForLong("SELECT EXISTS(SELECT 1 " + fromWhere + ")", params) == 1;
    }

    /**
     * @param value chuỗi ngày "yyyy-MM-dd" (có thể {@code null})
     * @return LocalDate hoặc {@code null}
     */
    protected static LocalDate toDate(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    /**
     * @param value chuỗi ngày giờ ISO-8601 (có thể {@code null})
     * @return LocalDateTime hoặc {@code null}
     */
    protected static LocalDateTime toDateTime(String value) {
        return value == null ? null : LocalDateTime.parse(value);
    }

    /**
     * Đọc cột số nguyên có thể NULL ({@code rs.getLong} trả 0 cho NULL nên phải kiểm tra {@code wasNull}).
     *
     * @param rs     con trỏ kết quả
     * @param column tên cột
     * @return giá trị hoặc {@code null}
     * @throws SQLException lỗi JDBC
     */
    protected static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long v = rs.getLong(column);
        return rs.wasNull() ? null : v;
    }
}
