package com.smartparking.service;

import com.smartparking.config.Database;
import com.smartparking.exception.NotFoundException;
import com.smartparking.model.ParkingSlot;
import com.smartparking.repository.SlotRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Nhận dữ liệu từ cảm biến phát hiện xe gắn ở từng chỗ đỗ (chức năng S01-S02).
 * Cảm biến (hoặc bộ gateway gom nhiều cảm biến) gửi giá trị đo "có xe / trống" qua API thiết bị;
 * mỗi lần gửi cũng là tín hiệu "còn sống" (heartbeat) để phát hiện cảm biến mất kết nối.
 * Trạng thái chỗ đỗ trên sơ đồ, số chỗ trống công khai và chỗ gợi ý khi xe vào đều lấy từ dữ liệu này.
 */
public class SensorService {
    private final Database db;
    private final SlotRepository slotRepository;
    private final AlertService alertService;
    private final Clock clock;

    /**
     * @param db             đối tượng CSDL (để mở transaction)
     * @param slotRepository truy cập chỗ đỗ
     * @param alertService   kiểm tra bất thường sau mỗi lần đo
     * @param clock          đồng hồ
     */
    public SensorService(Database db, SlotRepository slotRepository, AlertService alertService, Clock clock) {
        this.db = db;
        this.slotRepository = slotRepository;
        this.alertService = alertService;
        this.clock = clock;
    }

    /** @return thời điểm hiện tại (bỏ phần nano giây) */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /**
     * Ghi nhận một lần đo của cảm biến: cập nhật trạng thái chỗ đỗ rồi kiểm tra bất thường. Chạy trong một transaction.
     *
     * @param slotCode mã chỗ đỗ (mã cảm biến)
     * @param occupied {@code true} nếu cảm biến phát hiện có xe
     * @return chỗ đỗ sau khi cập nhật
     * @throws NotFoundException nếu không có chỗ đỗ với mã này
     */
    public ParkingSlot report(String slotCode, boolean occupied) {
        return db.inTransaction(() -> {
            ParkingSlot slot = find(slotCode);
            slot.applySensorReading(occupied, now());
            slotRepository.save(slot);
            alertService.onReading(slot);
            return slot;
        });
    }

    /**
     * Gửi tín hiệu "còn sống" cho mọi cảm biến, giữ nguyên giá trị đo (dùng cho bộ giả lập gateway).
     *
     * @param skipCodes mã các cảm biến đang bị ngắt tín hiệu (không gửi)
     * @return số cảm biến đã gửi tín hiệu
     */
    public int heartbeatAll(Set<String> skipCodes) {
        return db.inTransaction(() -> {
            LocalDateTime now = now();
            int sent = 0;
            for (ParkingSlot slot : slotRepository.findAll()) {
                if (skipCodes.contains(slot.getCode())) continue;
                slot.applySensorReading(slot.isSensorOccupied(), now);
                slotRepository.save(slot);
                sent++;
            }
            return sent;
        });
    }

    /**
     * Danh sách cảm biến cho màn hình theo dõi: thông tin chỗ đỗ kèm tình trạng kết nối.
     *
     * @param signalCut mã các cảm biến đang bị ngắt tín hiệu trong bộ giả lập
     * @return mỗi chỗ đỗ một Map: thông tin chỗ + "online" + "signalCut"
     */
    public List<Map<String, Object>> sensors(Set<String> signalCut) {
        LocalDateTime now = now();
        return slotRepository.findAll().stream().map(slot -> {
            Map<String, Object> m = slot.toMap();
            m.put("online", !slot.isSensorOffline(now, AlertService.OFFLINE_TIMEOUT));
            m.put("signalCut", signalCut.contains(slot.getCode()));
            return m;
        }).toList();
    }

    /**
     * @param slotCode mã chỗ đỗ (không phân biệt hoa thường)
     * @return chỗ đỗ
     * @throws NotFoundException nếu không tồn tại
     */
    public ParkingSlot find(String slotCode) {
        String code = slotCode == null ? "" : slotCode.trim().toUpperCase(Locale.ROOT);
        return slotRepository.findByCode(code).orElseThrow(() -> new NotFoundException("Không có cảm biến / chỗ đỗ " + code));
    }
}
