package mz.multicore.erp.modules.fiscal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Text, amount and date writing shared by the SAF-T sections: escaped text, money at 2 decimals, ISO dates. */
final class SaftXml {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private SaftXml() {}

    static void tag(StringBuilder sb, int indent, String name, String rawValue) {
        sb.append("  ".repeat(indent)).append('<').append(name).append('>')
          .append(escape(rawValue)).append("</").append(name).append(">\n");
    }

    static void open(StringBuilder sb, int indent, String name) {
        sb.append("  ".repeat(indent)).append('<').append(name).append(">\n");
    }

    static void close(StringBuilder sb, int indent, String name) {
        sb.append("  ".repeat(indent)).append("</").append(name).append(">\n");
    }

    static String escape(String value) {
        if (value == null || value.isEmpty()) return "";
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> {
                    // XML 1.0 forbids other control characters; a pasted one would make the whole file unreadable.
                    if (ch >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        if (ch != 0xFFFE && ch != 0xFFFF) out.append(ch);
                    }
                }
            }
        }
        return out.toString();
    }

    static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    static String money(BigDecimal v) {
        return scale(v).toPlainString();
    }

    static String plain(BigDecimal v) {
        return nz(v).stripTrailingZeros().toPlainString();
    }

    static BigDecimal percent(BigDecimal rate) {
        return nz(rate).multiply(BigDecimal.valueOf(100));
    }

    static String date(LocalDateTime when) {
        return when == null ? "" : when.toLocalDate().format(DATE);
    }
}
