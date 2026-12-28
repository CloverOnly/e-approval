package com.company.approval.evidence;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.common.Hashes;
import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.corpcard.AccountingSettingService;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.EvidenceStatus;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.corpcard.TransactionService;
import com.company.approval.file.FileStorage;
import com.company.approval.user.User;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** 영수증 올리기, 지우기, 잇기와 회계 담당자의 요청, 검토. */
@Service
public class EvidenceService {

    private static final int MAX_FILES = 10;

    private final EvidenceMapper evidenceMapper;
    private final EvidenceFileProcessor fileProcessor;
    private final EvidenceMatcher matcher;
    private final TransactionService transactionService;
    private final TransactionMapper transactionMapper;
    private final AccountingSettingService settingService;
    private final FileStorage fileStorage;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;

    public EvidenceService(EvidenceMapper evidenceMapper, EvidenceFileProcessor fileProcessor, EvidenceMatcher matcher,
                           TransactionService transactionService, TransactionMapper transactionMapper,
                           AccountingSettingService settingService, FileStorage fileStorage, AccountingAccess access,
                           AccountingAuditService auditService) {
        this.evidenceMapper = evidenceMapper;
        this.fileProcessor = fileProcessor;
        this.matcher = matcher;
        this.transactionService = transactionService;
        this.transactionMapper = transactionMapper;
        this.settingService = settingService;
        this.fileStorage = fileStorage;
        this.access = access;
        this.auditService = auditService;
    }

    // ---------- 올리기 ----------

    /** 카드 내역에 영수증을 붙인다. 직원은 본인 내역에만, 회계 담당자는 모든 내역에 붙일 수 있다. */
    @Transactional
    public void attach(String loginId, Long transactionId, EvidenceKind kind, List<MultipartFile> files) {
        User user = access.anyone(loginId);
        CardTransaction transaction = transactionService.lockOwn(user, transactionId);
        List<MultipartFile> chosen = files.stream().filter(file -> !file.isEmpty()).toList();
        if (chosen.isEmpty()) {
            throw new BusinessException("영수증 사진이나 PDF를 골라주세요.");
        }
        if (evidenceMapper.countByTransaction(transactionId) + chosen.size() > MAX_FILES) {
            throw new BusinessException("영수증은 한 거래에 " + MAX_FILES + "개까지 올릴 수 있습니다.");
        }
        for (MultipartFile file : chosen) {
            Evidence evidence = store(user, file);
            evidence.setKind(kind);
            evidence.setTransactionId(transactionId);
            evidence.setMatchType("DIRECT");
            evidenceMapper.insert(evidence);
            auditService.record("TRANSACTION", transactionId, user.getId(), "영수증 올리기", null,
                    Map.of("영수증", evidence.getId(), "파일", evidence.getOriginalName(), "sha256", evidence.getSha256()), null);
        }
        transaction.setEvidenceStatus(EvidenceStatus.SUBMITTED);
        transactionMapper.update(transaction);
        evidenceMapper.resolveRequest(transactionId);
    }

    /** 명세서가 아직 없을 때 영수증을 먼저 올린다. 이미 맞는 내역이 있으면 바로 이어진다. 이어졌으면 true다. */
    @Transactional
    public boolean registerEarly(String loginId, Evidence input, MultipartFile file) {
        User user = access.anyone(loginId);
        if (file == null || file.isEmpty()) {
            throw new BusinessException("영수증 사진이나 PDF를 골라주세요.");
        }
        if (input.getUsedOn() == null || input.getAmount() == null || input.getAmount() <= 0) {
            throw new BusinessException("사용일과 금액을 입력해주세요. 나중에 카드 내역과 맞춰 볼 때 씁니다.");
        }
        limit(input.getApprovalNo(), 30, "승인번호");
        limit(input.getMerchantName(), 100, "가맹점");
        limit(input.getPurpose(), 200, "사용 목적");
        Evidence evidence = store(user, file);
        evidence.setKind(input.getKind() == null ? EvidenceKind.CARD_SLIP : input.getKind());
        evidence.setUsedOn(input.getUsedOn());
        evidence.setAmount(input.getAmount());
        evidence.setApprovalNo(input.getApprovalNo());
        evidence.setMerchantName(input.getMerchantName());
        evidence.setPurpose(input.getPurpose());
        evidenceMapper.insert(evidence);
        auditService.record("EVIDENCE", evidence.getId(), user.getId(), "영수증 먼저 올리기", null,
                Map.of("파일", evidence.getOriginalName(), "sha256", evidence.getSha256()), null);

        Long transactionId = matcher.findTransaction(evidence);
        if (transactionId == null) {
            return false;
        }
        matcher.connect(user, evidence, transactionService.lockForChange(transactionId), "AUTO");
        return true;
    }

