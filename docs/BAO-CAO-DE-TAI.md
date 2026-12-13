# BÁO CÁO ĐỀ TÀI MÔN LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG

## XÂY DỰNG HỆ THỐNG QUẢN LÝ BÃI ĐỖ XE THÔNG MINH – **SmartParking**

> Tài liệu tham khảo. Sơ đồ viết bằng Mermaid: xem trong VS Code (extension *Markdown Preview Mermaid Support*), trên GitHub, hoặc dán vào https://mermaid.live để xuất ảnh PNG đưa vào Word / slide.

---

## MỤC LỤC
1. Mô tả chung về hệ thống
2. Các Actor của hệ thống
3. Chức năng của từng Actor
4. Dạng sản phẩm
5. Công nghệ (Frontend / Backend)
6. Cơ sở dữ liệu
7. Thiết kế hướng đối tượng
8. Bảo mật
9. Cài đặt, chạy thử, triển khai
10. Kịch bản demo khi thuyết trình
11. Hạn chế và hướng phát triển

---

## 1. MÔ TẢ CHUNG VỀ HỆ THỐNG

### 1.1. Bối cảnh
Nhiều bãi giữ xe (chung cư, trường học, tòa văn phòng) vẫn dùng vé giấy và tính tiền thủ công:
- Khách không biết bãi còn chỗ hay đã đầy, phải chạy vào mới biết.
- Nhân viên phải tự nhớ bảng giá, tính giờ gửi ô tô, dễ thu sai, khó kiểm soát thất thoát.
- Vé tháng ghi sổ tay, khó tra cứu khi xe ra vào; không biết vé nào sắp hết hạn.
- Chủ bãi không có số liệu doanh thu theo ngày, theo loại xe.

### 1.2. Mục tiêu
Xây dựng **SmartParking** – ứng dụng web giúp:
- **Ghi nhận xe vào/ra**: in mã vé kèm khu và một chỗ gợi ý còn trống, tra vé theo mã vé hoặc biển số.
- **Cảm biến tại từng chỗ đỗ**: trạng thái trống/có xe do cảm biến quyết định (khách không bắt buộc đỗ đúng chỗ gợi ý); tự cảnh báo xe đỗ vào chỗ bảo trì, xe không có vé, cảm biến mất tín hiệu.
- **Tự tính phí theo từng loại xe** (xe đạp/xe máy theo lượt ngày–đêm; ô tô theo giờ có mức trần).
- **Vé tháng**: khách tự đăng ký/gia hạn online, nhân viên xác nhận thanh toán; xe có vé hợp lệ vào ra miễn phí.
- **Công khai số chỗ trống** và bảng giá cho khách vãng lai.
- **Thống kê doanh thu** theo ngày, theo tháng, theo loại xe; tỷ lệ lấp đầy từng khu.
- Về học thuật: thể hiện rõ **4 tính chất OOP** và các **mẫu thiết kế** (Strategy, Template Method, Factory, Singleton, Repository).

### 1.3. Phạm vi
| Trong phạm vi | Ngoài phạm vi (hướng phát triển) |
|---|---|
| 3 loại xe: xe đạp, xe máy, ô tô | Xe tải, xe điện có sạc |
| Quản lý khu, chỗ đỗ, bảo trì chỗ; API nhận dữ liệu cảm biến + bộ giả lập gateway | Phần cứng cảm biến thật, giao thức MQTT |
| Xe vào/ra, mã vé, tính phí tự động | Nhận diện biển số bằng camera (ANPR) |
| Vé tháng: đăng ký, gia hạn, xác nhận thanh toán | Thanh toán online (VNPay/MoMo) |
| Phân quyền 4 nhóm người dùng, thống kê doanh thu | Ứng dụng di động riêng, xuất hóa đơn điện tử |

### 1.4. Quy tắc nghiệp vụ
| Mã | Quy tắc |
|---|---|
| BR01 | Mỗi chỗ đỗ chỉ nhận **một loại xe** (khu A xe máy, khu B ô tô, khu C xe đạp). Chỗ đang **bảo trì** không được gợi ý cho xe. |
| BR01a | Trạng thái chỗ (trống / có xe) **do cảm biến quyết định**. Vé chỉ ghi **khu** và một **chỗ gợi ý** (ưu tiên chỗ chưa gợi ý cho xe nào trong 15 phút gần đây); khách đỗ chỗ trống bất kỳ trong khu. Xe vào bị chặn khi số vé đang gửi đã bằng số chỗ dùng được, hoặc cảm biến báo khu đã kín. |
| BR01b | Cảnh báo tự động: xe đỗ vào chỗ bảo trì; số chỗ cảm biến báo có xe **lớn hơn** số vé đang gửi (xe không lấy vé / đỗ sai khu); cảm biến không gửi tín hiệu quá **3 phút**. Nhân viên đánh dấu đã xử lý. |
| BR02 | Xe máy, ô tô **bắt buộc có biển số** đúng định dạng VN (vd `51F-123.45`, `59X1-234.56`). Xe đạp vãng lai được để trống, hệ thống dùng mã vé thay biển số. |
| BR03 | Một biển số không thể vào bãi lần 2 khi lượt trước **chưa ra**. |
| BR04 | **Xe máy**: ban ngày (6h–18h) 5.000đ/lượt, ban đêm 10.000đ/lượt; quá 24 giờ, mỗi 24 giờ tính thêm 1 lượt đêm. **Xe đạp**: 2.000đ / 4.000đ, cùng cách tính. |
| BR05 | **Ô tô**: 2 giờ đầu 30.000đ, mỗi giờ tiếp theo 10.000đ (chưa tròn giờ tính tròn), tối đa 200.000đ mỗi 24 giờ. |
| BR06 | Vé tháng: xe máy 120.000đ, ô tô 1.500.000đ, xe đạp 50.000đ. Hiệu lực 1 tháng kể từ ngày bắt đầu. |
| BR07 | Vé tháng mới ở trạng thái **Chờ thanh toán**; chỉ khi nhân viên xác nhận đã thu tiền mới **có hiệu lực**. |
| BR08 | **Gia hạn**: vé mới tự bắt đầu ngay sau ngày hết hạn của vé hiện tại (không mất ngày). Mỗi xe chỉ có tối đa 1 vé chờ thanh toán. |
| BR09 | Xe vào bãi có vé tháng **đúng biển số, đúng loại xe, còn hiệu lực** trong ngày => phí lượt = 0đ. |
| BR10 | Khách hàng đăng ký tối đa 5 xe; xe đạp muốn mua vé tháng phải có mã tem do bãi cấp. Không xóa xe đã có lịch sử vé tháng. |
| BR11 | Không xóa chỗ đỗ đã có lịch sử gửi xe (chỉ chuyển bảo trì); không chuyển bảo trì chỗ đang có xe. |

