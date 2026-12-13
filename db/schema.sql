-- =====================================================================
-- SmartParking - Lược đồ cơ sở dữ liệu (SQLite)
-- Chuyển sang MySQL/PostgreSQL: đổi INTEGER PRIMARY KEY AUTOINCREMENT thành
-- AUTO_INCREMENT / SERIAL và kiểu TEXT ngày giờ thành DATE / DATETIME.
-- =====================================================================

-- Người dùng: Single Table Inheritance (Admin, Attendant, Customer chung 1 bảng)
CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT    NOT NULL UNIQUE,
    password_hash TEXT    NOT NULL,
    full_name     TEXT    NOT NULL,
    email         TEXT,
    phone         TEXT,
    role          TEXT    NOT NULL CHECK (role IN ('ADMIN', 'ATTENDANT', 'CUSTOMER')),
    active        INTEGER NOT NULL DEFAULT 1,
    created_at    TEXT    NOT NULL
);

-- Xe do khách hàng đăng ký (dùng để mua vé tháng). Bảng này cũng là Single Table
-- Inheritance: Bicycle / Motorbike / Car phân biệt bằng cột vehicle_type.
CREATE TABLE IF NOT EXISTS vehicles (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    owner_id     INTEGER NOT NULL REFERENCES users (id),
    plate        TEXT    NOT NULL UNIQUE,
    vehicle_type TEXT    NOT NULL CHECK (vehicle_type IN ('BICYCLE', 'MOTORBIKE', 'CAR')),
    brand        TEXT,
    color        TEXT,
    created_at   TEXT    NOT NULL
);

-- Chỗ đỗ: mỗi chỗ thuộc 1 khu, chỉ nhận 1 loại xe và gắn 1 cảm biến phát hiện xe (siêu âm / từ trường).
-- status do CẢM BIẾN quyết định: AVAILABLE (cảm biến báo trống) | OCCUPIED (cảm biến báo có xe)
-- | MAINTENANCE (quản lý tạm khóa chỗ; cảm biến vẫn đo để phát hiện xe đỗ vào chỗ đang bảo trì).
CREATE TABLE IF NOT EXISTS parking_slots (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    code            TEXT NOT NULL UNIQUE,
    zone            TEXT NOT NULL,
    vehicle_type    TEXT NOT NULL CHECK (vehicle_type IN ('BICYCLE', 'MOTORBIKE', 'CAR')),
    status          TEXT NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'MAINTENANCE')),
    sensor_occupied INTEGER NOT NULL DEFAULT 0,  -- giá trị đo gần nhất của cảm biến: 1 có xe, 0 trống
    sensor_seen_at  TEXT                         -- lần cuối nhận tín hiệu từ cảm biến (phát hiện mất tín hiệu)
);

-- Vé tháng: PENDING (chờ thanh toán) -> ACTIVE (đã thanh toán) | REJECTED | CANCELLED
CREATE TABLE IF NOT EXISTS monthly_passes (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    customer_id  INTEGER NOT NULL REFERENCES users (id),
    vehicle_id   INTEGER NOT NULL REFERENCES vehicles (id),
    plate        TEXT    NOT NULL,
    vehicle_type TEXT    NOT NULL,
    start_date   TEXT    NOT NULL,
    end_date     TEXT    NOT NULL,
    price        INTEGER NOT NULL CHECK (price >= 0),
    status       TEXT    NOT NULL CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED', 'CANCELLED')),
    requested_at TEXT    NOT NULL,
    confirmed_by INTEGER REFERENCES users (id),
    paid_at      TEXT,
    note         TEXT,
    CHECK (end_date >= start_date)
);

-- Lượt gửi xe: PARKED (đang trong bãi) -> COMPLETED (đã ra, đã thu phí).
-- slot_id là CHỖ GỢI Ý in trên vé lúc xe vào; xe được đỗ ở chỗ trống bất kỳ đúng khu,
-- chỗ thực tế có xe hay không do cảm biến ghi nhận ở bảng parking_slots.
CREATE TABLE IF NOT EXISTS parking_sessions (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_code    TEXT    NOT NULL UNIQUE,
    plate          TEXT    NOT NULL,
    vehicle_type   TEXT    NOT NULL CHECK (vehicle_type IN ('BICYCLE', 'MOTORBIKE', 'CAR')),
    slot_id        INTEGER NOT NULL REFERENCES parking_slots (id),
    pass_id        INTEGER REFERENCES monthly_passes (id),
    check_in_time  TEXT    NOT NULL,
    check_out_time TEXT,
    fee            INTEGER NOT NULL DEFAULT 0 CHECK (fee >= 0),
    status         TEXT    NOT NULL CHECK (status IN ('PARKED', 'COMPLETED')),
    check_in_by    INTEGER REFERENCES users (id),
    check_out_by   INTEGER REFERENCES users (id)
);

-- Cảnh báo bất thường phát hiện từ cảm biến, chờ nhân viên xử lý:
--   MAINTENANCE_OCCUPIED: có xe đỗ vào chỗ đang bảo trì (slot_id)
--   SENSOR_OFFLINE      : cảm biến mất tín hiệu quá thời gian cho phép (slot_id)
--   UNTICKETED_VEHICLE  : số chỗ cảm biến báo có xe > số vé đang gửi của loại xe đó
--                         => có xe không lấy vé hoặc đỗ sai khu (vehicle_type)
CREATE TABLE IF NOT EXISTS sensor_alerts (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    alert_type   TEXT    NOT NULL CHECK (alert_type IN ('MAINTENANCE_OCCUPIED', 'SENSOR_OFFLINE', 'UNTICKETED_VEHICLE')),
    slot_id      INTEGER REFERENCES parking_slots (id),
    vehicle_type TEXT CHECK (vehicle_type IN ('BICYCLE', 'MOTORBIKE', 'CAR')),
    message      TEXT    NOT NULL,
    created_at   TEXT    NOT NULL,
    resolved_at  TEXT,                           -- NULL = chưa xử lý
    resolved_by  INTEGER REFERENCES users (id)
);

-- Chỉ mục cho các cột thường dùng để lọc / JOIN (tối ưu tốc độ truy vấn)
CREATE INDEX IF NOT EXISTS idx_alerts_resolved ON sensor_alerts (resolved_at);
CREATE INDEX IF NOT EXISTS idx_alerts_slot ON sensor_alerts (slot_id);
CREATE INDEX IF NOT EXISTS idx_vehicles_owner ON vehicles (owner_id);
CREATE INDEX IF NOT EXISTS idx_passes_plate ON monthly_passes (plate);
CREATE INDEX IF NOT EXISTS idx_passes_vehicle ON monthly_passes (vehicle_id);
CREATE INDEX IF NOT EXISTS idx_passes_customer ON monthly_passes (customer_id);
CREATE INDEX IF NOT EXISTS idx_sessions_slot ON parking_sessions (slot_id);
CREATE INDEX IF NOT EXISTS idx_sessions_checkin ON parking_sessions (check_in_time);
CREATE INDEX IF NOT EXISTS idx_passes_status ON monthly_passes (status);
CREATE INDEX IF NOT EXISTS idx_sessions_plate ON parking_sessions (plate);
CREATE INDEX IF NOT EXISTS idx_sessions_status ON parking_sessions (status);
CREATE INDEX IF NOT EXISTS idx_sessions_checkout ON parking_sessions (check_out_time);
