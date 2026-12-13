package com.smartparking.repository;

import com.smartparking.model.BaseEntity;

import java.util.List;
import java.util.Optional;

/**
 * Repository Pattern + Generic: hợp đồng CRUD chung cho mọi thực thể.
 * Tầng Service chỉ làm việc qua các phương thức này nên có thể thay SQLite bằng MySQL/PostgreSQL
 * mà không phải sửa tầng Service.
 *
 * @param <T> kiểu thực thể, bắt buộc là lớp con của {@link BaseEntity}
 */
public interface Repository<T extends BaseEntity> {

    /**
     * @param id khóa chính
     * @return thực thể nếu tìm thấy, ngược lại rỗng
     */
    Optional<T> findById(long id);

    /** @return toàn bộ thực thể theo thứ tự mặc định của bảng */
    List<T> findAll();

    /**
     * Lưu thực thể: chưa có id thì INSERT, có id rồi thì UPDATE.
     *
     * @param entity thực thể cần lưu
     * @return chính thực thể đó (đã được gán id nếu vừa INSERT)
     */
    T save(T entity);

    /**
     * @param id khóa chính
     * @return {@code true} nếu có dòng bị xóa
     */
    boolean deleteById(long id);

    /** @return số dòng trong bảng */
    long count();
}