---

## 2. CÁC ACTOR CỦA HỆ THỐNG

| # | Actor | Mô tả | Lớp trong code |
|---|---|---|---|
| 1 | **Khách vãng lai** (Guest) | Người chưa đăng nhập, xem thông tin bãi | *(không có tài khoản)* |
| 2 | **Khách hàng** (Customer) | Người gửi xe thường xuyên, có tài khoản, mua vé tháng | `Customer extends User` |
| 3 | **Nhân viên bãi xe** (Attendant) | Trực cổng, ghi nhận xe vào/ra, thu tiền | `Attendant extends User` |
| 4 | **Quản lý bãi xe** (Admin) | Cấu hình bãi, tài khoản, theo dõi doanh thu; có mọi quyền của nhân viên | `Admin extends User` |
| 5 | **Cảm biến / Gateway** (thiết bị) | Gửi trạng thái có xe / trống của từng chỗ, xác thực bằng khóa thiết bị | *(gọi `/api/iot/...`; bản demo dùng `SensorGatewaySimulator`)* |

### Sơ đồ Use Case tổng quát

```mermaid
flowchart LR
    Guest["👤 Khách vãng lai"]
    Cus["👤 Khách hàng"]
    Att["👤 Nhân viên bãi xe"]
    Adm["👤 Quản lý bãi xe"]

    subgraph SmartParking
        U1([Xem chỗ trống & sơ đồ bãi])
        U2([Xem bảng giá])
        U3([Đăng ký tài khoản])
        U4([Đăng nhập / đổi mật khẩu])
        U5([Quản lý xe của tôi])
        U6([Mua / gia hạn / hủy vé tháng])
        U7([Xem lịch sử gửi xe])
        U8([Ghi nhận xe vào])
        U9([Ghi nhận xe ra & thu phí])
        U10([Xem xe trong bãi])
        U11([Xác nhận thanh toán vé tháng])
        U12([Quản lý chỗ đỗ])
        U13([Quản lý tài khoản])
        U14([Thống kê doanh thu])
        U17([Báo trạng thái chỗ đỗ])
        U18([Theo dõi cảm biến & xử lý cảnh báo])
    end
    Dev["📡 Cảm biến / Gateway"]
    Dev --- U17
    Att --- U18

    Guest --- U1
    Guest --- U2
    Guest --- U3
    Cus --- U1
    Cus --- U4
    Cus --- U5
    Cus --- U6
    Cus --- U7
    Att --- U4
    Att --- U8
    Att --- U9
    Att --- U10
    Att --- U11
    Adm --- U12
    Adm --- U13
    Adm --- U14
    Adm -. kế thừa quyền .-> Att
    U8 -. include .-> U15([Gợi ý chỗ theo cảm biến & nhận diện vé tháng])
    U9 -. include .-> U16([Tính phí theo loại xe])
```

---

## 3. CHỨC NĂNG CỦA TỪNG ACTOR

### 3.1. Khách vãng lai
| Mã | Chức năng | Mô tả |
|---|---|---|
| G01 | Xem chỗ trống | Số chỗ trống / tổng theo từng loại xe, số chỗ bảo trì. |
| G02 | Xem sơ đồ bãi | Sơ đồ từng khu cập nhật trực tiếp từ cảm biến, mỗi ô là 1 chỗ: xanh = trống, đỏ = có xe, xám = bảo trì. |
| G03 | Xem bảng giá | Giá theo lượt/giờ và giá vé tháng — sinh tự động từ chính các lớp `Vehicle`. |
| G04 | Đăng ký tài khoản | Tạo tài khoản Khách hàng (kiểm tra trùng tên, định dạng email/điện thoại, mật khẩu ≥ 6 ký tự). |

### 3.2. Khách hàng
| Mã | Chức năng | Mô tả |
|---|---|---|
| C01 | Đăng nhập / đổi mật khẩu | Phiên đăng nhập bằng cookie HttpOnly. |
| C02 | Quản lý xe của tôi | Thêm xe (loại, biển số/mã tem, hãng, màu), xóa xe theo BR10. |
| C03 | Mua vé tháng | Chọn xe => tạo vé *Chờ thanh toán*, giá theo loại xe (BR06). |
| C04 | Gia hạn vé tháng | Vé mới nối tiếp vé cũ (BR08). |
| C05 | Hủy vé chờ thanh toán | Chỉ hủy được vé của chính mình, đang *Chờ thanh toán*. |
| C06 | Xem vé tháng | Trạng thái (Đang hiệu lực / Hết hạn / Chờ thanh toán…), **số ngày còn lại**, cảnh báo sắp hết hạn. |
| C07 | Lịch sử gửi xe | Các lượt vào/ra của xe mình: thời gian, chỗ đỗ, phí (hoặc "Vé tháng"). |

### 3.3. Nhân viên bãi xe
| Mã | Chức năng | Mô tả |
|---|---|---|
| A01 | Ghi nhận xe vào | Chọn loại xe, nhập biển số; kiểm tra BR01–BR03 và sức chứa (BR01a); tự nhận diện vé tháng (BR09); in **mã vé** kèm khu và chỗ gợi ý. Chạy trong transaction. |
| A02 | Ghi nhận xe ra | Tra mã vé hoặc biển số (gõ có/không dấu chấm, gạch đều được) => hiển thị thời gian gửi và **phí phải thu** => xác nhận: chốt phí. Chỗ đỗ tự về "trống" khi cảm biến báo xe đã rời đi. |
| S01 | Theo dõi cảm biến | Lưới cảm biến từng chỗ: giá trị đo, thời điểm nhận tín hiệu cuối, cảm biến mất tín hiệu. Màn giả lập: bấm một ô để giả lập xe vào/rời chỗ hoặc ngắt/khôi phục tín hiệu. |
| S02 | Xử lý cảnh báo | Danh sách cảnh báo đang mở (xe ở chỗ bảo trì, xe không vé, mất tín hiệu) và cảnh báo đã xử lý; nhân viên bấm "Đã xử lý". Menu có số cảnh báo chờ xử lý. |
| A03 | Xem xe trong bãi | Danh sách xe đang gửi, thời gian gửi, phí tạm tính; danh sách xe đã ra hôm nay và tổng tiền đã thu. |
| A04 | Xác nhận thanh toán vé tháng | Vé *Chờ thanh toán* => *Đã thanh toán* (có hiệu lực); hoặc từ chối kèm lý do. |

