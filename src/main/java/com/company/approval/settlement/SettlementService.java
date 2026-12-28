package com.company.approval.settlement;

import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.settlement.SettlementMapper.CardUser;
import com.company.approval.settlement.SettlementMapper.Transaction;
import com.company.approval.settlement.SettlementMapper.VoucherLine;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 업로드한 카드 거래내역을 상신한 출금전표와 비교한다. 결과는 저장하지 않고 볼 때마다 다시 계산한다. */
@Service
public class SettlementService {

    // 전표를 미리 쓰거나 나중에 모아 쓰는 경우까지 본다. 작성일이 이 범위를 벗어나면 금액이 같아도 다른 건이다
    private static final int DAYS_BEFORE = 3;
    private static final int DAYS_AFTER = 31;

    /** voucher는 짝이 된 출금전표의 줄이다. 없으면 null이다. */
    public record Row(Transaction transaction, VoucherMatch match, VoucherLine voucher) {}

    /** 숫자는 구분 조건을 빼고 센다. 그래야 "없음"만 볼 때도 전체와 비교할 수 있다. */
    public record Result(List<Row> rows, int totalCount, long totalAmount, int matchedCount, long matchedAmount,
                         int missingCount, long missingAmount, int noReceiptCount) {}

    private record Pair(Transaction transaction, VoucherLine line, boolean sameName, long days) {}

    private final SettlementMapper mapper;
    private final AccountingAccess access;

    public SettlementService(SettlementMapper mapper, AccountingAccess access) {
        this.mapper = mapper;
        this.access = access;
    }

    public List<CardUser> cardUsers(String loginId) {
        access.accountant(loginId);
        return mapper.findCardUsers();
    }

    @Transactional(readOnly = true)
    public Result reconcile(String loginId, ReconcileSearch search) {
        access.accountant(loginId);
        List<Transaction> all = mapper.findTransactions();
        // 조회조건에 따라 짝이 달라지지 않게 전체를 먼저 비교하고 나서 거른다
        Map<Long, VoucherLine> matches = match(all, mapper.findPaymentLines());
        List<Row> found = all.stream().filter(t -> fits(t, search)).map(t -> row(t, matches.get(t.id()))).toList();

        List<Row> matched = only(found, VoucherMatch.MATCHED);
        List<Row> missing = only(found, VoucherMatch.MISSING);
        int noReceipt = (int) found.stream()
                .filter(r -> r.match() != VoucherMatch.CANCELED && r.transaction().receiptCount() == 0).count();
        return new Result(search.getMatch() == null ? found : only(found, search.getMatch()),
                found.size(), found.stream().mapToLong(r -> r.transaction().amount()).sum(),
                matched.size(), net(matched), missing.size(), net(missing), noReceipt);
    }

    /**
     * 금액이 같고 작성일이 가까운 전표를 찾는다. 적요에 가맹점 이름이 있는 것, 날짜가 가까운 것부터 정하고
     * 전표 한 줄은 거래 한 건에만 쓴다. 같은 금액을 두 번 썼는데 전표가 하나면 한 건은 "없음"으로 남는다.
     */
    private static Map<Long, VoucherLine> match(List<Transaction> transactions, List<VoucherLine> lines) {
        Map<Long, List<VoucherLine>> byAmount = lines.stream().collect(Collectors.groupingBy(VoucherLine::amount));
        List<Pair> pairs = new ArrayList<>();
        for (Transaction t : transactions) {
            if (!needsVoucher(t)) {
                continue;
            }
            for (VoucherLine line : byAmount.getOrDefault(t.netAmount(), List.of())) {
                long days = ChronoUnit.DAYS.between(t.usedOn(), line.writtenOn());
                if (days >= -DAYS_BEFORE && days <= DAYS_AFTER) {
                    pairs.add(new Pair(t, line, sameName(t.merchantName(), line.description()), Math.abs(days)));
                }
            }
        }
        pairs.sort(Comparator.comparing(Pair::sameName).reversed().thenComparing(Pair::days)
                .thenComparing(p -> p.transaction().id()).thenComparing(p -> p.line().documentId())
                .thenComparing(p -> p.line().lineNo()));
        Map<Long, VoucherLine> matches = new HashMap<>();
        Set<VoucherLine> used = new HashSet<>();
        for (Pair pair : pairs) {
            if (!matches.containsKey(pair.transaction().id()) && used.add(pair.line())) {
                matches.put(pair.transaction().id(), pair.line());
            }
        }
        return matches;
    }

    private static boolean needsVoucher(Transaction t) {
        return t.approval() && t.netAmount() > 0;
    }

    private static boolean sameName(String merchant, String description) {
        String a = compact(merchant);
        String b = compact(description);
        return a.length() > 1 && b.length() > 1 && (a.contains(b) || b.contains(a));
    }

    private static String compact(String text) {
        return text == null ? "" : text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static boolean fits(Transaction t, ReconcileSearch s) {
        return (s.getFrom() == null || !t.usedOn().isBefore(s.getFrom()))
                && (s.getTo() == null || !t.usedOn().isAfter(s.getTo()))
                && (s.getUserId() == null || s.getUserId().equals(t.userId()))
                && (s.getReceipt() == null || s.getReceipt() == (t.receiptCount() > 0));
    }

    private static Row row(Transaction t, VoucherLine voucher) {
        VoucherMatch match = !needsVoucher(t) ? VoucherMatch.CANCELED
                : voucher == null ? VoucherMatch.MISSING : VoucherMatch.MATCHED;
        return new Row(t, match, voucher);
    }

    private static List<Row> only(List<Row> rows, VoucherMatch match) {
        return rows.stream().filter(r -> r.match() == match).toList();
    }

    private static long net(List<Row> rows) {
        return rows.stream().mapToLong(r -> r.transaction().netAmount()).sum();
    }
}