    private Evidence store(User user, MultipartFile file) {
        EvidenceFileProcessor.StoredFile stored = fileProcessor.process(bytes(file));
        String name = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank() ? "영수증" : file.getOriginalFilename();
        Evidence evidence = new Evidence();
        evidence.setOwnerId(user.getId());
        evidence.setOriginalName(name.substring(0, Math.min(name.length(), 255)));
        evidence.setStoredName(fileStorage.save(stored.content(), stored.extension()));
        evidence.setContentType(stored.contentType());
        evidence.setSizeBytes(stored.content().length);
        evidence.setSha256(Hashes.sha256(stored.content()));
        return evidence;
    }

    // ---------- 조회 ----------

    public List<Evidence> findByTransaction(Long transactionId) {
        return evidenceMapper.findByTransaction(transactionId);
    }

    public List<Evidence> ownWaiting(User user) {
        return evidenceMapper.findWaiting(user.getId());
    }

    public List<Evidence> allWaiting(String loginId) {
        access.accountant(loginId);
        return evidenceMapper.findWaiting(null);
    }

    /** 금액이 같고 날짜가 가까운 영수증. 회계 담당자가 보고 정한다. */
    public List<Evidence> candidates(CardTransaction transaction) {
        return evidenceMapper.findCandidates(transaction.getAmount(), transaction.getUsedOn(), settingService.matchDays(),
                transaction.getUserId());
    }

    /** 올린 사람, 그 거래의 사용자, 회계 담당자만 볼 수 있다. 결재하는 사람은 전표 화면에서 본다. */
    public Evidence viewable(String loginId, Long id) {
        User user = access.anyone(loginId);
        Evidence evidence = evidenceMapper.findById(id);
        if (evidence != null) {
            if (user.isAccountant() || evidence.getOwnerId().equals(user.getId())) {
                return evidence;
            }
            CardTransaction transaction = evidence.getTransactionId() == null ? null
                    : transactionMapper.findById(evidence.getTransactionId());
            if (transaction != null && Objects.equals(transaction.getUserId(), user.getId())) {
                return evidence;
            }
        }
        throw notFound();
    }

    public byte[] read(Evidence evidence) {
        return fileStorage.read(evidence.getStoredName());
    }

    // ---------- 직원 ----------

    /** 목록에서만 뺀다. 파일과 지운 기록은 남는다. */
    @Transactional
    public Long remove(String loginId, Long id, String reason) {
        User user = access.anyone(loginId);
        Evidence seen = viewable(loginId, id);
        if (!user.isAccountant() && !seen.getOwnerId().equals(user.getId())) {
            throw new BusinessException("본인이 올린 영수증만 지울 수 있습니다.");
        }
        CardTransaction transaction = seen.getTransactionId() == null ? null
                : transactionService.lockOwn(user, seen.getTransactionId());
        Evidence evidence = lock(id);
        if (!Objects.equals(evidence.getTransactionId(), seen.getTransactionId())) {
            throw new BusinessException("그사이 바뀐 영수증입니다. 다시 확인해주세요.");
        }
        limit(reason, 500, "사유");
        evidenceMapper.remove(id, user.getId(), reason);
        if (transaction != null) {
            afterDetach(transaction);
        }
        auditService.record(transaction == null ? "EVIDENCE" : "TRANSACTION", transaction == null ? id : transaction.getId(),
                user.getId(), "영수증 지우기", Map.of("영수증", id, "파일", evidence.getOriginalName()), null, reason);
        return evidence.getTransactionId();
    }