### 3.4. Quản lý bãi xe
| Mã | Chức năng | Mô tả |
|---|---|---|
| M01 | Toàn bộ chức năng nhân viên | A01 – A04, S01 – S02 |
| M02 | Quản lý chỗ đỗ | Thêm chỗ (khu, mã, loại xe), bật/tắt bảo trì, xóa chỗ theo BR11. |
| M03 | Quản lý tài khoản | Tạo tài khoản nhân viên/quản lý/khách hàng, khóa/mở khóa, đặt lại mật khẩu. |
| M04 | Thống kê doanh thu | Doanh thu hôm nay, tháng này; biểu đồ 7 ngày (vé lượt + vé tháng); doanh thu theo loại xe; tỷ lệ lấp đầy theo khu; số vé tháng hiệu lực / chờ thanh toán. |

### 3.5. Ma trận phân quyền (RBAC)

| Quyền (`Permission`) | Khách vãng lai | Khách hàng | Nhân viên | Quản lý |
|---|:-:|:-:|:-:|:-:|
| Xem chỗ trống, bảng giá *(công khai)* | ✔ | ✔ | ✔ | ✔ |
| MANAGE_OWN_VEHICLES | | ✔ | | |
| REQUEST_PASS | | ✔ | | |
| OPERATE_GATE | | | ✔ | ✔ |
| PROCESS_PASSES | | | ✔ | ✔ |
| VIEW_SESSIONS | | | ✔ | ✔ |
| MONITOR_SENSORS | | | ✔ | ✔ |
| MANAGE_SLOTS | | | | ✔ |
| MANAGE_USERS | | | | ✔ |
| VIEW_REPORTS | | | | ✔ |

Thiết bị cảm biến không đăng nhập bằng tài khoản mà gửi header `X-Device-Key` (khóa cấu hình bằng biến môi trường `SENSOR_KEY`).

Quyền được kiểm tra ở **backend** cho từng API, không chỉ ẩn nút trên giao diện. Ngoài ra Service còn kiểm tra **kiểu đối tượng** (`user instanceof Customer`) và **quyền sở hữu** (khách chỉ thao tác trên xe/vé của mình).

---

## 4. DẠNG SẢN PHẨM

**Web Application** (Client – Server):
- Chạy trên trình duyệt, không cần cài đặt phía người dùng; **responsive**, dùng được trên điện thoại (nhân viên có thể cầm điện thoại/tablet ở cổng).
- Dạng **SPA** (Single Page Application): 1 trang HTML, chuyển màn hình bằng JavaScript, dữ liệu qua **REST API** (JSON).
- Chạy **trên máy cá nhân** (localhost) hoặc **trên cloud miễn phí** (Render.com) bằng Docker.

---

## 5. CÔNG NGHỆ

### 5.1. Kiến trúc tổng thể

```mermaid
flowchart TB
    subgraph Client["Trình duyệt (Frontend)"]
        UI["index.html + style.css + app.js<br/>SPA - JavaScript ES6"]
    end
    IOT["Cảm biến / Gateway<br/>(X-Device-Key)"]
    subgraph Server["Máy chủ Java 21 (Backend)"]
        HTTP["HttpApp + Router<br/>(JDK HttpServer)"]
        SIM["SensorGatewaySimulator<br/>luồng nền 60 giây"]
        C["Controller<br/>Auth, Parking, Pass, Vehicle, Slot, User, Report, Sensor"]
        S["Service<br/>nghiệp vụ + transaction"]
        R["Repository<br/>JDBC + PreparedStatement"]
        M["Domain Model<br/>Vehicle, ParkingSlot, ParkingSession, MonthlyPass, User"]
        P["Pricing<br/>PricingPolicy (Strategy)"]
    end
    DB[("SQLite<br/>smartparking.db")]

    UI -- "HTTP/JSON (fetch)" --> HTTP --> C --> S --> R --> DB
    IOT -- "POST /api/iot/sensors/{code}" --> HTTP
    SIM -- "heartbeat + quét cảnh báo" --> S
    S -.-> M
    M -.-> P
```

### 5.2. Frontend
| Thành phần | Công nghệ | Ghi chú |
|---|---|---|
| Cấu trúc | HTML5 | `web/index.html` |
| Giao diện | CSS3 thuần (Flexbox, Grid, Media Query) | `web/style.css`: sơ đồ bãi, vé xe, biểu đồ cột |
| Xử lý | JavaScript ES6+ thuần (fetch, async/await, event delegation) | `web/app.js`, không framework |

### 5.3. Backend
| Thành phần | Công nghệ | Lý do chọn |
|---|---|---|
| Ngôn ngữ | **Java 21** (record, switch expression, pattern matching) | Ngôn ngữ chuẩn của môn OOP |
| Web server | `com.sun.net.httpserver` có sẵn trong JDK | Không dùng Spring để **mọi lớp đều tự viết và giải thích được**; khởi động < 2 giây, RAM ~60MB => chạy mượt cả trên máy yếu lẫn gói cloud miễn phí |
| Truy cập dữ liệu | JDBC + `sqlite-jdbc` | Thư viện ngoài duy nhất |
| Bảo mật | `javax.crypto` PBKDF2, `SecureRandom`, `MessageDigest.isEqual` (so khóa thiết bị) | Có sẵn trong JDK |
| Tác vụ nền | `ScheduledExecutorService` (bộ giả lập gateway, quét cảnh báo) | Có sẵn trong JDK |
| Triển khai | `run.bat` / `run.sh`, Dockerfile, Render.com | |

