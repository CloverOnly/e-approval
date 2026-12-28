package com.company.approval.corpcard.statement;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.closing.PeriodGuard;
import com.company.approval.common.BusinessException;
import com.company.approval.common.Hashes;
import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.corpcard.CardNumbers;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.CardType;
import com.company.approval.corpcard.CorporateCard;
import com.company.approval.corpcard.CorporateCardMapper;
import com.company.approval.corpcard.TransactionKind;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.evidence.EvidenceMatcher;
import com.company.approval.file.FileStorage;
import com.company.approval.user.User;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

/** 명세서 올리기 → 열 확인과 미리보기 → 등록. 등록하기 전에는 카드 내역이 생기지 않는다. */
@Service
public class StatementService {

    private static final Set<String> EXTENSIONS = Set.of("xlsx", "xls", "csv", "pdf");

    private final StatementMapper statementMapper;
    private final StatementReader reader;
    private final StatementParser parser;
    private final CorporateCardMapper cardMapper;
    private final TransactionMapper transactionMapper;
    private final EvidenceMatcher evidenceMatcher;
    private final PeriodGuard periodGuard;
    private final FileStorage fileStorage;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;
    private final JsonMapper json;

    public StatementService(StatementMapper statementMapper, StatementReader reader, StatementParser parser,
                            CorporateCardMapper cardMapper, TransactionMapper transactionMapper,
                            EvidenceMatcher evidenceMatcher, PeriodGuard periodGuard, FileStorage fileStorage,
                            AccountingAccess access, AccountingAuditService auditService, JsonMapper json) {
        this.statementMapper = statementMapper;
        this.reader = reader;
        this.parser = parser;
        this.cardMapper = cardMapper;
        this.transactionMapper = transactionMapper;
        this.evidenceMatcher = evidenceMatcher;
        this.periodGuard = periodGuard;
        this.fileStorage = fileStorage;
        this.access = access;
        this.auditService = auditService;
        this.json = json;
    }

    /** 미리보기 화면에 필요한 내용. table은 열을 고를 때 보여줄 원본이다. */
    public record Preview(CardStatement statement, StatementMapping mapping, List<List<String>> table,
                          List<StatementParser.Row> rows) {

        public long count(String result) { return rows.stream().filter(row -> row.result().equals(result)).count(); }

        /** 이미 있는 내역까지 더해야 명세서에 적힌 합계와 비교할 수 있다. */
        public long total() {
            return rows.stream().filter(row -> row.transaction() != null).mapToLong(row -> row.transaction().getAmount()).sum();
        }

        public int columnCount() { return table.stream().mapToInt(List::size).max().orElse(0); }
    }

    public List<CardStatement> findAll() {
        return statementMapper.findAll();
    }

