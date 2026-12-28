package com.company.approval.closing;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.common.Formats;
import com.company.approval.common.Hashes;
import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.corpcard.TransactionSearch;
import com.company.approval.corpcard.VatStatus;
import com.company.approval.corpcard.statement.StatementService;
import com.company.approval.corpcard.voucher.CardVoucherMapper;
import com.company.approval.corpcard.voucher.CardVoucherService;
import com.company.approval.corpcard.voucher.VoucherBundleService;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.evidence.Evidence;
import com.company.approval.evidence.EvidenceMapper;
import com.company.approval.evidence.EvidenceService;
import com.company.approval.user.User;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 한 달의 전표, 증빙, 명세서와 목록을 세무사무실에 낼 파일로 묶는다. 승인된 전표만 넣는다. */
@Service
public class TaxExportService {

    private static final int ALL = 100_000;

    private final PeriodMapper periodMapper;
    private final PeriodService periodService;
    private final TransactionMapper transactionMapper;
    private final EvidenceMapper evidenceMapper;
    private final EvidenceService evidenceService;
    private final CardVoucherService voucherService;
    private final VoucherBundleService bundleService;
    private final StatementService statementService;
    private final DocumentService documentService;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;
    private final Formats formats;
    private final JsonMapper json;

    public TaxExportService(PeriodMapper periodMapper, PeriodService periodService, TransactionMapper transactionMapper,
                            EvidenceMapper evidenceMapper, EvidenceService evidenceService, CardVoucherService voucherService,
                            VoucherBundleService bundleService, StatementService statementService, DocumentService documentService,
                            AccountingAccess access, AccountingAuditService auditService, Formats formats, JsonMapper json) {
        this.periodMapper = periodMapper;
        this.periodService = periodService;
        this.transactionMapper = transactionMapper;
        this.evidenceMapper = evidenceMapper;
        this.evidenceService = evidenceService;
        this.voucherService = voucherService;
        this.bundleService = bundleService;
        this.statementService = statementService;
        this.documentService = documentService;
        this.access = access;
        this.auditService = auditService;
        this.formats = formats;
        this.json = json;
    }

    public List<PeriodMapper.Export> history(YearMonth month) {
        return periodMapper.findExports(month.atDay(1));
    }

    public List<CardVoucherMapper.Row> approvedVouchers(YearMonth month) {
        return voucherService.search(month).stream().filter(row -> row.status() == DocumentStatus.APPROVED).toList();
    }

    /** 마감하기 전에 만든 파일은 이름에서 알 수 있게 한다. */
    public String fileName(YearMonth month, String name) {
        return (periodService.isClosed(month) ? "" : "마감전_") + month + "_" + name;
    }

    /** 전부 담은 ZIP을 임시 파일에 쓴다. 파일은 보낸 뒤 부르는 쪽에서 지운다. */
    @Transactional
    public Path zip(String loginId, YearMonth month) {
        User user = access.accountant(loginId);
        boolean closed = periodService.isClosed(month);
        Map<String, String> manifest = new LinkedHashMap<>();
        Path file = null;
        try {
            file = Files.createTempFile("tax-export-", ".zip");
            try (OutputStream out = Files.newOutputStream(file); ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
                put(zip, manifest, "회계자료.xlsx", workbook(loginId, month));
                for (CardVoucherMapper.Row row : approvedVouchers(month)) {
                    put(zip, manifest, "1_전표와 증빙/" + safe(row.docNo() + "_" + row.getKindLabel()) + ".pdf", bundle(loginId, row));
                }
                for (CardTransaction t : transactions(month)) {
                    for (Evidence e : evidenceMapper.findByTransaction(t.getId())) {
                        String name = t.getUsedOn() + "_" + (t.getMerchantName() == null ? "가맹점 없음" : t.getMerchantName()) + "_" + t.getAmount() + "원_" + e.getId();
                        put(zip, manifest, "2_영수증/" + safe(name) + (e.isPdf() ? ".pdf" : ".jpg"), evidenceService.read(e));
                    }
                }
                for (PeriodMapper.StatementTotal s : periodMapper.findStatements(month.atDay(1))) {
                    put(zip, manifest, "3_카드 명세서 원본/" + safe(s.id() + "_" + s.originalName()), statementService.original(statementService.getById(s.id())));
                }
                StringBuilder list = new StringBuilder("\uFEFF" + month + " 제출자료" + (closed ? "" : " (마감 전)") + "\r\n파일마다 SHA-256 값을 적었습니다.\r\n\r\n");
                manifest.forEach((name, hash) -> list.append(hash).append("  ").append(name).append("\r\n"));
                put(zip, new LinkedHashMap<>(), "파일목록.txt", list.toString().getBytes(StandardCharsets.UTF_8));
            }
            periodMapper.insertExport(month.atDay(1), closed, json.writeValueAsString(manifest), user.getId());
            auditService.record("EXPORT", PeriodService.auditId(month), user.getId(), "제출자료 만들기", null,
                    Map.of("월", month.toString(), "마감 후", closed, "파일 수", manifest.size()), null);
            return file;
        } catch (IOException | RuntimeException e) {
            deleteQuietly(file);
            throw e instanceof IOException io ? new UncheckedIOException(io) : (RuntimeException) e;
        }
    }