### 5.4. Danh sách API
| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| GET | `/api/slots` | công khai | Tình trạng + sơ đồ chỗ đỗ |
| GET | `/api/pricing` | công khai | Bảng giá |
| POST | `/api/auth/login`, `/logout`, `/register`, `/password`; GET `/api/auth/me` | — | Xác thực |
| GET / POST / DELETE | `/api/vehicles/my`, `/api/vehicles`, `/api/vehicles/{id}` | MANAGE_OWN_VEHICLES | Xe của tôi |
| GET / POST | `/api/passes/my`, `/api/passes`, `/api/passes/{id}/cancel` | REQUEST_PASS | Vé tháng của tôi |
| GET | `/api/sessions/my` | REQUEST_PASS | Lịch sử gửi xe |
| POST | `/api/sessions/check-in` | OPERATE_GATE | Xe vào |
| GET | `/api/sessions/lookup?q=` | OPERATE_GATE | Tra vé / biển số, phí tạm tính |
| POST | `/api/sessions/{id}/check-out` | OPERATE_GATE | Xe ra |
| GET | `/api/sessions/parked`, `/api/sessions/today` | VIEW_SESSIONS | Xe trong bãi / đã ra hôm nay |
| GET / POST | `/api/passes?status=`, `/api/passes/{id}/confirm`, `/reject` | PROCESS_PASSES | Duyệt vé tháng |
| POST / DELETE | `/api/slots`, `/api/slots/{id}/maintenance`, `/api/slots/{id}` | MANAGE_SLOTS | Quản lý chỗ đỗ |
| GET / POST | `/api/users`, `/api/users/{id}/toggle-active`, `/reset-password` | MANAGE_USERS | Tài khoản |
| GET | `/api/reports/summary` | VIEW_REPORTS | Thống kê |
| POST | `/api/iot/sensors/{code}` (occupied=1/0) | khóa thiết bị `X-Device-Key` | Cảm biến gửi giá trị đo / heartbeat |
| GET | `/api/sensors` | MONITOR_SENSORS | Danh sách cảm biến, tín hiệu |
| POST | `/api/sensors/{code}/simulate`, `/api/sensors/{code}/signal` | MONITOR_SENSORS | Giả lập xe vào/rời chỗ, ngắt/khôi phục tín hiệu (khi bật bộ giả lập) |
| GET / POST | `/api/alerts`, `/api/alerts/count`, `/api/alerts/{id}/resolve` | MONITOR_SENSORS | Cảnh báo |

Phản hồi thống nhất: `{"ok": true, "data": ...}` hoặc `{"ok": false, "error": "..."}` với mã HTTP 400 / 401 / 403 / 404 / 500.

---

## 6. CƠ SỞ DỮ LIỆU

### 6.1. Hệ quản trị
- **SQLite** – CSDL quan hệ dạng file (`data/smartparking.db`), không cần cài server.
- Script: `db/schema.sql`; chuyển sang MySQL/PostgreSQL chỉ cần đổi kiểu tự tăng và kiểu ngày giờ.
- Có **khóa ngoại, CHECK, UNIQUE, 12 chỉ mục**; xe vào/ra và dữ liệu cảm biến chạy trong **transaction IMMEDIATE** (2 cổng cùng lúc không vượt sức chứa).
- CSDL tạo từ phiên bản trước được **tự nâng cấp** khi khởi động (thêm cột cảm biến, chuyển chỗ đang có xe sang "cảm biến báo có xe").
- Lần chạy đầu tự tạo bảng và nạp dữ liệu mẫu (`DataSeeder`): 4 tài khoản, 38 chỗ đỗ, 3 vé tháng, 6 xe đang gửi, lịch sử 7 ngày.

### 6.2. Sơ đồ thực thể – liên kết (ERD)

```mermaid
erDiagram
    USERS ||--o{ VEHICLES : "sở hữu"
    USERS ||--o{ MONTHLY_PASSES : "đăng ký"
    VEHICLES ||--o{ MONTHLY_PASSES : "áp dụng cho"
    PARKING_SLOTS ||--o{ PARKING_SESSIONS : "chứa xe"
    MONTHLY_PASSES |o--o{ PARKING_SESSIONS : "miễn phí lượt"
    USERS ||--o{ PARKING_SESSIONS : "nhân viên xử lý"
    PARKING_SLOTS |o--o{ SENSOR_ALERTS : "phát sinh"
    USERS |o--o{ SENSOR_ALERTS : "xử lý"

    USERS {
        INTEGER id PK
        TEXT username UK
        TEXT password_hash
        TEXT full_name
        TEXT email
        TEXT phone
        TEXT role "ADMIN | ATTENDANT | CUSTOMER"
        INTEGER active
        TEXT created_at
    }
    VEHICLES {
        INTEGER id PK
        INTEGER owner_id FK
        TEXT plate UK
        TEXT vehicle_type "BICYCLE | MOTORBIKE | CAR"
        TEXT brand
        TEXT color
        TEXT created_at
    }
    PARKING_SLOTS {
        INTEGER id PK
        TEXT code UK
        TEXT zone
        TEXT vehicle_type
        TEXT status "AVAILABLE | OCCUPIED | MAINTENANCE"
        INTEGER sensor_occupied
        TEXT sensor_seen_at
    }
    SENSOR_ALERTS {
        INTEGER id PK
        TEXT alert_type "MAINTENANCE_OCCUPIED | SENSOR_OFFLINE | UNTICKETED_VEHICLE"
        INTEGER slot_id FK
        TEXT vehicle_type
        TEXT message
        TEXT created_at
        TEXT resolved_at
        INTEGER resolved_by FK
    }
    MONTHLY_PASSES {
        INTEGER id PK
        INTEGER customer_id FK
        INTEGER vehicle_id FK
        TEXT plate
        TEXT vehicle_type
        TEXT start_date
        TEXT end_date
        INTEGER price
        TEXT status "PENDING | ACTIVE | REJECTED | CANCELLED"
        TEXT requested_at
        INTEGER confirmed_by FK
        TEXT paid_at
        TEXT note
    }
    PARKING_SESSIONS {
        INTEGER id PK
        TEXT ticket_code UK
        TEXT plate
        TEXT vehicle_type
        INTEGER slot_id FK
        INTEGER pass_id FK
        TEXT check_in_time
        TEXT check_out_time
        INTEGER fee
        TEXT status "PARKED | COMPLETED"
        INTEGER check_in_by FK
        INTEGER check_out_by FK
    }
```

