package com.company.approval.document;

import com.company.approval.approval.ApprovalMapper;
import com.company.approval.attachment.Attachment;
import com.company.approval.attachment.AttachmentService;
import com.company.approval.audit.AuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.line.LineMapper;
import com.company.approval.receipt.Receipt;
import com.company.approval.receipt.ReceiptMapper;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** 문서 6종이 함께 쓰는 흐름: 임시저장, 상신, 회수, 복사, 조회. 승인과 반려는 ApprovalService에 있다. */
@Service
public class DocumentService {

    private static final int TITLE_LENGTH = 300;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final DocumentMapper documentMapper;
    private final ApprovalMapper approvalMapper;
    private final AttachmentService attachmentService;
    private final LineMapper lineMapper;
    private final ReceiptMapper receiptMapper;
    private final UserService userService;
    private final AuditService auditService;
    private final Map<DocumentType, DocumentDetailService<DocumentForm>> details = new EnumMap<>(DocumentType.class);

    /** Spring이 DocumentDetailService를 구현한 클래스를 모두 찾아 목록으로 넣어준다. */
    @SuppressWarnings("unchecked")   // 종류와 폼의 짝은 type()으로 맞춘다
    public DocumentService(DocumentMapper documentMapper, ApprovalMapper approvalMapper,
                           AttachmentService attachmentService, LineMapper lineMapper, ReceiptMapper receiptMapper,
                           UserService userService, AuditService auditService,
                           List<DocumentDetailService<?>> detailServices) {
        this.documentMapper = documentMapper;
        this.approvalMapper = approvalMapper;
        this.attachmentService = attachmentService;
        this.lineMapper = lineMapper;
        this.receiptMapper = receiptMapper;
        this.userService = userService;
        this.auditService = auditService;
        detailServices.forEach(d -> details.put(d.type(), (DocumentDetailService<DocumentForm>) d));
    }

    // ---------- 작성 ----------

    public DocumentForm emptyForm(DocumentType type) {
        DocumentForm form = details.get(type).emptyForm();
        form.setWrittenOn(null);   // 화면에서 작성일을 지우고 보냈는지 알 수 있게 비워 둔다
        return form;
    }

    public DocumentForm newForm(DocumentType type) {
        return details.get(type).newForm();
    }

    /** 임시저장한다. id가 없으면 새 문서를 만든다. */
    @Transactional
    public Long saveDraft(String loginId, DocumentType type, Long id, DocumentForm form, List<MultipartFile> photos) {
        User writer = userService.getByLoginId(loginId);
        Long savedId = write(writer, type, id, form, photos).getId();
        auditService.record(savedId, writer.getId(), "임시저장");
        return savedId;
    }

    /** 저장과 상신을 한 번에 한다. 중간에 실패하면 저장도 취소된다. */
    @Transactional
    public Long submit(String loginId, DocumentType type, Long id, DocumentForm form, List<MultipartFile> photos) {
        User writer = userService.getByLoginId(loginId);
        Document document = write(writer, type, id, form, photos);
        details.get(type).checkBeforeSubmit(form);
        details.get(type).checkLinks(document.getId(), form);

        String docNo = document.getDocNo();
        if (docNo == null) {   // 반려나 회수 뒤에 다시 올리면 처음 번호를 그대로 쓴다
            docNo = nextDocNo(type, document.getWrittenOn().getYear());
        }
        boolean receiving = receiptMapper.existsReceiver();
        // 고쳐서 다시 올리면 내용이 달라졌으므로 처음부터 다시 접수한다
        receiptMapper.deleteByDocument(document.getId());
        User approver = lineMapper.findApprover(type);
        documentMapper.submit(document.getId(), docNo,
                receiving ? DocumentStatus.RECEIVING : DocumentStatus.PENDING,
                approver == null ? null : approver.getId(), needsApproval(type, receiving));
        auditService.record(document.getId(), writer.getId(), "상신");
        return document.getId();
    }