    @Transactional
    public Long upload(String loginId, String issuer, Long declaredTotal, MultipartFile file) {
        User user = access.accountant(loginId);
        if (issuer == null || issuer.length() > 30) {
            throw new BusinessException("카드사를 30자 안으로 입력해주세요.");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (file.isEmpty() || !EXTENSIONS.contains(extension)) {
            throw new BusinessException("엑셀(xlsx, xls), CSV, PDF 파일을 골라주세요.");
        }
        byte[] content = bytes(file);
        String sha256 = Hashes.sha256(content);
        CardStatement same = statementMapper.findImported(sha256);
        if (same != null) {
            throw new BusinessException("이미 등록한 파일입니다: " + same.getOriginalName());
        }
        List<List<String>> table = reader.read(content, extension);
        if (table.stream().flatMap(List::stream).anyMatch(CardNumbers::containsFullNumber)) {
            throw new BusinessException(StatementReader.FULL_NUMBER);
        }

        CardStatement statement = new CardStatement();
        statement.setIssuer(issuer);
        statement.setOriginalName(name.substring(Math.max(0, name.length() - 255)));
        statement.setStoredName(fileStorage.save(content, extension));
        statement.setSha256(sha256);
        statement.setMapping(json.writeValueAsString(initialMapping(issuer, table)));
        statement.setDeclaredTotal(declaredTotal);
        statement.setUploadedBy(user.getId());
        statementMapper.insert(statement);
        for (int i = 0; i < table.size(); i++) {
            statementMapper.insertRow(statement.getId(), i + 1, json.writeValueAsString(table.get(i)));
        }
        auditService.record("STATEMENT", statement.getId(), user.getId(), "명세서 올리기", null,
                Map.of("파일", statement.getOriginalName(), "카드사", issuer, "sha256", sha256), null);
        return statement.getId();
    }

    private StatementMapping initialMapping(String issuer, List<List<String>> table) {
        String saved = statementMapper.findFormat(issuer);
        if (saved != null) {
            StatementMapping mapping = json.readValue(saved, StatementMapping.class);
            if (mapping.fits(table)) {
                return mapping;
            }
        }
        return StatementMapping.guess(table);
    }

    public Preview preview(Long id) {
        return preview(getById(id));
    }

    private Preview preview(CardStatement statement) {
        StatementMapping mapping = json.readValue(statement.getMapping(), StatementMapping.class);
        List<StatementMapper.RawRow> raw = statementMapper.findRows(statement.getId());
        List<List<String>> table = raw.stream().map(row -> Arrays.asList(json.readValue(row.cells(), String[].class))).toList();
        if (!statement.isPreview()) {
            List<StatementParser.Row> done = new ArrayList<>();
            for (int i = 0; i < raw.size(); i++) {
                if (raw.get(i).result() != null) {
                    done.add(new StatementParser.Row(raw.get(i).rowNo(), table.get(i), raw.get(i).result(), raw.get(i).message(), null));
                }
            }
            return new Preview(statement, mapping, table, done);
        }
        LocalDate uploadedOn = statement.getUploadedAt().atZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDate();
        List<StatementParser.Row> rows = parser.parse(table, mapping, cardMapper.findAll(), statement.getIssuer(), uploadedOn).stream()
                .map(row -> row.transaction() != null && transactionMapper.existsKey(row.transaction().getDedupeKey())
                        ? row.as("DUPLICATE", "이미 등록한 거래입니다.") : row).toList();
        return new Preview(statement, mapping, table, rows);
    }

    @Transactional
    public void saveMapping(String loginId, Long id, StatementMapping mapping, Long declaredTotal) {
        access.accountant(loginId);
        CardStatement statement = lockPreview(id);
        int rows = statementMapper.findRows(id).size();
        if (mapping.headerRow() < 0 || mapping.headerRow() >= rows) {
            throw new BusinessException("제목 줄 번호를 다시 확인해주세요.");
        }
        if (mapping.columns().values().stream().distinct().count() != mapping.columns().size()) {
            throw new BusinessException("한 열을 두 항목에 쓸 수 없습니다.");
        }
        statementMapper.updateMapping(statement.getId(), json.writeValueAsString(mapping), declaredTotal);
    }

    /** 정상인 줄만 등록한다. 오류가 있는 줄을 빼려면 이유를 적어야 한다. */
    @Transactional
    public int register(String loginId, Long id, String skipReason) {
        User user = access.accountant(loginId);
        CardStatement statement = lockPreview(id);
        Preview preview = preview(statement);
        for (StatementField field : List.of(StatementField.USED_ON, StatementField.AMOUNT)) {
            if (!preview.mapping().columns().containsKey(field)) {
                throw new BusinessException(field.getLabel() + " 열을 골라주세요.");
            }
        }
        List<CardTransaction> ready = preview.rows().stream().filter(row -> row.result().equals("OK"))
                .map(StatementParser.Row::transaction)
                // 같은 파일 안의 취소가 원래 거래를 찾을 수 있게 승인을 먼저 넣는다
                .sorted(Comparator.comparing(t -> t.getKind() != TransactionKind.APPROVAL)).toList();
        if (ready.isEmpty()) {
            throw new BusinessException("새로 등록할 내역이 없습니다.");
        }
        if (preview.count("ERROR") > 0 && (skipReason == null || skipReason.isBlank())) {
            throw new BusinessException("오류가 있는 줄이 있습니다. 고쳐서 다시 올리거나, 빼고 등록하는 이유를 적어주세요.");
        }
        periodGuard.requireOpen(ready.stream().map(CardTransaction::getUsedOn).toList());
        try {
            ready.forEach(transaction -> insert(statement, transaction));
            preview.rows().forEach(row -> statementMapper.updateRow(id, row.rowNo(), row.result(), row.message()));
            statementMapper.finish(id, preview.total(), ready.size(), preview.count("ERROR") > 0 ? skipReason : null);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("그사이 같은 내역이 등록되었습니다. 미리보기를 다시 확인해주세요.");
        }
        statementMapper.saveFormat(statement.getIssuer(), statement.getMapping());
        ready.forEach(transaction -> evidenceMatcher.matchTransaction(user, transaction.getId()));
        auditService.record("STATEMENT", id, user.getId(), "명세서 등록", null,
                Map.of("등록", ready.size(), "중복", preview.count("DUPLICATE"), "오류", preview.count("ERROR"),
                        "합계", preview.total()), skipReason);
        return ready.size();
    }

    private void insert(CardStatement statement, CardTransaction transaction) {
        transaction.setStatementId(statement.getId());
        if (transaction.getKind() == TransactionKind.APPROVAL) {
            transaction.setUserId(userOn(transaction));
        } else {
            connectOriginal(transaction);
        }
        transactionMapper.insert(transaction);
    }

    /** 공용카드는 담당자가 쓴 것이라고 볼 수 없어 비워 두고 회계 담당자가 정한다. */
    private Long userOn(CardTransaction transaction) {
        CorporateCard card = cardMapper.findById(transaction.getCardId());
        return card.getCardType() == CardType.SHARED ? null : cardMapper.findHolderOn(card.getId(), transaction.getUsedOn());
    }

    /** 원래 거래가 하나로 정해질 때만 잇고, 사용자와 계정과목도 원래 거래를 따른다. */
    private void connectOriginal(CardTransaction cancel) {
        List<CardTransaction> originals = cancel.getApprovalNo() == null ? List.of()
                : transactionMapper.findOriginals(cancel.getCardId(), cancel.getApprovalNo(), cancel.getUsedOn());
        if (originals.size() != 1) {
            cancel.setUserId(userOn(cancel));
            return;
        }
        CardTransaction original = originals.getFirst();
        cancel.setOriginalId(original.getId());
        cancel.setKind(-cancel.getAmount() < original.getAmount() ? TransactionKind.PARTIAL_CANCEL : TransactionKind.CANCEL);
        cancel.setUserId(original.getUserId());
        cancel.setPurpose(original.getPurpose());
        cancel.setVendorName(original.getVendorName());
        cancel.setAccountName(original.getAccountName());
        cancel.setVatStatus(original.getVatStatus());
    }

    /** 등록한 뒤에 합계를 확인했을 때 고친다. */
    @Transactional
    public void changeDeclaredTotal(String loginId, Long id, Long declaredTotal) {
        User user = access.accountant(loginId);
        CardStatement statement = lock(id);
        periodGuard.requireOpen(transactionMapper.findByStatement(id).stream().map(CardTransaction::getUsedOn).toList());
        statementMapper.updateDeclaredTotal(id, declaredTotal);
        auditService.record("STATEMENT", id, user.getId(), "명세서 합계 변경",
                java.util.Collections.singletonMap("합계", statement.getDeclaredTotal()),
                java.util.Collections.singletonMap("합계", declaredTotal), null);
    }

    /** 등록하지 않고 그만둔다. */
    @Transactional
    public void discard(String loginId, Long id) {
        User user = access.accountant(loginId);
        lockPreview(id);
        statementMapper.cancel(id);
        auditService.record("STATEMENT", id, user.getId(), "올린 명세서 취소", null, null, null);
    }

    /** 열을 잘못 골라 등록했을 때 되돌린다. 아직 아무도 손대지 않은 내역만 지울 수 있고 원본 파일은 남는다. */
    @Transactional
    public void undo(String loginId, Long id, String reason) {
        User user = access.accountant(loginId);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("되돌리는 이유를 적어주세요.");
        }
        CardStatement statement = lock(id);
        if (!statement.isImported()) {
            throw new BusinessException("등록한 명세서가 아닙니다.");
        }
        List<CardTransaction> transactions = transactionMapper.findByStatement(id);
        periodGuard.requireOpen(transactions.stream().map(CardTransaction::getUsedOn).toList());
        transactionMapper.lock(transactions.stream().map(CardTransaction::getId).toList());
        if (statementMapper.countTouched(id) > 0) {
            throw new BusinessException("영수증, 전표, 요청이 있거나 이미 고친 내역이 있어 되돌릴 수 없습니다.");
        }
        transactionMapper.delete(id);
        statementMapper.cancel(id);
        auditService.record("STATEMENT", id, user.getId(), "명세서 등록 되돌리기",
                Map.of("지운 내역", transactions.stream().map(CardTransaction::getDedupeKey).toList()), null, reason);
    }

    public byte[] original(CardStatement statement) {
        return fileStorage.read(statement.getStoredName());
    }

    public CardStatement getById(Long id) {
        CardStatement statement = statementMapper.findById(id);
        if (statement == null) {
            throw new BusinessException("없는 명세서입니다.");
        }
        return statement;
    }

    private CardStatement lock(Long id) {
        CardStatement statement = statementMapper.findByIdForUpdate(id);
        if (statement == null) {
            throw new BusinessException("없는 명세서입니다.");
        }
        return statement;
    }

    private CardStatement lockPreview(Long id) {
        CardStatement statement = lock(id);
        if (!statement.isPreview()) {
            throw new BusinessException("이미 등록했거나 취소한 명세서입니다.");
        }
        return statement;
    }

    private byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("파일을 받지 못했습니다. 다시 올려주세요.");
        }
    }
}