### 6.3. Từ điển dữ liệu (các bảng chính)

**`users`** – *Single Table Inheritance*: 1 bảng lưu cả 3 lớp con `Admin`, `Attendant`, `Customer`, phân biệt bằng cột `role`; khi đọc, `UserFactory` tạo đúng lớp con.

**`vehicles`** – cũng là *Single Table Inheritance* cho `Bicycle`, `Motorbike`, `Car` (cột `vehicle_type`, đọc ra bằng `VehicleFactory`).

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| plate | TEXT | UNIQUE, NOT NULL | Biển số đã chuẩn hóa (vd `59X123456`) hoặc mã tem xe đạp |
| owner_id | INTEGER | FK => users.id | Khách hàng sở hữu |

**`parking_slots`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| code | TEXT | UNIQUE | Mã chỗ (A-01) |
| zone | TEXT | NOT NULL | Khu (A, B, C) |
| vehicle_type | TEXT | CHECK | Loại xe được đỗ |
| status | TEXT | CHECK | Trống / có xe (theo cảm biến) / bảo trì |
| sensor_occupied | INTEGER (0/1) | NOT NULL | Giá trị đo gần nhất của cảm biến (giữ cả khi chỗ đang bảo trì) |
| sensor_seen_at | TEXT (ISO-8601) | | Lần cuối nhận tín hiệu; quá 3 phút => mất tín hiệu |

**`sensor_alerts`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| alert_type | TEXT | CHECK | Xe ở chỗ bảo trì / cảm biến mất tín hiệu / xe không vé |
| slot_id | INTEGER | FK, cho phép NULL | Chỗ liên quan (cảnh báo theo khu thì NULL) |
| vehicle_type | TEXT | CHECK, cho phép NULL | Khu liên quan với cảnh báo xe không vé |
| message | TEXT | NOT NULL | Nội dung hướng dẫn xử lý |
| resolved_at, resolved_by | | FK => users.id | Thời điểm và nhân viên xử lý; NULL = đang mở |

**`monthly_passes`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| plate, vehicle_type | TEXT | NOT NULL | Lưu lại tại thời điểm mua (để tra cứu nhanh khi xe vào) |
| start_date, end_date | TEXT (yyyy-MM-dd) | CHECK end ≥ start | Thời hạn hiệu lực |
| price | INTEGER | ≥ 0 | Giá vé tại thời điểm mua |
| status | TEXT | CHECK | Trạng thái |
| confirmed_by, paid_at | | FK => users.id | Nhân viên xác nhận, thời điểm thu tiền |

**`parking_sessions`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| ticket_code | TEXT | UNIQUE | Mã vé in cho khách (T + 6 số) |
| slot_id | INTEGER | FK => parking_slots.id | Chỗ **gợi ý** in trên vé (khách có thể đỗ chỗ khác cùng khu) |
| pass_id | INTEGER | FK, cho phép NULL | Có giá trị nếu xe dùng vé tháng |
| check_in_time / check_out_time | TEXT (ISO-8601) | | Giờ vào / ra |
| fee | INTEGER | ≥ 0 | Phí đã thu |
| check_in_by / check_out_by | INTEGER | FK => users.id | Nhân viên xử lý |

---

## 7. THIẾT KẾ HƯỚNG ĐỐI TƯỢNG

### 7.1. Cấu trúc mã nguồn

```
src/main/java/com/smartparking/
├── App.java                 # Khởi động, lắp ráp các đối tượng (Composition Root)
├── model/      BaseEntity, Jsonable
│               User <= Admin, Attendant, Customer · UserFactory · Role · Permission
│               Vehicle <= Bicycle, MotorVehicle <= Motorbike, Car · VehicleFactory · VehicleType
│               ParkingSlot, SlotStatus · ParkingSession, SessionStatus · MonthlyPass, PassStatus
│               SensorAlert, AlertType
├── pricing/    PricingPolicy <= AbstractPricingPolicy <= PerTurnPricing, BlockHourlyPricing
├── repository/ Repository<T> <= AbstractRepository<T> <= User/Vehicle/Slot/Pass/Session/AlertRepository
├── service/    AuthService, UserService, VehicleService, PassService, ParkingService, SlotService, ReportService,
│               SensorService, AlertService
├── iot/        SensorGatewaySimulator (luồng nền giả lập gateway cảm biến)
├── controller/ BaseController <= Auth/Parking/Pass/Vehicle/Slot/User/Report/SensorController
├── config/     Database (Singleton), DataSeeder
├── security/   PasswordHasher, SessionManager
├── exception/  AppException <= Validation/NotFound/Unauthorized/Forbidden/DataAccessException
├── util/       Validator, Money
└── web/        HttpApp, Router, Request, Json
```

### 7.2. Sơ đồ lớp – Phương tiện và chính sách giá (trọng tâm đa hình)

```mermaid
classDiagram
    class Vehicle {
        <<abstract>>
        -Long ownerId
        -String plate
        -String brand
        -String color
        +getType()* VehicleType
        +getPricingPolicy()* PricingPolicy
        +getMonthlyPassPrice()* long
        +normalizePlate(raw)* String
        +calculateFee(in, out) long
    }
    class MotorVehicle {
        <<abstract>>
        +normalizePlate(raw) String
    }
    class Bicycle {
        +getType() BICYCLE
        +getMonthlyPassPrice() 50000
        +normalizePlate(raw) String
    }
    class Motorbike {
        +getType() MOTORBIKE
        +getMonthlyPassPrice() 120000
    }
    class Car {
        +getType() CAR
        +getMonthlyPassPrice() 1500000
    }
    class VehicleFactory {
        +create(VehicleType)$ Vehicle
    }
    class PricingPolicy {
        <<interface>>
        +calculate(in, out) long
        +describe() String
    }
    class AbstractPricingPolicy {
        <<abstract>>
        +calculate(in, out) long
        #compute(in, minutes)* long
        #isDayTime(time)$ boolean
    }
    class PerTurnPricing {
        -long dayRate
        -long nightRate
        #compute(in, minutes) long
    }
    class BlockHourlyPricing {
        -int firstBlockHours
        -long firstBlockPrice
        -long extraHourPrice
        -long dailyCap
        #compute(in, minutes) long
    }

    BaseEntity <|-- Vehicle
    Vehicle <|-- Bicycle
    Vehicle <|-- MotorVehicle
    MotorVehicle <|-- Motorbike
    MotorVehicle <|-- Car
    VehicleFactory ..> Vehicle : tạo
    Vehicle --> PricingPolicy : sử dụng
    PricingPolicy <|.. AbstractPricingPolicy
    AbstractPricingPolicy <|-- PerTurnPricing
    AbstractPricingPolicy <|-- BlockHourlyPricing
    Bicycle ..> PerTurnPricing : 2.000/4.000
    Motorbike ..> PerTurnPricing : 5.000/10.000
    Car ..> BlockHourlyPricing : 2h 30.000 + 10.000/h
```