    @Transactional
    public void reportLost(String loginId, Long transactionId, String reason) {
        User user = access.anyone(loginId);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("분실 사유를 적어주세요.");
        }
        limit(reason, 500, "분실 사유");
        CardTransaction transaction = transactionService.lockOwn(user, transactionId);
        if (evidenceMapper.countByTransaction(transactionId) > 0) {
            throw new BusinessException("올린 영수증이 있습니다. 잘못 올린 것이면 먼저 지워주세요.");
        }
        transaction.setLostReason(reason.strip());
        transaction.setEvidenceStatus(EvidenceStatus.LOST);
        transactionMapper.update(transaction);
        evidenceMapper.resolveRequest(transactionId);
        auditService.record("TRANSACTION", transactionId, user.getId(), "분실 사유 등록", null, null, reason);
    }

    private void afterDetach(CardTransaction transaction) {
        if (evidenceMapper.countByTransaction(transaction.getId()) == 0) {
            transaction.setEvidenceStatus(transaction.getLostReason() == null ? EvidenceStatus.NONE : EvidenceStatus.LOST);
            transactionMapper.update(transaction);
        }
    }

    // ---------- 회계 담당자 ----------

    @Transactional
    public void link(String loginId, Long transactionId, Long evidenceId) {
        User user = access.accountant(loginId);
        CardTransaction transaction = transactionService.lockForChange(transactionId);
        Evidence evidence = lock(evidenceId);
        if (evidence.getTransactionId() != null) {
            throw new BusinessException("이미 다른 내역에 연결된 영수증입니다.");
        }
        matcher.connect(user, evidence, transaction, "MANUAL");
    }

    @Transactional
    public void unlink(String loginId, Long evidenceId, String reason) {
        User user = access.accountant(loginId);
        Evidence seen = viewable(loginId, evidenceId);
        if (seen.getTransactionId() == null) {
            throw new BusinessException("연결되지 않은 영수증입니다.");
        }
        CardTransaction transaction = transactionService.lockForChange(seen.getTransactionId());
        lock(evidenceId);
        evidenceMapper.unlink(evidenceId);
        afterDetach(transaction);
        auditService.record("TRANSACTION", transaction.getId(), user.getId(), "영수증 연결 풀기",
                Map.of("영수증", evidenceId, "파일", seen.getOriginalName()), null, reason);
    }

    /** 영수증이 없는 내역을 골라 제출을 요청한다. 직원의 홈과 내 카드 내역에 나타난다. 요청한 건수를 돌려준다. */
    @Transactional
    public int requestSubmission(String loginId, List<Long> ids, String message) {
        User user = access.accountant(loginId);
        limit(message, 500, "요청 내용");
        int sent = 0;
        for (Long id : sorted(ids)) {
            CardTransaction transaction = transactionService.lockForChange(id);
            if (!transaction.isEvidenceNeeded() || transaction.getEvidenceStatus() != EvidenceStatus.NONE) {
                continue;   // 이미 낸 사람에게 다시 요청하지 않는다
            }
            if (transaction.getUserId() == null) {
                throw new BusinessException(transaction.getUsedOn() + " " + Objects.toString(transaction.getMerchantName(), "")
                        + " 내역은 사용자를 먼저 정해주세요.");
            }
            evidenceMapper.openRequest(id, "SUBMIT", message, user.getId());
            auditService.record("TRANSACTION", id, user.getId(), "영수증 제출 요청", null, null, message);
            sent++;
        }
        return sent;
    }

    @Transactional
    public void requestSupplement(String loginId, Long id, String message) {
        User user = access.accountant(loginId);
        if (message == null || message.isBlank()) {
            throw new BusinessException("무엇을 보완해야 하는지 적어주세요.");
        }
        limit(message, 500, "보완 내용");
        CardTransaction transaction = transactionService.lockForChange(id);
        if (transaction.getUserId() == null) {
            throw new BusinessException("사용자를 먼저 정해주세요.");
        }
        transaction.setEvidenceStatus(EvidenceStatus.SUPPLEMENT);
        transactionMapper.update(transaction);
        evidenceMapper.openRequest(id, "SUPPLEMENT", message.strip(), user.getId());
        auditService.record("TRANSACTION", id, user.getId(), "보완 요청", null, null, message);
    }

    /** 검토를 마친다. 영수증이나 분실 사유가 없는 내역은 마칠 수 없다. 적격증빙 여부는 바꾸지 않는다. */
    @Transactional
    public int review(String loginId, List<Long> ids) {
        User user = access.accountant(loginId);
        int reviewed = 0;
        for (Long id : sorted(ids)) {
            CardTransaction transaction = transactionService.lockForChange(id);
            if (transaction.getEvidenceStatus() == EvidenceStatus.REVIEWED || !transaction.isEvidenceNeeded()) {
                continue;
            }
            if (transaction.getEvidenceCount() == 0 && transaction.getLostReason() == null) {
                throw new BusinessException(transaction.getUsedOn() + " " + Objects.toString(transaction.getMerchantName(), "")
                        + " 내역에는 영수증이나 분실 사유가 없어 검토를 마칠 수 없습니다.");
            }
            EvidenceStatus before = transaction.getEvidenceStatus();
            transaction.setEvidenceStatus(EvidenceStatus.REVIEWED);
            transactionMapper.update(transaction);
            evidenceMapper.resolveRequest(id);
            auditService.record("TRANSACTION", id, user.getId(), "증빙 검토 완료", Map.of("상태", before.getLabel()),
                    Map.of("상태", EvidenceStatus.REVIEWED.getLabel()), null);
            reviewed++;
        }
        return reviewed;
    }

    private List<Long> sorted(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("먼저 내역을 골라주세요.");
        }
        return ids.stream().distinct().sorted().toList();
    }

    private Evidence lock(Long id) {
        Evidence evidence = evidenceMapper.findByIdForUpdate(id);
        if (evidence == null) {
            throw new BusinessException("이미 지워진 영수증입니다.");
        }
        return evidence;
    }

    private void limit(String text, int length, String name) {
        if (text != null && text.length() > length) {
            throw new BusinessException(name + "은(는) " + length + "자까지 쓸 수 있습니다.");
        }
    }

    private byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("파일을 받지 못했습니다. 다시 올려주세요.");
        }
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}