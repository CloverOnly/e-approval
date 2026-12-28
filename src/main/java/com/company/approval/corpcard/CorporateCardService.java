package com.company.approval.corpcard;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 법인카드와 담당 직원. 카드는 지우지 않고 사용 중지로 바꾼다. */
@Service
public class CorporateCardService {

    private final CorporateCardMapper cardMapper;
    private final UserService userService;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;

    public CorporateCardService(CorporateCardMapper cardMapper, UserService userService, AccountingAccess access,
                                AccountingAuditService auditService) {
        this.cardMapper = cardMapper;
        this.userService = userService;
        this.access = access;
        this.auditService = auditService;
    }

    public List<CorporateCard> findAll() {
        return cardMapper.findAll();
    }

    public CorporateCard getById(Long id) {
        CorporateCard card = cardMapper.findById(id);
        if (card == null) {
            throw new BusinessException("등록되지 않은 카드입니다.");
        }
        return card;
    }

    public List<CorporateCardMapper.Holder> holders(Long cardId) {
        return cardMapper.findHolders(cardId);
    }

    @Transactional
    public void add(String loginId, CorporateCard card) {
        User admin = access.admin(loginId);
        try {
            cardMapper.insert(card);
        } catch (DuplicateKeyException e) {
            throw sameCard();
        }
        auditService.record("CARD", card.getId(), admin.getId(), "카드 등록", null, values(card), null);
    }

    @Transactional
    public void update(String loginId, CorporateCard card) {
        User admin = access.admin(loginId);
        CorporateCard before = getById(card.getId());
        try {
            cardMapper.update(card);
        } catch (DuplicateKeyException e) {
            throw sameCard();
        }
        auditService.record("CARD", card.getId(), admin.getId(), "카드 수정", values(before), values(card), null);
    }

    /** 담당자를 바꾼다. 지금 담당자는 새 담당자가 시작하기 전날까지로 끝낸다. userId가 null이면 담당자를 비운다. */
    @Transactional
    public void changeHolder(String loginId, Long cardId, Long userId, LocalDate startedOn) {
        User admin = access.admin(loginId);
        if (cardMapper.findByIdForUpdate(cardId) == null) {
            throw new BusinessException("등록되지 않은 카드입니다.");
        }
        List<CorporateCardMapper.Holder> holders = cardMapper.findHolders(cardId);
        CorporateCardMapper.Holder last = holders.isEmpty() ? null : holders.getFirst();
        if (last != null && !startedOn.isAfter(last.endedOn() == null ? last.startedOn() : last.endedOn())) {
            throw new BusinessException("이전 담당 기간과 겹칩니다. 마지막 담당 기간보다 뒤의 날짜를 골라주세요.");
        }
        if (last != null && last.endedOn() == null) {
            if (Objects.equals(last.userId(), userId)) {
                throw new BusinessException("이미 지금 담당자입니다.");
            }
            cardMapper.endHolder(last.id(), startedOn.minusDays(1));
        }
        String name = null;
        if (userId != null) {
            name = userService.getById(userId).getName();
            cardMapper.insertHolder(cardId, userId, startedOn);
        }
        auditService.record("CARD", cardId, admin.getId(), "담당자 변경",
                last == null || last.endedOn() != null ? null : Map.of("담당자", last.userName()),
                Map.of("담당자", name == null ? "없음" : name, "시작일", startedOn.toString()), null);
    }

    private Map<String, Object> values(CorporateCard card) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("카드", card.getLabel());
        values.put("구분", card.getCardType().getLabel());
        values.put("사용", card.isActive());
        values.put("발급일", card.getIssuedOn() == null ? null : card.getIssuedOn().toString());
        values.put("비고", card.getMemo());
        return values;
    }

    private BusinessException sameCard() {
        return new BusinessException("같은 카드사에 끝 네 자리가 같은 카드가 이미 있습니다.");
    }
}