### 7.3. Sơ đồ lớp – Người dùng, chỗ đỗ, lượt gửi, vé tháng

```mermaid
classDiagram
    class Jsonable {
        <<interface>>
        +toMap() Map
    }
    class BaseEntity {
        <<abstract>>
        #Long id
        +isNew() boolean
    }
    class User {
        <<abstract>>
        -String username
        -String passwordHash
        -boolean active
        +getRole()* Role
        +getHomeView()* String
        +hasPermission(Permission) boolean
    }
    class Admin
    class Attendant
    class Customer {
        +MAX_VEHICLES$ int
        +canAddVehicle(long) boolean
    }
    class ParkingSlot {
        -String code
        -String zone
        -VehicleType vehicleType
        -SlotStatus status
        -boolean sensorOccupied
        -LocalDateTime sensorSeenAt
        +accepts(VehicleType) boolean
        +applySensorReading(occupied, at) boolean
        +isSensorOffline(now, timeout) boolean
        +toggleMaintenance()
    }
    class SensorAlert {
        -AlertType type
        -String message
        -LocalDateTime resolvedAt
        +raise(type, slot, vehicleType, msg, now)$ SensorAlert
        +resolve(staffId, now)
    }
    class ParkingSession {
        -String ticketCode
        -String plate
        -LocalDateTime checkInTime
        -long fee
        -SessionStatus status
        +checkIn(...)$ ParkingSession
        +checkOut(staffId, now, fee)
        +previewFee(now) long
    }
    class MonthlyPass {
        -LocalDate startDate
        -LocalDate endDate
        -long price
        -PassStatus status
        +request(customerId, vehicle, start, now)$ MonthlyPass
        +confirmPayment(staffId, now)
        +reject(staffId, reason)
        +cancel()
        +isValidOn(date) boolean
    }
    Jsonable <|.. BaseEntity
    BaseEntity <|-- User
    BaseEntity <|-- ParkingSlot
    BaseEntity <|-- ParkingSession
    BaseEntity <|-- MonthlyPass
    BaseEntity <|-- SensorAlert
    SensorAlert "*" --> "0..1" ParkingSlot
    User <|-- Admin
    User <|-- Attendant
    User <|-- Customer
    Customer "1" --> "0..5" Vehicle : sở hữu
    MonthlyPass "*" --> "1" Vehicle
    ParkingSession "*" --> "1" ParkingSlot : chỗ gợi ý
    ParkingSession "*" --> "0..1" MonthlyPass
```

### 7.4. Sơ đồ lớp – Tầng truy cập dữ liệu

```mermaid
classDiagram
    class Repository~T~ {
        <<interface>>
        +findById(long) Optional~T~
        +findAll() List~T~
        +save(T) T
        +deleteById(long) boolean
        +count() long
    }
    class AbstractRepository~T~ {
        <<abstract>>
        #tableName()* String
        #mapRow(ResultSet)* T
        #insert(T)* T
        #update(T)* T
        #query(sql, params) List~T~
    }
    class Database {
        <<Singleton>>
        +getInstance()$ Database
        +withConnection(work) T
        +inTransaction(work) T
    }
    Repository <|.. AbstractRepository
    AbstractRepository <|-- UserRepository
    AbstractRepository <|-- VehicleRepository
    AbstractRepository <|-- SlotRepository
    AbstractRepository <|-- PassRepository
    AbstractRepository <|-- SessionRepository
    AbstractRepository <|-- AlertRepository
    AbstractRepository --> Database
```

### 7.5. Thể hiện 4 tính chất OOP

| Tính chất | Thể hiện trong đề tài | File minh họa |
|---|---|---|
| **Trừu tượng** | `Vehicle`, `MotorVehicle`, `User`, `AbstractPricingPolicy`, `AbstractRepository`, `BaseEntity` là lớp `abstract`; `PricingPolicy`, `Repository<T>`, `Jsonable` là `interface`. `ParkingService` chỉ gọi `vehicle.calculateFee()` mà không cần biết công thức. | `model/Vehicle.java`, `pricing/PricingPolicy.java` |
| **Đóng gói** | Thuộc tính `private`. `ParkingSlot.status` chỉ đổi qua `applySensorReading()` / `toggleMaintenance()` (chỗ bảo trì giữ nguyên trạng thái dù cảm biến báo có xe). `SensorAlert.resolve()` chặn xử lý 2 lần. `ParkingSession.checkOut()` chặn ra bãi 2 lần. `MonthlyPass` tự quản vòng đời (chỉ xác nhận được vé đang chờ). `passwordHash` không bao giờ xuất ra JSON. | `model/ParkingSlot.java`, `model/MonthlyPass.java` |
| **Kế thừa** | Cây 3 tầng `Vehicle => MotorVehicle => Motorbike/Car` (gom phần kiểm tra biển số dùng chung); `Admin/Attendant/Customer => User => BaseEntity`; 6 repository => `AbstractRepository`; 8 controller => `BaseController`; 5 exception => `AppException`. | `model/MotorVehicle.java` |
| **Đa hình** | Cùng lời gọi `vehicle.calculateFee(in, out)`: xe máy tính theo lượt ngày/đêm, ô tô tính theo giờ có trần. `normalizePlate()`: xe máy/ô tô bắt buộc biển số theo regex, xe đạp cho để trống. `getMonthlyPassPrice()` khác nhau theo lớp. `controllers.forEach(c -> c.registerRoutes(router))`. Bảng giá trên web sinh ra bằng cách lặp qua các lớp xe và gọi `describe()`. | `service/ParkingService.java`, `service/SlotService.java` |