    /** 승인 없음으로 정했어도 접수할 사람이 없으면 사장님에게 보낸다. 아무도 보지 않고 끝나는 문서를 막기 위해서다. */
    private boolean needsApproval(DocumentType type, boolean receiving) {
        return !receiving || !lineMapper.isWithoutApproval(type);
    }

    private Document write(User writer, DocumentType type, Long id, DocumentForm form, List<MultipartFile> photos) {
        DocumentDetailService<DocumentForm> detail = details.get(type);
        form.removeEmptyLines();
        detail.calculate(writer.getId(), form);

        Document document = id == null ? new Document() : lockForEdit(writer, type, id, form.getVersion());
        fillCommon(document, writer, type, form);
        if (id == null) {
            documentMapper.insert(document);
        } else if (documentMapper.updateContent(document) != 1) {
            throw new BusinessException("지금은 고칠 수 없는 문서입니다.");
        }
        detail.save(document.getId(), form);
        attachmentService.remove(document.getId(), form.getRemovePhotoIds());
        attachmentService.add(document.getId(), photos);
        return document;
    }

    private Document lockForEdit(User writer, DocumentType type, Long id, int version) {
        Document document = lockOwn(writer, id);
        if (document.getDocType() != type) {
            throw notFound();
        }
        if (!document.isEditable()) {
            throw new BusinessException(document.getStatus().getLabel() + " 상태인 문서는 고칠 수 없습니다.");
        }
        if (document.getVersion() != version) {
            throw new BusinessException("다른 창에서 먼저 고친 문서입니다. 문서함에서 다시 열어주세요.");
        }
        return document;
    }

    private void fillCommon(Document document, User writer, DocumentType type, DocumentForm form) {
        String title = form.summary().strip();
        document.setDocType(type);
        document.setWriterId(writer.getId());
        document.setWriterName(writer.getName());
        document.setWriterPosition(writer.getPositionName());
        document.setWrittenOn(form.getWrittenOn());
        document.setTotalAmount(form.getTotal());
        document.setTitle(title.substring(0, Math.min(title.length(), TITLE_LENGTH)));
    }

    private String nextDocNo(DocumentType type, int year) {
        return "%s-%d-%03d".formatted(type.getPrefix(), year, documentMapper.nextNumber(type, year));
    }

    // ---------- 회수, 복사 ----------

    /** 접수나 결재를 기다리는 문서를 작성 중으로 되돌린다. */
    @Transactional
    public Document recall(String loginId, Long id) {
        User writer = userService.getByLoginId(loginId);
        Document document = lockOwn(writer, id);
        if (documentMapper.changeStatus(id, DocumentStatus.RECEIVING, DocumentStatus.DRAFT) != 1
                && documentMapper.changeStatus(id, DocumentStatus.PENDING, DocumentStatus.DRAFT) != 1) {
            throw new BusinessException("이미 처리된 문서라 취소할 수 없습니다.");
        }
        auditService.record(id, writer.getId(), "회수");
        return document;
    }

    /** 승인된 문서는 고칠 수 없으므로 내용과 사진을 복사해 새 문서로 만든다. */
    @Transactional
    public Document copy(String loginId, Long id) {
        User writer = userService.getByLoginId(loginId);
        Document source = lockOwn(writer, id);
        details.get(source.getDocType()).checkBeforeCopy(id);
        DocumentForm form = details.get(source.getDocType()).load(id);
        form.setWrittenOn(LocalDate.now());
        Document copy = write(writer, source.getDocType(), null, form, List.of());
        attachmentService.copy(id, copy.getId());
        auditService.record(copy.getId(), writer.getId(), "복사해서 작성");
        return copy;
    }

    /** 승인이나 마지막 접수로 결재가 끝났을 때 ApprovalService가 부른다. */
    @Transactional
    public void afterApproved(Document document, Long userId) {
        details.get(document.getDocType()).afterApproved(document.getId(), userId);
    }

    // ---------- 조회 ----------

    /** 작성자 본인, 사장님, 접수 권한이 있는 사람만 볼 수 있다. 전표는 회계 담당자도 본다. 사장님과 접수자에게도 아직 올리지 않은 남의 문서는 보이지 않는다. */
    public DocumentView view(String loginId, Long id) {
        User viewer = userService.getByLoginId(loginId);
        Document document = documentMapper.findById(id);
        if (document == null || !canView(viewer, document)) {
            throw notFound();
        }
        return load(document);
    }

