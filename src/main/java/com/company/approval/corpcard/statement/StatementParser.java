package com.company.approval.corpcard.statement;

import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.CorporateCard;
import com.company.approval.corpcard.TransactionKind;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** 명세서의 글자 표를 카드 내역으로 바꾼다. 읽지 못한 줄은 이유를 붙이고, 없는 값은 만들지 않는다. */
@Component
public class StatementParser {

    /** 한 줄의 결과. result는 OK, DUPLICATE, ERROR, SKIP 중 하나다. ERROR와 SKIP이면 transaction이 null이다. */
    public record Row(int rowNo, List<String> cells, String result, String message, CardTransaction transaction) {

        Row as(String result, String message) {
            return new Row(rowNo, cells, result, message, transaction);
        }
    }

    private static final Pattern DATE = Pattern.compile("^(\\d{4}|\\d{2})\\D{1,3}(\\d{1,2})\\D{1,3}(\\d{1,2})(?!\\d).*");
    /** 11.02처럼 연도가 없는 날짜. 엑셀이 11.10을 11.1로 바꾼 것과 헷갈리지 않게 일은 두 자리만 받는다. */
    private static final Pattern MONTH_DAY = Pattern.compile("^(\\d{1,2})[./-](\\d{2})$");
    private static final Pattern TOTAL_LINE = Pattern.compile("^(총?합계|소계|총계|총액)");
    private static final Pattern PLAIN_DATE = Pattern.compile("^(\\d{4})(\\d{2})(\\d{2})(?!\\d).*|^(\\d{4})(\\d{2})(\\d{2})\\d{4,6}$");

    /** 잘못 쓴 칸의 이유를 한 줄 밖으로 알린다. */
    private static final class CellException extends RuntimeException {
        CellException(String message) {
            super(message);
        }
    }

