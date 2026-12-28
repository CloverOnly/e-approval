package com.company.approval.accounting;

import com.company.approval.common.BusinessException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 전표에서 추천하는 계정과목과 상대과목 목록. 추천일 뿐이라 전표에는 목록에 없는 이름도 쓸 수 있다. */
@Service
public class AccountService {

    private static final int MAX_LENGTH = 50;   // 전표의 입력칸과 같다

    private final AccountMapper accountMapper;

    public AccountService(AccountMapper accountMapper) {
        this.accountMapper = accountMapper;
    }

    public List<Account> findAll(AccountKind kind) {
        return accountMapper.findAll(kind);
    }

    public void add(AccountKind kind, String name) {
        String checked = check(kind, name);
        try {
            accountMapper.insert(kind, checked);
        } catch (DuplicateKeyException e) {
            throw alreadyExists(checked);
        }
    }

    public void rename(AccountKind kind, Long id, String name) {
        String checked = check(kind, name);
        try {
            if (accountMapper.update(kind, id, checked) == 0) {
                throw new BusinessException("이미 지워진 " + kind.getLabel() + "입니다. 필요하면 다시 추가해주세요.");
            }
        } catch (DuplicateKeyException e) {
            throw alreadyExists(checked);
        }
    }

    public void delete(AccountKind kind, Long id) {
        accountMapper.delete(kind, id);
    }

    private String check(AccountKind kind, String name) {
        String stripped = name.strip();
        if (stripped.isEmpty() || stripped.length() > MAX_LENGTH) {
            throw new BusinessException(kind.getLabel() + " 이름을 " + MAX_LENGTH + "자 안으로 입력해주세요.");
        }
        return stripped;
    }

    private BusinessException alreadyExists(String name) {
        return new BusinessException("\"" + name + "\"은(는) 이미 목록에 있습니다.");
    }
}