**Ví dụ minh họa đa hình (đưa vào slide):**
```java
Vehicle v = VehicleFactory.create(session.getVehicleType()); // Motorbike hay Car, không cần biết
long fee = v.calculateFee(checkIn, checkOut);                 // mỗi lớp tính một kiểu
// Thêm "Xe điện" chỉ cần: class ElectricCar extends MotorVehicle {...} + 1 dòng trong VehicleFactory
// => KHÔNG phải sửa ParkingService (nguyên tắc Open/Closed)
```

### 7.6. Mẫu thiết kế đã áp dụng

| Mẫu | Ở đâu | Lợi ích |
|---|---|---|
| **Strategy** | `PricingPolicy` + `PerTurnPricing`, `BlockHourlyPricing` | Đổi/thêm cách tính phí không sửa lớp xe hay Service |
| **Template Method** | `AbstractPricingPolicy.calculate()` (final) gọi `compute()`; `AbstractRepository` | Phần kiểm tra/quy đổi viết 1 lần, lớp con chỉ viết phần khác |
| **Factory Method** | `VehicleFactory`, `UserFactory`, `ParkingSession.checkIn()`, `MonthlyPass.request()`, `SensorAlert.raise()` | Ẩn việc chọn lớp con cụ thể; tên phương thức rõ nghĩa hơn constructor |
| **Singleton** | `Database` | Một cấu hình kết nối dùng chung |
| **Repository** | `repository/*` | Tách nghiệp vụ khỏi SQL; đổi CSDL không sửa Service |
| **Layered / MVC** | Controller => Service => Repository => Model | Mỗi tầng một trách nhiệm (SRP) |
| **Dependency Injection** (thủ công) | `App.main` truyền phụ thuộc qua constructor; `Clock` tiêm vào Service | Dễ kiểm thử với giờ giả lập (vd test phí ban đêm) |

### 7.7. Sơ đồ trạng thái

**Chỗ đỗ (`ParkingSlot`)**
```mermaid
stateDiagram-v2
    [*] --> AVAILABLE
    AVAILABLE --> OCCUPIED : cảm biến báo có xe
    OCCUPIED --> AVAILABLE : cảm biến báo trống
    AVAILABLE --> MAINTENANCE : toggleMaintenance()
    MAINTENANCE --> AVAILABLE : toggleMaintenance() (về trạng thái theo cảm biến)
    note right of OCCUPIED : Không được chuyển bảo trì khi đang có xe
    note right of MAINTENANCE : Cảm biến báo có xe => giữ bảo trì, sinh cảnh báo
```

**Vé tháng (`MonthlyPass`)**
```mermaid
stateDiagram-v2
    [*] --> PENDING : Khách đăng ký / gia hạn
    PENDING --> ACTIVE : Nhân viên xác nhận đã thu tiền
    PENDING --> REJECTED : Nhân viên từ chối (ghi lý do)
    PENDING --> CANCELLED : Khách hủy
    ACTIVE --> ACTIVE : Hết hạn khi ngày hiện tại > end_date (hiển thị "Hết hạn")
```

### 7.8. Sơ đồ tuần tự – Xe ra bãi và tính phí

```mermaid
sequenceDiagram
    actor NV as Nhân viên
    participant C as ParkingController
    participant S as ParkingService
    participant PS as ParkingSession
    participant V as Car
    participant P as PricingPolicy
    participant DB as CSDL

    NV->>C: Xác nhận cho xe ra (check-out)
    C->>C: kiểm tra quyền OPERATE_GATE
    C->>S: checkOut(staff, id)
    S->>DB: BEGIN, tìm lượt gửi
    S->>PS: previewFee(now)
    PS->>V: calculateFee(in, now)
    V->>P: calculate(in, now)
    P-->>S: 70.000đ
    S->>PS: checkOut(staffId, now, fee)
    S->>DB: lưu session, COMMIT
    S-->>NV: Xe đã ra, thu 70.000đ
    Note over DB: Chỗ đỗ tự về "trống" khi cảm biến báo xe đã rời đi
```

### 7.9. Sơ đồ tuần tự – Cảm biến báo trạng thái và cảnh báo

```mermaid
sequenceDiagram
    participant G as Cảm biến / Gateway
    participant C as SensorController
    participant SS as SensorService
    participant SL as ParkingSlot
    participant AS as AlertService
    participant DB as CSDL

    G->>C: POST /api/iot/sensors/A-20 (X-Device-Key, occupied=1)
    C->>C: so khóa thiết bị (MessageDigest.isEqual)
    C->>SS: report("A-20", true)
    SS->>DB: BEGIN IMMEDIATE, tìm chỗ
    SS->>SL: applySensorReading(true, now)
    SL-->>SS: chỗ đang bảo trì => giữ MAINTENANCE
    SS->>AS: onReading(slot)
    AS->>DB: chưa có cảnh báo mở => thêm "Xe đỗ vào chỗ bảo trì"
    SS->>DB: lưu slot, COMMIT
    C-->>G: 200 OK
    Note over AS: Mỗi 60 giây luồng nền quét: mất tín hiệu > 3 phút,<br/>số chỗ có xe > số vé đang gửi
```

---

## 8. BẢO MẬT

| Nguy cơ | Biện pháp |
|---|---|
| Lộ mật khẩu khi CSDL bị lấy | Băm **PBKDF2-HMAC-SHA256** 100.000 vòng + salt ngẫu nhiên; so sánh thời gian hằng |
| Đánh cắp phiên | Token 256-bit `SecureRandom`; cookie **HttpOnly, SameSite=Strict**, tự bật **Secure** sau HTTPS; hết hạn 8 giờ |
| Truy cập trái phép | **RBAC** kiểm tra ở backend từng API; kiểm tra quyền sở hữu xe/vé |
| SQL Injection | 100% truy vấn dùng **PreparedStatement** |
| XSS | Frontend escape mọi dữ liệu; JSON escape `<` `>`; **Content-Security-Policy** chặn script inline |
| Clickjacking, MIME sniffing | `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff` |
| Path Traversal | Chuẩn hóa đường dẫn file tĩnh, chỉ phục vụ trong thư mục `web/` |
| Vượt sức chứa khi 2 cổng cùng lúc | Transaction `IMMEDIATE`: đếm vé đang gửi và chỗ cảm biến báo trống trong cùng giao dịch |
| Thiết bị giả gửi dữ liệu cảm biến | Khóa thiết bị `X-Device-Key` (biến môi trường `SENSOR_KEY`), so sánh thời gian hằng; máy chủ in cảnh báo nếu còn dùng khóa mặc định |
| Gian lận phí | Phí tính ở **server** theo giờ hệ thống, nhân viên không sửa được; lưu nhân viên xử lý mỗi lượt |