    public DocumentView viewForEdit(String loginId, DocumentType type, Long id) {
        DocumentView view = view(loginId, id);
        Document document = view.document();
        if (!document.getWriterId().equals(userService.getByLoginId(loginId).getId())
                || document.getDocType() != type) {
            throw notFound();
        }
        if (!document.isEditable()) {
            throw new BusinessException(document.getStatus().getLabel() + " 상태인 문서는 고칠 수 없습니다.");
        }
        view.form().setVersion(document.getVersion());
        return view;
    }

    /** 이미 권한을 확인하고 잠근 문서를 읽을 때 쓴다. */
    public DocumentView load(Document document) {
        List<Receipt> receipts;
        if (document.getStatus() == DocumentStatus.DRAFT) {
            boolean receiving = receiptMapper.existsReceiver();
            receipts = blankReceipt(receiving);
            document.setNeedsApproval(needsApproval(document.getDocType(), receiving));
        } else {
            receipts = new ArrayList<>(receiptMapper.findByDocument(document.getId()));
            receipts.addAll(blankReceipt(document.isReceiving()));
        }
        DocumentForm form = details.get(document.getDocType()).load(document.getId());
        form.setWrittenOn(document.getWrittenOn());
        return new DocumentView(document, form, attachmentService.findByDocument(document.getId()),
                approvalMapper.findLatest(document.getId()), receipts);
    }

    /** 저장하지 않고 A4 미리보기에 쓸 내용만 만든다. */
    public DocumentView preview(String loginId, DocumentType type, Long id, DocumentForm form) {
        User writer = userService.getByLoginId(loginId);
        List<Attachment> photos = List.of();
        Document document = new Document();
        if (id != null) {
            DocumentView saved = viewForEdit(loginId, type, id);
            document.setDocNo(saved.document().getDocNo());
            photos = saved.photos().stream().filter(p -> !form.getRemovePhotoIds().contains(p.getId())).toList();
        }
        details.get(type).calculate(writer.getId(), form);
        fillCommon(document, writer, type, form);
        boolean receiving = receiptMapper.existsReceiver();
        document.setNeedsApproval(needsApproval(type, receiving));
        return new DocumentView(document, form, photos, null, blankReceipt(receiving));
    }

    /** 앞으로 접수할 문서면 결재란에 빈 접수자 칸을 하나 보여준다. */
    private List<Receipt> blankReceipt(boolean receiving) {
        return receiving ? List.of(new Receipt()) : List.of();
    }

    public DocumentPage search(String loginId, DocumentSearch search, boolean decidedOnly) {
        User viewer = userService.getByLoginId(loginId);
        return findPage(search, viewer, viewer.isCeo(), decidedOnly, false);
    }

    record Archive(DocumentPage page, Map<DocumentStatus, Long> statusCounts, long total) {}

    /** 상태별 건수도 문서함과 같은 권한, 종류, 작성일, 검색어를 기준으로 센다. */
    Archive archive(User viewer, DocumentSearch search, boolean seesAll) {
        DocumentPage page = findPage(search, viewer, seesAll, false, false);
        Map<DocumentStatus, Long> counts = statusCounts(search, viewer, seesAll);
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new Archive(page, counts, total);
    }

    public Map<DocumentStatus, Long> ownStatusCounts(User viewer) {
        return statusCounts(new DocumentSearch(), viewer, false);
    }

    private Map<DocumentStatus, Long> statusCounts(DocumentSearch search, User viewer, boolean seesAll) {
        Map<DocumentStatus, Long> counts = new EnumMap<>(DocumentStatus.class);
        for (DocumentMapper.StatusCount row : documentMapper.countByStatus(search, viewer.getId(), seesAll)) {
            counts.put(row.status(), row.total());
        }
        return counts;
    }

    public record MonthlyTotal(YearMonth month, long total) {}

