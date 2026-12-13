# SmartParking – Hệ thống quản lý bãi đỗ xe thông minh (đề tài tham khảo môn Lập trình hướng đối tượng)

Ứng dụng web quản lý bãi gửi xe:
- ghi nhận xe vào/ra; vé in khu và một chỗ gợi ý còn trống;
- **cảm biến tại từng chỗ đỗ** quyết định chỗ trống/có xe (khách không bắt buộc đỗ đúng chỗ gợi ý), kèm API cho thiết bị, màn hình giả lập cảm biến và **cảnh báo** (xe đỗ chỗ bảo trì, xe không vé, cảm biến mất tín hiệu);
- tự tính phí theo loại xe (xe đạp, xe máy, ô tô);
- vé tháng (đăng ký, gia hạn, xác nhận thanh toán);
- sơ đồ chỗ trống công khai, phân quyền 4 nhóm người dùng, thống kê doanh thu.

- **Báo cáo đầy đủ** (actors, chức năng, công nghệ, CSDL, sơ đồ lớp, ERD, kịch bản demo): [docs/BAO-CAO-DE-TAI.md](docs/BAO-CAO-DE-TAI.md)
- **Công nghệ:** Java 21 thuần (backend) · HTML/CSS/JavaScript (frontend) · SQLite (CSDL)

---

## 1. Chạy trên máy tính

### Yêu cầu
- **JDK 21 trở lên**. Kiểm tra bằng cách mở CMD, gõ `java -version` và `javac -version`.
  Nếu chưa có: tải *Eclipse Temurin 21* tại https://adoptium.net, khi cài tick "Set JAVA_HOME" và "Add to PATH".

### Windows
Nhấp đúp file **`run.bat`**, hoặc mở CMD tại thư mục dự án rồi chạy:

```bash
run.bat
```

### Linux / macOS

```bash
sh run.sh
```

Sau đó mở trình duyệt: **http://localhost:8080**

- Lần chạy đầu, `run.bat` / `run.sh` tự tải thư viện `lib/sqlite-jdbc-3.49.1.0.jar` từ Maven Central nếu chưa có (kho GitHub không chứa file .jar; bản ZIP nộp bài đã kèm sẵn), sau đó tự tạo file `data/smartparking.db` và nạp dữ liệu mẫu.
- **Làm lại dữ liệu mẫu:** dừng chương trình (Ctrl + C), xóa file `data/smartparking.db`, rồi chạy lại.
- **Đổi cổng:** đặt biến môi trường `PORT` (vd `set PORT=9090` trước khi chạy `run.bat`).
- **CSDL từ phiên bản trước** (chưa có cảm biến) được tự nâng cấp khi khởi động, không cần xóa.

### Biến môi trường

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `PORT` | `8080` | Cổng web |
| `DB_PATH` | `data/smartparking.db` | Đường dẫn file CSDL |
| `SENSOR_KEY` | `demo-sensor-key` | Khóa thiết bị cảm biến gửi trong header `X-Device-Key`. **Đổi khi triển khai thật** (máy chủ in cảnh báo nếu còn dùng khóa mặc định). |
| `SENSOR_SIMULATOR` | `true` | Bật bộ giả lập gateway (heartbeat mỗi 60 giây) và màn giả lập. Đặt `false` khi nối cảm biến thật. |

### Cảm biến chỗ đỗ

- Đăng nhập `nhanvien` hoặc `admin` => menu **Cảm biến**: bấm một ô để giả lập xe vào/rời chỗ hoặc ngắt tín hiệu; menu **Cảnh báo** để xem và đánh dấu đã xử lý.
- Thiết bị thật gửi trạng thái từng chỗ (mỗi khi thay đổi và định kỳ mỗi phút):

```bash
curl -X POST http://localhost:8080/api/iot/sensors/A-05 -H "X-Device-Key: demo-sensor-key" -d "occupied=1"
```