---

## 9. CÀI ĐẶT, CHẠY THỬ, TRIỂN KHAI

Chi tiết trong `README.md`. Tóm tắt:
- **Máy cá nhân (Windows):** cài JDK 21+ => nhấp đúp `run.bat` => mở http://localhost:8080
- **Cloud miễn phí:** đưa thư mục lên GitHub => Render.com => *New Web Service* => Runtime **Docker** => Plan **Free**.
- **Cảm biến:** `SENSOR_KEY` = khóa thiết bị (mặc định `demo-sensor-key`, chỉ dùng để demo); `SENSOR_SIMULATOR=false` để tắt bộ giả lập khi nối cảm biến thật.

**Tài khoản demo**

| Tên đăng nhập | Mật khẩu | Vai trò / dữ liệu sẵn có |
|---|---|---|
| admin | admin123 | Quản lý bãi xe |
| nhanvien | nhanvien123 | Nhân viên bãi xe |
| khachhang | khachhang123 | Khách hàng: xe máy 59X1-234.56 có vé tháng (đang gửi trong bãi), ô tô 51F-678.90 có vé chờ thanh toán |
| khachhang2 | khachhang2 | Khách hàng: vé tháng xe máy sắp hết hạn (còn 3 ngày) |

Xe đang trong bãi sẵn: ô tô `51G-123.45` gửi 5 giờ 10 phút (phí 70.000đ), ô tô `30A-998.87` gửi 26 giờ (minh họa mức trần), 3 xe máy, 1 xe đạp.

---

## 10. KỊCH BẢN DEMO KHI THUYẾT TRÌNH (~10 phút)

| Bước | Thao tác | Điểm cần nhấn mạnh |
|---|---|---|
| 1 | Mở trang chủ khi chưa đăng nhập: **Chỗ trống**, **Bảng giá** | Actor Khách vãng lai; bảng giá sinh tự động từ các lớp `Vehicle` (đa hình) |
| 2 | Đăng nhập **nhanvien** => Cổng vào/ra => Xe vào: chọn Ô tô, nhập `51A-111.22` | Vé in khu B + chỗ gợi ý; sơ đồ chưa đổi vì xe chưa đỗ |
| 3 | Nhập lại cùng biển số | Bị chặn: xe đang trong bãi (BR03) |
| 4 | Màn **Cảm biến**: bấm B-07 => "Có xe" (khách đỗ khác chỗ gợi ý); bấm A-20 (bảo trì) => "Có xe" | Sơ đồ cập nhật theo cảm biến; menu Cảnh báo hiện số |
| 4a | Màn **Cảnh báo** => xem "Xe đỗ vào chỗ bảo trì", "Xe không có vé" => bấm Đã xử lý | `AlertService`, `SensorAlert.resolve()` |
| 5 | Xe vào: Xe máy `59X1-234.56` sau khi cho xe này ra | Nhận diện **vé tháng** => miễn phí (BR09) |
| 6 | Xe ra: tra `51G12345` => 70.000đ; tra `30A99887` => 230.000đ | Cùng 1 lời gọi `calculateFee()` nhưng ô tô tính theo giờ có trần; so sánh với xe máy theo lượt |
| 7 | Duyệt vé tháng => xác nhận vé ô tô của khachhang | Vòng đời `MonthlyPass` PENDING => ACTIVE |
| 8 | Đăng nhập **khachhang** => Xe của tôi => Gia hạn | Vé mới nối tiếp ngày hết hạn (BR08); bấm lần 2 bị chặn |
| 9 | Đăng nhập **admin** => Doanh thu, Chỗ đỗ (bật bảo trì 1 chỗ) | Thống kê; RBAC; Admin kế thừa quyền nhân viên |
| 10 | Mở code: `Vehicle` => `MotorVehicle` => `Car`; `AbstractPricingPolicy`; `ParkingService.checkOut()` | Chỉ ra 4 tính chất OOP + Strategy/Template Method |

**Mẹo:** muốn demo lại từ đầu, dừng chương trình, xóa file `data/smartparking.db` rồi chạy lại.

---

## 11. HẠN CHẾ VÀ HƯỚNG PHÁT TRIỂN

**Hạn chế**
- Biển số do nhân viên nhập tay; chưa kết nối camera / barrie.
- Cảm biến chỉ biết chỗ có xe hay không, không biết xe nào (không đối chiếu được vé với từng chỗ); bản demo dùng bộ giả lập thay phần cứng.
- Phiên đăng nhập lưu trong bộ nhớ: khởi động lại server phải đăng nhập lại.
- Bảng giá cấu hình trong code (đổi giá cần sửa lớp và chạy lại).
- Trên Render gói Free, ổ đĩa không lưu lâu dài: mỗi lần khởi động lại dữ liệu trở về dữ liệu mẫu; server "ngủ" sau 15 phút không có truy cập.

**Hướng phát triển**
1. **Nhận diện biển số tự động** (ANPR) từ camera cổng, mở barrie tự động.
2. Nối **cảm biến thật** (siêu âm / từ trường) qua gateway MQTT; đẩy sơ đồ thời gian thực bằng WebSocket/SSE; đèn LED chỉ dẫn chỗ trống.
3. **Thanh toán online** vé tháng / vé lượt qua QR (VNPay, MoMo).
4. Lưu bảng giá trong CSDL để Quản lý tự chỉnh; giá theo giờ cao điểm, cuối tuần.
5. Chuyển sang Spring Boot + PostgreSQL khi mở rộng nhiều bãi; ứng dụng di động cho khách.
6. Viết **unit test JUnit** cho `PerTurnPricing`, `BlockHourlyPricing`, `ParkingService` (dễ nhờ `Clock` được tiêm vào).