    /** 이번 달까지 최근 몇 달의 상신 건수. 사장님은 전체 문서, 나머지는 본인 문서를 센다. 없는 달은 0으로 채운다. */
    public List<MonthlyTotal> monthlySubmitted(User viewer, int months) {
        YearMonth first = YearMonth.now(SEOUL).minusMonths(months - 1L);
        Map<String, Long> totals = new HashMap<>();
        documentMapper.countByMonth(viewer.getId(), viewer.isCeo(),
                        first.atDay(1).atStartOfDay(SEOUL).toOffsetDateTime())
                .forEach(row -> totals.put(row.month(), row.total()));
        return IntStream.range(0, months).mapToObj(first::plusMonths)
                .map(month -> new MonthlyTotal(month, totals.getOrDefault(month.toString(), 0L)))
                .toList();
    }

    /** 이 사장님이 결재할 문서. 결재라인에서 다른 사장님을 정한 문서는 나오지 않는다. */
    public DocumentPage searchWaiting(String loginId, DocumentSearch search) {
        User viewer = userService.getByLoginId(loginId);
        return findPage(search, viewer, viewer.isCeo(), false, true);
    }

    /** 신청서 메뉴의 목록. 사장님에게도 남의 문서는 빼고 본인이 쓴 것만 보여준다. */
    public DocumentPage searchMine(String loginId, DocumentSearch search) {
        return findPage(search, userService.getByLoginId(loginId), false, false, false);
    }

    private DocumentPage findPage(DocumentSearch search, User viewer, boolean seesAll, boolean decidedOnly,
                                  boolean waitingOnly) {
        return toPage(documentMapper.search(search, viewer.getId(), seesAll, decidedOnly, waitingOnly, false,
                DocumentSearch.PAGE_SIZE + 1));
    }

    public List<Document> recentSubmitted(User viewer, int limit) {
        return documentMapper.search(new DocumentSearch(), viewer.getId(), false, false, false, true, limit);
    }

    public List<Document> recentWaiting(User viewer, int limit) {
        return viewer.isCeo()
                ? documentMapper.search(new DocumentSearch(), viewer.getId(), true, false, true, false, limit)
                : List.of();
    }

    public List<Document> recentReceiving(User viewer, int limit) {
        return viewer.isReceiver() ? documentMapper.searchReceiving(new DocumentSearch(), limit) : List.of();
    }

    /** 접수할 문서. 빠뜨리지 않게 작성일 조건과 건수 제한 없이 모두 보여준다. */
    public DocumentPage searchReceiving(DocumentSearch search) {
        return new DocumentPage(documentMapper.searchReceiving(search, null), false);
    }

    /** 접수를 마친 문서. */
    public DocumentPage searchReceived(DocumentSearch search) {
        return toPage(documentMapper.searchReceived(search, DocumentSearch.PAGE_SIZE + 1));
    }

    /** 한 건 더 읽어 온 목록에서 다음 쪽이 있는지 알아낸다. */
    private DocumentPage toPage(List<Document> found) {
        boolean hasNext = found.size() > DocumentSearch.PAGE_SIZE;
        return new DocumentPage(hasNext ? found.subList(0, DocumentSearch.PAGE_SIZE) : found, hasNext);
    }

    public int countPending(Long ceoId) {
        return documentMapper.countPending(ceoId);
    }

    private boolean canView(User viewer, Document document) {
        if (document.getWriterId().equals(viewer.getId())) {
            return true;
        }
        return document.getStatus() != DocumentStatus.DRAFT
                && (viewer.isCeo() || viewer.isAccountant() && document.getDocType().isVoucher() || viewer.isReceiver()
                        && (document.isReceiving() || !receiptMapper.findByDocument(document.getId()).isEmpty()));
    }

    private Document lockOwn(User writer, Long id) {
        Document document = documentMapper.findByIdForUpdate(id);
        if (document == null || !document.getWriterId().equals(writer.getId())) {
            throw notFound();
        }
        return document;
    }

    /** 권한이 없을 때도 "없음"으로 답해 문서가 있다는 사실을 알리지 않는다. */
    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
