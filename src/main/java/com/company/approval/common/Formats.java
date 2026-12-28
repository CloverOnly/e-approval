package com.company.approval.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** 화면과 PDF에서 함께 쓰는 표시 형식. 값이 없으면 빈칸으로 보여준다. */
@Component
public class Formats {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy.MM.dd(E)", Locale.KOREAN);
    private static final DateTimeFormatter LONG_DAY = DateTimeFormatter.ofPattern("yyyy년 M월 d일");
    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public String day(LocalDate date) {
        return date == null ? "" : date.format(DAY);
    }

    public String longDay(LocalDate date) {
        return date == null ? "" : date.format(LONG_DAY);
    }

    public String shortDay(LocalDate date) {
        return date == null ? "" : date.format(SHORT_DAY);
    }

    /** DB는 UTC로 돌려주므로 한국 시간으로 바꿔 보여준다. */
    public String shortDay(OffsetDateTime time) {
        return time == null ? "" : time.atZoneSameInstant(SEOUL).format(SHORT_DAY);
    }

    public String minute(OffsetDateTime time) {
        return time == null ? "" : time.atZoneSameInstant(SEOUL).format(MINUTE);
    }

    public String won(Long amount) {
        return amount == null || amount == 0 ? "" : String.format(Locale.ROOT, "%,d", amount);
    }

    /** 0원과 음수(취소)도 그대로 보여준다. */
    public String money(Long amount) {
        return amount == null ? "" : String.format(Locale.ROOT, "%,d원", amount);
    }

    /** 입력칸에 다시 넣을 금액. */
    public String plain(Long amount) {
        return amount == null ? "" : String.format(Locale.ROOT, "%,d", amount);
    }

    public String days(BigDecimal days) {
        return days == null ? "" : days.stripTrailingZeros().toPlainString() + "일";
    }

    public String period(LocalDate start, LocalDate end) {
        return start == null && end == null ? "" : day(start) + " ~ " + day(end);
    }

    public String nights(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start)) {
            return "";
        }
        long nights = ChronoUnit.DAYS.between(start, end);
        return "   (" + nights + "박 " + (nights + 1) + "일)";
    }

    public String check(boolean checked, String label) {
        return (checked ? "■ " : "□ ") + label;
    }

    /** 줄이 적어도 양식의 표가 줄어들지 않게 빈 줄을 채운다. */
    public <T> List<T> pad(List<T> lines, int size) {
        List<T> padded = new ArrayList<>(lines);
        while (padded.size() < size) {
            padded.add(null);
        }
        return padded;
    }

    /** 모든 칸이 빈 줄은 PDF에서 높이가 줄어든다. 보이지 않는 글자를 하나 넣어 높이를 지킨다. */
    public String blank() {
        return "\u00a0";
    }
}