    /** 연도가 없는 날짜는 올린 날(uploadedOn)과 가장 가까운 지난 날짜로 보고, 그렇게 봤다고 알린다. */
    public List<Row> parse(List<List<String>> table, StatementMapping mapping, List<CorporateCard> cards, String issuer,
                           LocalDate uploadedOn) {
        List<Row> rows = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int i = mapping.headerRow(); i < table.size(); i++) {
            List<String> cells = table.get(i);
            if (cells.stream().allMatch(String::isBlank)) {
                continue;
            }
            // 합계 줄이나 안내 문구에는 사용일이 없다. 조용히 버리지 않고 건너뛴 줄로 보여준다
            String usedOn = mapping.cell(cells, StatementField.USED_ON);
            if (usedOn == null || TOTAL_LINE.matcher(usedOn.replaceAll("\\s", "")).find()) {
                rows.add(new Row(i + 1, cells, "SKIP", usedOn == null ? "사용일자가 없어 건너뜁니다." : "합계 줄이라 건너뜁니다.", null));
                continue;
            }
            try {
                CardTransaction transaction = transaction(cells, mapping, cards, issuer, uploadedOn);
                if (transaction.getAmount() == 0) {
                    rows.add(new Row(i + 1, cells, "SKIP", "금액이 0원이라 건너뜁니다.", null));
                    continue;
                }
                transaction.setRowNo(i + 1);
                transaction.setDedupeKey(dedupeKey(transaction, seen));
                String message = MONTH_DAY.matcher(usedOn).matches()
                        ? "연도가 없어 " + transaction.getUsedOn().getYear() + "년으로 봤습니다." : null;
                rows.add(new Row(i + 1, cells, "OK", message, transaction));
            } catch (CellException e) {
                rows.add(new Row(i + 1, cells, "ERROR", e.getMessage(), null));
            }
        }
        return rows;
    }

    private CardTransaction transaction(List<String> cells, StatementMapping mapping, List<CorporateCard> cards, String issuer,
                                        LocalDate uploadedOn) {
        CardTransaction t = new CardTransaction();
        t.setUsedOn(date(mapping.cell(cells, StatementField.USED_ON), uploadedOn));
        t.setApprovalNo(limit(mapping.cell(cells, StatementField.APPROVAL_NO), 30));
        t.setMerchantName(limit(mapping.cell(cells, StatementField.MERCHANT), 100));
        t.setBusinessNo(businessNo(mapping.cell(cells, StatementField.BUSINESS_NO)));
        CorporateCard card = card(mapping, cells, cards, issuer);
        t.setCardId(card.getId());
        t.setCardLabel(card.getLabel());

        String kind = mapping.cell(cells, StatementField.CANCEL);
        long amount = won(mapping.cell(cells, StatementField.AMOUNT), "결제금액", true);
        boolean canceled = amount < 0 || isCancel(kind);
        t.setKind(!canceled ? TransactionKind.APPROVAL
                : kind != null && kind.contains("부분") ? TransactionKind.PARTIAL_CANCEL : TransactionKind.CANCEL);
        t.setAmount(canceled ? -Math.abs(amount) : amount);
        t.setSupplyAmount(signed(mapping.cell(cells, StatementField.SUPPLY), "공급가액", canceled));
        t.setVatAmount(signed(mapping.cell(cells, StatementField.VAT), "부가세", canceled));
        t.setVatSource(t.getVatAmount() == null && t.getSupplyAmount() == null ? null : "STATEMENT");
        t.setCurrency(currency(mapping.cell(cells, StatementField.CURRENCY)));
        t.setForeignAmount(foreign(mapping.cell(cells, StatementField.FOREIGN_AMOUNT)));
        return t;
    }

    private boolean isCancel(String kind) {
        return kind != null && (kind.contains("취소") && !kind.contains("미취소") || kind.equalsIgnoreCase("Y"));
    }

    /** 카드번호는 끝 네 자리만 비교한다. */
    private CorporateCard card(StatementMapping mapping, List<String> cells, List<CorporateCard> cards, String issuer) {
        if (!mapping.columns().containsKey(StatementField.CARD)) {
            return cards.stream().filter(card -> card.getId().equals(mapping.cardId())).findFirst()
                    .orElseThrow(() -> new CellException("카드번호 열이나 카드를 골라주세요."));
        }
        String cell = mapping.cell(cells, StatementField.CARD);
        if (cell == null) {
            throw new CellException("카드번호가 비어 있습니다.");
        }
        // 엑셀이 0123을 숫자 123으로 바꿔 둔 경우를 되돌린다
        String text = cell.matches("[0-9]{1,3}") ? "0".repeat(4 - cell.length()) + cell : cell;
        Matcher last4 = Pattern.compile("([0-9]{4})[^0-9*xX]*$").matcher(text);
        if (!last4.find()) {
            throw new CellException("카드번호 끝 네 자리를 알 수 없습니다: " + cell);
        }
        List<CorporateCard> found = cards.stream().filter(card -> card.getLast4().equals(last4.group(1))).toList();
        if (found.size() > 1) {
            found = found.stream().filter(card -> card.getIssuer().equals(issuer)).toList();
        }
        if (found.size() != 1) {
            throw new CellException("끝 네 자리가 " + last4.group(1) + "인 카드가 등록되어 있지 않습니다.");
        }
        return found.getFirst();
    }

    private LocalDate date(String cell, LocalDate uploadedOn) {
        Matcher matcher = DATE.matcher(cell);
        Matcher plain = PLAIN_DATE.matcher(cell);
        Matcher monthDay = MONTH_DAY.matcher(cell);
        try {
            if (monthDay.matches()) {
                MonthDay day = MonthDay.of(Integer.parseInt(monthDay.group(1)), Integer.parseInt(monthDay.group(2)));
                int year = day.atYear(uploadedOn.getYear()).isAfter(uploadedOn) ? uploadedOn.getYear() - 1 : uploadedOn.getYear();
                return LocalDate.of(year, day.getMonth(), day.getDayOfMonth());
            }
            if (plain.matches()) {
                int first = plain.group(1) != null ? 1 : 4;
                return LocalDate.of(Integer.parseInt(plain.group(first)), Integer.parseInt(plain.group(first + 1)),
                        Integer.parseInt(plain.group(first + 2)));
            }
            if (matcher.matches()) {
                int year = Integer.parseInt(matcher.group(1));
                return LocalDate.of(year < 100 ? 2000 + year : year, Integer.parseInt(matcher.group(2)),
                        Integer.parseInt(matcher.group(3)));
            }
        } catch (DateTimeException e) {
            // 아래에서 함께 알린다
        }
        throw new CellException("사용일자를 읽을 수 없습니다: " + cell);
    }

    private Long signed(String cell, String name, boolean canceled) {
        if (cell == null) {
            return null;
        }
        long value = Math.abs(won(cell, name, false));
        return canceled ? -value : value;
    }

    private long won(String cell, String name, boolean required) {
        if (cell == null) {
            if (required) {
                throw new CellException(name + "이 비어 있습니다.");
            }
            return 0;
        }
        String text = cell.replaceAll("[,\\s원₩\\\\]", "");
        boolean negative = text.matches("^[-−△▲(].*");
        text = text.replaceAll("^[-−△▲(+]+", "").replaceAll("\\)$", "");
        try {
            long value = new BigDecimal(text).longValueExact();
            if (value > 99_999_999_999L) {
                throw new CellException(name + "이 너무 큽니다: " + cell);
            }
            return negative ? -value : value;
        } catch (NumberFormatException e) {
            throw new CellException(name + "을 숫자로 읽을 수 없습니다: " + cell);
        } catch (ArithmeticException e) {
            throw new CellException(name + "에 소수점이 있습니다. 원화 금액 열인지 확인해주세요: " + cell);
        }
    }

    private BigDecimal foreign(String cell) {
        if (cell == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(cell.replaceAll("[^0-9.-]", "")).setScale(2, java.math.RoundingMode.UNNECESSARY);
            return value.precision() > 15 ? null : value;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new CellException("외화 금액을 읽을 수 없습니다: " + cell);
        }
    }

    private String currency(String cell) {
        if (cell == null) {
            return null;
        }
        Matcher code = Pattern.compile("[A-Za-z]{3}").matcher(cell);
        if (code.find()) {
            return code.group().toUpperCase();
        }
        if (cell.contains("원")) {
            return "KRW";
        }
        throw new CellException("결제 통화를 읽을 수 없습니다: " + cell);
    }

    private String businessNo(String cell) {
        if (cell == null) {
            return null;
        }
        String digits = cell.replaceAll("[^0-9]", "");
        if (digits.length() != 10) {
            throw new CellException("사업자등록번호는 숫자 10자리여야 합니다: " + cell);
        }
        return digits.substring(0, 3) + "-" + digits.substring(3, 5) + "-" + digits.substring(5);
    }

    /**
     * 같은 거래인지 알아보는 값. 같은 날 같은 곳에서 같은 금액을 두 번 쓸 수도 있으므로 파일 안에서 몇 번째인지도 넣는다.
     * 그래서 정상 거래 두 건은 모두 등록되고, 같은 파일을 다시 올리면 중복이 된다.
     */
    private String dedupeKey(CardTransaction t, Map<String, Integer> seen) {
        String who = t.getApprovalNo() != null ? "A" + t.getApprovalNo() : "M" + (t.getMerchantName() == null ? "" : t.getMerchantName());
        String key = t.getCardId() + "|" + t.getUsedOn() + "|" + t.getAmount() + "|" + who;
        return key + "|" + seen.merge(key, 1, Integer::sum);
    }

    private String limit(String text, int length) {
        if (text != null && text.length() > length) {
            throw new CellException(length + "자보다 긴 값이 있습니다. 열을 맞게 골랐는지 확인해주세요: " + text.substring(0, 20) + "…");
        }
        return text;
    }
}