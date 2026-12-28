package com.company.approval.corpcard;

import com.company.approval.audit.AccountingAuditLog;
import com.company.approval.audit.AccountingAuditService;
import com.company.approval.closing.PeriodGuard;
import com.company.approval.common.BusinessException;
import com.company.approval.document.DocumentStatus;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 카드 내역의 조회와 지정. 명세서에서 온 날짜, 금액, 가맹점은 여기서 고칠 수 없다. */
@Service
public class TransactionService {

    private static final int OWN_LIMIT = 200;

    /** 여러 건에 한꺼번에 지정할 값. null인 항목은 그대로 둔다. */
    public record Assignment(Long userId, String accountName, VatStatus vatStatus, ProofStatus proofStatus,
                             boolean useSuggestion) {}

    /** 한 건을 고칠 때의 입력값. */
    public record Detail(int version, String purpose, String vendorName, String accountName, Long supplyAmount, Long vatAmount) {}

    private final TransactionMapper transactionMapper;
    private final AccountingSettingService settingService;
    private final UserService userService;
    private final PeriodGuard periodGuard;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;

    public TransactionService(TransactionMapper transactionMapper, AccountingSettingService settingService,
                              UserService userService, PeriodGuard periodGuard, AccountingAccess access,
                              AccountingAuditService auditService) {
        this.transactionMapper = transactionMapper;
        this.settingService = settingService;
        this.userService = userService;
        this.periodGuard = periodGuard;
        this.access = access;
        this.auditService = auditService;
    }

    // ---------- 조회 ----------

    public List<CardTransaction> search(TransactionSearch search) {
        return transactionMapper.search(search, TransactionSearch.PAGE_SIZE);
    }

    public int count(TransactionSearch search) { return transactionMapper.count(search); }

    public TransactionMapper.Summary summary(TransactionSearch search) { return transactionMapper.summary(search); }

    public List<TransactionMapper.UserSummary> summaryByUser(TransactionSearch search) {
        return transactionMapper.summaryByUser(search);
    }

    /** 처음 열었을 때 보여줄 달. 내역이 있는 가장 최근 달이다. */
    public YearMonth latestMonth() {
        LocalDate day = transactionMapper.latestDay();
        return YearMonth.from(day == null ? LocalDate.now() : day);
    }

    public List<CardTransaction> own(User user, boolean missingOnly) {
        return transactionMapper.findOwn(user.getId(), missingOnly, OWN_LIMIT);
    }

    public int countOwnMissing(User user) { return transactionMapper.countOwnMissing(user.getId()); }

    public int countOwnRequests(User user) { return transactionMapper.countOwnRequests(user.getId()); }

