package com.company.approval.corpcard;

import com.company.approval.accounting.AccountKind;
import com.company.approval.accounting.AccountService;
import com.company.approval.audit.AccountingAuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.user.User;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 전표에 쓸 계정과 매칭 기준. 세무 기준을 코드에 정해 두지 않고 담당자가 고르게 한다. */
@Service
public class AccountingSettingService {

    private static final int DEFAULT_MATCH_DAYS = 3;

    private final AccountingSettingMapper mapper;
    private final AccountService accountService;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;

    public AccountingSettingService(AccountingSettingMapper mapper, AccountService accountService,
                                    AccountingAccess access, AccountingAuditService auditService) {
        this.mapper = mapper;
        this.accountService = accountService;
        this.access = access;
        this.auditService = auditService;
    }

    public Map<AccountingSetting, String> findAll() {
        Map<AccountingSetting, String> values = new EnumMap<>(AccountingSetting.class);
        mapper.findAll().forEach(row -> values.put(row.settingKey(), row.settingValue()));
        return values;
    }

    /** 전표를 만들 때 꼭 필요한 값. 정하지 않았으면 어디서 정하는지 알려준다. */
    public String required(AccountingSetting key) {
        String value = findAll().get(key);
        if (value == null) {
            throw new BusinessException("회계 설정에서 " + key.getLabel() + "을 먼저 정해주세요.");
        }
        return value;
    }

    public int matchDays() {
        String value = findAll().get(AccountingSetting.MATCH_DAYS);
        return value == null ? DEFAULT_MATCH_DAYS : Integer.parseInt(value);
    }

    public Map<String, VatStatus> taxDefaults() {
        Map<String, VatStatus> values = new LinkedHashMap<>();
        mapper.findTaxDefaults().forEach(row -> values.put(row.accountName(), row.vatStatus()));
        return values;
    }

    @Transactional
    public void save(String loginId, Map<String, String> input) {
        User user = access.accountant(loginId);
        Map<AccountingSetting, String> before = findAll();
        for (AccountingSetting key : AccountingSetting.values()) {
            String value = input.getOrDefault(key.name(), "").strip();
            if (value.isEmpty()) {
                mapper.delete(key);
            } else {
                check(key, value);
                mapper.save(key, value);
            }
        }
        auditService.record("SETTING", 0L, user.getId(), "회계 설정 변경", names(before), names(findAll()), null);
    }

    /** vatStatus가 UNKNOWN이면 기본값을 지운다. */
    @Transactional
    public void saveTaxDefault(String loginId, String accountName, VatStatus vatStatus) {
        User user = access.accountant(loginId);
        requireAccount(accountName);
        VatStatus before = taxDefaults().get(accountName);
        if (vatStatus == VatStatus.UNKNOWN) {
            mapper.deleteTaxDefault(accountName);
        } else {
            mapper.saveTaxDefault(accountName, vatStatus);
        }
        auditService.record("SETTING", 0L, user.getId(), "부가세 기본값 변경",
                Map.of(accountName, before == null ? VatStatus.UNKNOWN.getLabel() : before.getLabel()),
                Map.of(accountName, vatStatus.getLabel()), null);
    }

    /** 오타로 없는 계정이 섞이지 않게, 카드 내역에는 계정과목 목록에 있는 이름만 쓴다. */
    public void requireAccount(String name) {
        if (accountService.findAll(AccountKind.ACCOUNT).stream().noneMatch(account -> account.getName().equals(name))) {
            throw new BusinessException("계정과목 목록에 있는 이름을 골라주세요.");
        }
    }

    private void check(AccountingSetting key, String value) {
        if (!key.isNumber()) {
            requireAccount(value);
        } else if (!value.matches("[0-9]{1,2}")) {
            throw new BusinessException(key.getLabel() + "은 0부터 99까지의 숫자로 입력해주세요.");
        }
    }

    private Map<String, String> names(Map<AccountingSetting, String> values) {
        Map<String, String> names = new LinkedHashMap<>();
        values.forEach((key, value) -> names.put(key.getLabel(), value));
        return names;
    }
}