Cảm biến không gửi tín hiệu quá 3 phút sẽ bị đánh dấu mất tín hiệu và sinh cảnh báo.

Ứng dụng khởi động dưới 2 giây và dùng khoảng 60–100MB RAM nên chạy mượt cả trên máy cấu hình yếu.

### Mở bằng IDE (IntelliJ / Eclipse / NetBeans / VS Code)
1. Mở thư mục dự án, đánh dấu `src/main/java` là *Source Root*.
2. Thêm `lib/sqlite-jdbc-3.49.1.0.jar` vào *Libraries / Classpath* (nếu chưa có, chạy `run.bat` một lần hoặc tải tại https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar).
3. Chạy class `com.smartparking.App` với *Working directory* = thư mục dự án.

---

## 2. Tài khoản demo

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | `admin123` | Quản lý bãi xe |
| `nhanvien` | `nhanvien123` | Nhân viên bãi xe |
| `khachhang` | `khachhang123` | Khách hàng – có vé tháng xe máy, 1 vé ô tô chờ thanh toán |
| `khachhang2` | `khachhang2` | Khách hàng – vé tháng sắp hết hạn |

Trang đăng nhập có sẵn nút bấm để điền nhanh các tài khoản này.

---

## 3. Đưa lên cloud miễn phí (Render.com)

Dự án đã có sẵn `Dockerfile` và `render.yaml`.

1. Tạo tài khoản **GitHub**, sau đó tạo tài khoản **Render** (https://render.com, đăng nhập bằng GitHub).
2. Fork hoặc tải repository này lên GitHub của bạn. Không cần thư mục `out/` và `data/`.
3. Trên Render: **New => Web Service** => chọn repository vừa tạo.
4. *Runtime* = **Docker**, *Instance type* = **Free**; mục *Environment* thêm `SENSOR_KEY` = một chuỗi bí mật của bạn => **Deploy**.
5. Sau 3–5 phút, Render cấp địa chỉ dạng `https://smartparking-xxxx.onrender.com`.

Lưu ý với gói Free:
- Server tự "ngủ" sau 15 phút không có truy cập. Lần mở đầu tiên sau đó mất 30–60 giây để khởi động, nên **mở trước giờ thuyết trình vài phút**.
- Dữ liệu trở về dữ liệu mẫu mỗi lần server khởi động lại (tiện cho demo).
- Dockerfile đã giới hạn RAM cho Java (`MaxRAMPercentage=70`) để không bị dừng do vượt 512MB.

Nếu chỉ cần chia sẻ tạm từ máy cá nhân: chạy `run.bat` rồi dùng **Cloudflare Tunnel** hoặc **ngrok** để tạo link công khai.

---

## 4. Cấu trúc thư mục

```
OOP-SmartParking/
├── src/main/java/com/smartparking/   # Mã nguồn Java
│   ├── model/        # Vehicle, Motorbike, Car, Bicycle, User, ParkingSlot, ParkingSession, MonthlyPass, SensorAlert...
│   ├── pricing/      # PricingPolicy, PerTurnPricing, BlockHourlyPricing (Strategy + Template Method)
│   ├── repository/   # Truy cập CSDL (JDBC)
│   ├── service/      # Nghiệp vụ (gồm SensorService, AlertService)
│   ├── iot/          # SensorGatewaySimulator – giả lập gateway cảm biến
│   ├── controller/   # REST API (gồm SensorController cho thiết bị và màn Cảm biến/Cảnh báo)
│   ├── config/, security/, exception/, util/, web/
├── web/                              # Giao diện: index.html, style.css, app.js
├── db/schema.sql                     # Script tạo bảng
├── lib/sqlite-jdbc-*.jar             # Driver SQLite (thư viện ngoài duy nhất)
├── docs/BAO-CAO-DE-TAI.md            # Báo cáo đề tài
├── run.bat / run.sh                  # Biên dịch + chạy
├── Dockerfile, render.yaml           # Triển khai cloud
└── data/                             # (tự sinh) smartparking.db
```