    /** 본인 내역이거나 회계 담당자일 때만 보여준다. 남의 내역은 있다는 사실도 알리지 않는다. */
    public CardTransaction view(String loginId, Long id) {
        User user = access.anyone(loginId);
        CardTransaction transaction = transactionMapper.findById(id);
        if (transaction == null || !user.isAccountant() && !Objects.equals(transaction.getUserId(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return transaction;
    }

    public List<AccountingAuditLog> history(Long id) {
        return auditService.history("TRANSACTION", id);
    }

    // ---------- 고치기 ----------

    /**
     * 내역을 잠그고 고칠 수 있는지 확인한다. 잠근 뒤에 다시 읽으므로 돌려준 값은 늘 최신이다.
     * 전표 행도 함께 잠그므로, 영수증을 바꾸는 동안 그 전표가 상신되지 않는다.
     */
    @Transactional
    public CardTransaction lockForChange(Long id) {
        if (transactionMapper.lock(List.of(id)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        for (DocumentStatus status : transactionMapper.lockDocuments(id)) {
            if (status != DocumentStatus.DRAFT && status != DocumentStatus.REJECTED) {
                throw new BusinessException("전표가 " + status.getLabel() + " 상태라 고칠 수 없습니다.");
            }
        }
        CardTransaction transaction = transactionMapper.findById(id);
        periodGuard.requireOpen(transaction.getUsedOn());
        return transaction;
    }

    /** 고른 내역 모두에 같은 값을 지정한다. 하나라도 안 되면 모두 취소한다. */
    @Transactional
    public int assign(String loginId, List<Long> ids, Assignment assignment) {
        User user = access.accountant(loginId);
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("먼저 내역을 골라주세요.");
        }
        if (assignment.accountName() != null) {
            settingService.requireAccount(assignment.accountName());
        }
        if (assignment.userId() != null) {
            userService.getById(assignment.userId());
        }
        Map<String, VatStatus> taxDefaults = settingService.taxDefaults();
        Map<Long, String> suggestions = new LinkedHashMap<>();
        if (assignment.useSuggestion()) {
            transactionMapper.findByIds(ids).forEach(t -> suggestions.put(t.getId(), t.getSuggestedAccount()));
        }
        int changed = 0;
        for (Long id : ids.stream().distinct().sorted().toList()) {
            CardTransaction transaction = lockForChange(id);
            Map<String, Object> before = values(transaction);
            String account = assignment.useSuggestion() ? suggestions.get(id) : assignment.accountName();
            if (assignment.useSuggestion() && transaction.getAccountName() != null) {
                account = null;   // 이미 정한 계정과목은 추천으로 바꾸지 않는다
            }
            applyAccounting(transaction, account, assignment.vatStatus(), taxDefaults);
            if (assignment.userId() != null) {
                transaction.setUserId(assignment.userId());
            }
            if (assignment.proofStatus() != null) {
                transaction.setProofStatus(assignment.proofStatus());
            }
            if (saveIfChanged(user, transaction, before, "일괄 지정")) {
                changed++;
            }
        }
        return changed;
    }

    private void applyAccounting(CardTransaction transaction, String account, VatStatus vatStatus, Map<String, VatStatus> defaults) {
        if (account == null && vatStatus == null) {
            return;
        }
        if (account != null) {
            transaction.setAccountName(account);
            if (transaction.getVatStatus() == VatStatus.UNKNOWN && defaults.containsKey(account)) {
                transaction.setVatStatus(defaults.get(account));
            }
        }
        if (vatStatus != null) {
            transaction.setVatStatus(vatStatus);
        }
    }

    /** 회계 담당자가 한 건을 고친다. */
    @Transactional
    public void update(String loginId, Long id, Detail detail) {
        User user = access.accountant(loginId);
        CardTransaction transaction = lockForChange(id);
        checkVersion(transaction, detail.version());
        Map<String, Object> before = values(transaction);
        applyDetail(transaction, detail);
        long sign = transaction.getAmount() < 0 ? -1 : 1;
        Long supply = detail.supplyAmount() == null ? null : Math.abs(detail.supplyAmount()) * sign;
        Long vat = detail.vatAmount() == null ? null : Math.abs(detail.vatAmount()) * sign;
        if (Math.abs(supply == null ? 0 : supply) + Math.abs(vat == null ? 0 : vat) > Math.abs(transaction.getAmount())) {
            throw new BusinessException("공급가액과 부가세의 합이 결제금액보다 큽니다.");
        }
        if (!Objects.equals(supply, transaction.getSupplyAmount()) || !Objects.equals(vat, transaction.getVatAmount())) {
            transaction.setSupplyAmount(supply);
            transaction.setVatAmount(vat);
            transaction.setVatSource(supply == null && vat == null ? null : "MANUAL");   // 명세서 값과 사람이 쓴 값을 구별한다
        }
        saveIfChanged(user, transaction, before, "내역 수정");
    }

    /** 직원이 본인 내역의 사용 목적, 거래처, 계정과목을 쓴다. */
    @Transactional
    public void updateOwn(String loginId, Long id, Detail detail) {
        User user = access.anyone(loginId);
        CardTransaction transaction = lockOwn(user, id);
        checkVersion(transaction, detail.version());
        Map<String, Object> before = values(transaction);
        applyDetail(transaction, detail);
        saveIfChanged(user, transaction, before, "사용 내용 입력");
    }

    /** 본인 내역만 잠근다. 검토가 끝난 내역은 회계 담당자가 되돌려야 고칠 수 있다. */
    @Transactional
    public CardTransaction lockOwn(User user, Long id) {
        view(user.getLoginId(), id);
        CardTransaction transaction = lockForChange(id);
        if (!user.isAccountant()) {
            if (!Objects.equals(transaction.getUserId(), user.getId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            if (transaction.getEvidenceStatus() == EvidenceStatus.REVIEWED) {
                throw new BusinessException("검토가 끝난 내역입니다. 고쳐야 하면 회계 담당자에게 알려주세요.");
            }
        }
        return transaction;
    }

    private void applyDetail(CardTransaction transaction, Detail detail) {
        transaction.setPurpose(limit(detail.purpose(), 200, "사용 목적"));
        transaction.setVendorName(limit(detail.vendorName(), 100, "거래처"));
        if (!Objects.equals(detail.accountName(), transaction.getAccountName())) {
            if (detail.accountName() == null) {
                transaction.setAccountName(null);
            } else {
                settingService.requireAccount(detail.accountName());
                applyAccounting(transaction, detail.accountName(), null, settingService.taxDefaults());
            }
        }
    }

    private void checkVersion(CardTransaction transaction, int version) {
        if (transaction.getVersion() != version) {
            throw new BusinessException("그사이 다른 사람이 고친 내역입니다. 다시 열어 확인해주세요.");
        }
    }

    /** 전표에 이미 들어간 값은 전표와 어긋나지 않게 막는다. */
    private boolean saveIfChanged(User user, CardTransaction transaction, Map<String, Object> before, String action) {
        Map<String, Object> after = values(transaction);
        if (after.equals(before)) {
            return false;
        }
        if (transaction.getDocumentId() != null
                && List.of("계정과목", "부가세 공제", "부가세", "공급가액").stream().anyMatch(k -> !Objects.equals(before.get(k), after.get(k)))) {
            throw new BusinessException("이미 전표를 만든 내역입니다. 전표에서 고치거나, 전표 연결을 푼 뒤 다시 만들어주세요.");
        }
        if (transactionMapper.update(transaction) != 1) {
            throw new BusinessException("그사이 다른 사람이 고친 내역입니다. 다시 확인해주세요.");
        }
        auditService.record("TRANSACTION", transaction.getId(), user.getId(), action, before, after, null);
        return true;
    }

    private Map<String, Object> values(CardTransaction t) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("사용자", t.getUserId() == null ? null : userService.getById(t.getUserId()).getName() + "#" + t.getUserId());
        values.put("사용 목적", t.getPurpose());
        values.put("거래처", t.getVendorName());
        values.put("계정과목", t.getAccountName());
        values.put("공급가액", t.getSupplyAmount());
        values.put("부가세", t.getVatAmount());
        values.put("부가세 공제", t.getVatStatus().getLabel());
        values.put("적격증빙", t.getProofStatus().getLabel());
        return values;
    }

    private String limit(String text, int length, String name) {
        if (text != null && text.length() > length) {
            throw new BusinessException(name + "은 " + length + "자까지 쓸 수 있습니다.");
        }
        return text;
    }
}