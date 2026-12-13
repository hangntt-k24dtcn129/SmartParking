package com.smartparking.web;

import com.smartparking.model.Jsonable;

import java.util.Map;

/**
 * Bộ chuyển đối tượng Java thành chuỗi JSON (tự viết, không dùng thư viện ngoài như Gson / Jackson).
 * Hỗ trợ: null, chuỗi, số, boolean, enum, Map, Iterable, {@link Jsonable}; kiểu khác (ngày giờ) dùng {@code toString()}.
 */
public final class Json {

    /** Lớp tiện ích, không cho tạo đối tượng. */
    private Json() {
    }

    /**
     * @param value đối tượng cần chuyển
     * @return chuỗi JSON
     */
    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, value);
        return sb.toString();
    }

    /**
     * Ghi đệ quy một giá trị vào bộ đệm.
     *
     * @param sb    bộ đệm kết quả
     * @param value giá trị
     */
    private static void write(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Jsonable j) {
            write(sb, j.toMap()); // đa hình: mỗi lớp tự quyết định nội dung toMap()
        } else if (value instanceof String s) {
            quote(sb, s);
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof Enum<?> e) {
            quote(sb, e.name());
        } else if (value instanceof Map<?, ?> map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, String.valueOf(entry.getKey()));
                sb.append(':');
                write(sb, entry.getValue());
            }
            sb.append('}');
        } else if (value instanceof Iterable<?> items) {
            sb.append('[');
            boolean first = true;
            for (Object item : items) {
                if (!first) sb.append(',');
                first = false;
                write(sb, item);
            }
            sb.append(']');
        } else {
            quote(sb, value.toString()); // LocalDate, LocalDateTime...
        }
    }

    /**
     * Ghi chuỗi có dấu nháy và thoát ký tự đặc biệt. Dấu &lt; &gt; được mã hóa để chuỗi JSON
     * không thể đóng thẻ {@code <script>} nếu bị nhúng vào HTML.
     *
     * @param sb bộ đệm kết quả
     * @param s  chuỗi gốc
     */
    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '<' -> sb.append("\\u003c");
                case '>' -> sb.append("\\u003e");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }
}