    private void deleteQuietly(Path file) {
        try {
            if (file != null) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            file.toFile().deleteOnExit();
        }
    }

    private void put(ZipOutputStream zip, Map<String, String> manifest, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
        manifest.put(name, Hashes.sha256(content));
    }

    private byte[] bundle(String loginId, CardVoucherMapper.Row row) {
        return bundleService.bundle(documentService.view(loginId, row.id()));
    }

    /** 한 달의 승인된 전표와 증빙을 이어 붙인 PDF. 한 번에 인쇄할 때 쓴다. */
    public byte[] combinedPdf(String loginId, YearMonth month) {
        access.accountant(loginId);
        List<CardVoucherMapper.Row> rows = approvedVouchers(month);
        if (rows.isEmpty()) {
            throw new BusinessException("이 달에는 승인된 전표가 없습니다.");
        }
        try (PDDocument target = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDFMergerUtility merger = new PDFMergerUtility();
            for (CardVoucherMapper.Row row : rows) {
                try (PDDocument source = Loader.loadPDF(bundle(loginId, row))) {
                    merger.appendDocument(target, source);
                }
            }
            target.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---------- 엑셀 ----------

    public byte[] workbook(String loginId, YearMonth month) {
        access.accountant(loginId);
        List<CardTransaction> all = transactions(month);
        List<CardVoucherMapper.Row> vouchers = voucherService.search(month);
        List<Long> documentIds = vouchers.stream().map(CardVoucherMapper.Row::id).toList();
        try (ExcelWriter excel = new ExcelWriter()) {
            excel.sheet("카드 사용내역", List.of("사용일", "카드", "승인번호", "구분", "가맹점", "사업자번호", "금액", "공급가액", "부가세", "부가세 출처",
                    "외화 금액", "통화", "사용자", "사용 목적", "거래처", "계정과목", "부가세 공제", "증빙 상태", "적격증빙", "전표번호", "결재"),
                    all.stream().map(t -> row(t.getUsedOn(), t.getCardLabel(), t.getApprovalNo(), t.getKind().getLabel(), t.getMerchantName(),
                            t.getBusinessNo(), t.getAmount(), t.getSupplyAmount(), t.getVatAmount(),
                            t.getVatSource() == null ? null : t.getVatSource().equals("MANUAL") ? "직접 입력" : "명세서",
                            t.getForeignAmount() == null ? null : t.getForeignAmount().toPlainString(), t.getCurrency(), t.getUserName(), t.getPurpose(),
                            t.getVendorName(), t.getAccountName(), t.getVatStatus().getLabel(),
                            t.isEvidenceNeeded() ? t.getEvidenceStatus().getLabel() : "불필요", t.getProofStatus().getLabel(), t.getDocumentNo(),
                            t.getDocumentStatus() == null ? null : t.getDocumentStatus().getLabel())).toList());
            List<String> totals = List.of("건수", "금액(취소 차감)", "공제 부가세");
            excel.sheet("계정과목별", titles("계정과목", totals), sums(all, t -> t.getAccountName() == null ? "(미지정)" : t.getAccountName()));
            excel.sheet("직원별", titles("직원", totals), sums(all, t -> t.getUserName() == null ? "(미지정)" : t.getUserName()));
            excel.sheet("전표 목록", List.of("전표일자", "전표번호", "구분", "내용", "금액", "카드 내역 건수", "작성자", "결재"),
                    vouchers.stream().map(v -> row(v.writtenOn(), v.docNo(), v.getKindLabel(), v.title(), v.totalAmount(), v.transactionCount(),
                            v.writerName(), v.status().getLabel())).toList());
            excel.sheet("분개", List.of("전표일자", "전표번호", "차변·대변", "계정과목", "적요", "금액"), documentIds.isEmpty() ? List.of()
                    : periodMapper.findLines(documentIds).stream().map(l -> row(l.writtenOn(), l.docNo(), l.side().equals("DEBIT") ? "차변" : "대변",
                            l.accountName(), l.description(), l.amount())).toList());
            excel.sheet("미제출·소명", List.of("사용일", "카드", "가맹점", "금액", "사용자", "상태", "분실 사유"),
                    all.stream().filter(t -> t.isEvidenceNeeded() && t.getEvidenceCount() == 0).map(t -> row(t.getUsedOn(), t.getCardLabel(),
                            t.getMerchantName(), t.getAmount(), t.getUserName(), t.getEvidenceStatus().getLabel(), t.getLostReason())).toList());
            excel.sheet("결재 이력", List.of("전표번호", "처리", "사람", "시각", "사유"), documentIds.isEmpty() ? List.of()
                    : periodMapper.findDecisions(documentIds).stream().map(d -> row(d.docNo(), d.action(), d.userName(),
                            formats.minute(d.createdAt()), d.reason())).toList());
            excel.sheet("마감 이력", List.of("처리", "사람", "시각", "사유", "남아 있던 문제"),
                    periodService.events(month).stream().map(e -> row(e.action().equals("CLOSE") ? "마감" : "해제", e.userName(),
                            formats.minute(e.createdAt()), e.reason(), e.checkResult())).toList());
            return excel.toBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<CardTransaction> transactions(YearMonth month) {
        TransactionSearch search = new TransactionSearch();
        search.setMonth(month);
        search.setDesc(false);
        return transactionMapper.search(search, ALL);
    }

    private List<List<Object>> sums(List<CardTransaction> transactions, Function<CardTransaction, String> key) {
        Map<String, long[]> sums = new TreeMap<>();
        for (CardTransaction t : transactions) {
            long[] sum = sums.computeIfAbsent(key.apply(t), k -> new long[3]);
            sum[0]++;
            sum[1] += t.getAmount();
            sum[2] += t.getVatStatus() == VatStatus.DEDUCTIBLE && t.getVatAmount() != null ? t.getVatAmount() : 0;
        }
        List<List<Object>> rows = new ArrayList<>();
        sums.forEach((name, sum) -> rows.add(row(name, sum[0], sum[1], sum[2])));
        rows.add(row("합계", sums.values().stream().mapToLong(s -> s[0]).sum(), sums.values().stream().mapToLong(s -> s[1]).sum(),
                sums.values().stream().mapToLong(s -> s[2]).sum()));
        return rows;
    }

    private List<String> titles(String first, List<String> rest) {
        List<String> titles = new ArrayList<>(List.of(first));
        titles.addAll(rest);
        return titles;
    }

    /** List.of와 달리 null을 넣을 수 있다. */
    private static List<Object> row(Object... values) {
        return Arrays.asList(values);
    }

    private String safe(String name) {
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").strip();
        return cleaned.length() > 100 ? cleaned.substring(0, 60) + "…" + cleaned.substring(cleaned.length() - 35) : cleaned;
    }
}