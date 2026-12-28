package com.company.approval.closing;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.corpcard.TransactionCheck;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.corpcard.TransactionSearch;
import com.company.approval.user.User;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 월 마감과 해제. 남은 문제가 있어도 이유를 적으면 마감할 수 있고, 그때의 문제와 이유를 함께 남긴다. */
@Service
public class PeriodService {

    /** 확인할 것 한 가지. link는 해당 내역을 보여주는 주소다. */
    public record Check(String label, int count, String link) {}

    private final PeriodMapper periodMapper;
    private final TransactionMapper transactionMapper;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;
    private final JsonMapper json;

    public PeriodService(PeriodMapper periodMapper, TransactionMapper transactionMapper, AccountingAccess access,
                         AccountingAuditService auditService, JsonMapper json) {
        this.periodMapper = periodMapper;
        this.transactionMapper = transactionMapper;
        this.access = access;
        this.auditService = auditService;
        this.json = json;
    }

    public List<PeriodMapper.MonthRow> months() { return periodMapper.findMonths(); }

    public boolean isClosed(YearMonth month) { return periodMapper.isClosed(month.atDay(1)); }

    public List<PeriodMapper.Event> events(YearMonth month) { return periodMapper.findEvents(month.atDay(1)); }

    /** 문제가 없는 항목은 count가 0이다. */
    public List<Check> checks(YearMonth month) {
        List<Check> checks = new ArrayList<>();
        checks.add(new Check("아직 끝나지 않은 달", month.atEndOfMonth().isBefore(LocalDate.now()) ? 0 : 1, null));
        checks.add(new Check("명세서 합계를 쓰지 않았거나 등록 합계와 다름", periodMapper.findUncheckedStatements(month.atDay(1)).size(),
                "/accounting/statements"));
        for (TransactionCheck check : TransactionCheck.values()) {
            TransactionSearch search = new TransactionSearch();
            search.setMonth(month);
            search.setCheck(check);
            checks.add(new Check(check.getLabel(), transactionMapper.count(search), search.pageLink("/accounting/transactions", 0)));
        }
        checks.add(new Check("카드대금·취소 전표 결재 안 끝남", periodMapper.countOpenVouchers(month.atDay(1)), "/accounting/vouchers?month=" + month));
        return checks;
    }

    @Transactional
    public void close(String loginId, YearMonth month, String reason) {
        User user = access.accountant(loginId);
        LocalDate day = month.atDay(1);
        periodMapper.createIfMissing(day);
        if ("CLOSED".equals(periodMapper.lockAlone(day))) {
            throw new BusinessException("이미 마감한 달입니다.");
        }
        // 잠근 뒤에 다시 센다. 화면을 본 뒤에 바뀐 것까지 확인한다
        Map<String, Integer> problems = new LinkedHashMap<>();
        checks(month).stream().filter(check -> check.count() > 0).forEach(check -> problems.put(check.label(), check.count()));
        limit(reason);
        if (!problems.isEmpty() && (reason == null || reason.isBlank())) {
            throw new BusinessException("확인할 것이 남아 있습니다. 그대로 마감하려면 이유를 적어주세요.");
        }
        periodMapper.changeStatus(day, "CLOSED");
        periodMapper.insertEvent(day, "CLOSE", reason, json.writeValueAsString(problems), user.getId());
        auditService.record("PERIOD", auditId(month), user.getId(), "월 마감", null, Map.of("월", month.toString(), "남은 문제", problems), reason);
    }

    @Transactional
    public void reopen(String loginId, YearMonth month, String reason) {
        User user = access.accountant(loginId);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("마감을 해제하는 이유를 적어주세요.");
        }
        limit(reason);
        LocalDate day = month.atDay(1);
        if (!"CLOSED".equals(periodMapper.lockAlone(day))) {
            throw new BusinessException("마감한 달이 아닙니다.");
        }
        periodMapper.changeStatus(day, "OPEN");
        periodMapper.insertEvent(day, "REOPEN", reason, null, user.getId());
        auditService.record("PERIOD", auditId(month), user.getId(), "월 마감 해제", null, Map.of("월", month.toString()), reason);
    }

    private void limit(String reason) {
        if (reason != null && reason.length() > 500) {
            throw new BusinessException("이유는 500자까지 쓸 수 있습니다.");
        }
    }

    /** 이력에서 달을 알아볼 수 있는 번호. 2026년 12월은 202612다. */
    static Long auditId(YearMonth month) {
        return month.getYear() * 100L + month.getMonthValue();
    }
}