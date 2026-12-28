package com.company.approval.corpcard.voucher;

import com.company.approval.corpcard.CardTransaction;
import com.company.approval.document.DocumentView;
import com.company.approval.evidence.Evidence;
import com.company.approval.evidence.EvidencePages;
import com.company.approval.evidence.EvidenceService;
import com.company.approval.paper.PdfService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;

/** 전표 PDF 뒤에 카드 사용내역과 영수증을 이어 붙인다. 승인할 때 저장한 전표 PDF 파일은 바꾸지 않는다. */
@Service
public class VoucherBundleService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    private final PdfService pdfService;
    private final EvidenceService evidenceService;
    private final CardVoucherService voucherService;

    public VoucherBundleService(PdfService pdfService, EvidenceService evidenceService, CardVoucherService voucherService) {
        this.pdfService = pdfService;
        this.evidenceService = evidenceService;
        this.voucherService = voucherService;
    }

    /** 볼 권한은 view를 얻을 때 이미 확인했다. */
    public byte[] bundle(DocumentView view) {
        CardVoucherService.CardVoucher voucher = voucherService.find(view.document().getId());
        byte[] first = pdfService.pdfOf(view);
        if (voucher == null || voucher.transactions().isEmpty()) {
            return first;
        }
        byte[] list = pdfService.render(pdfService.html("paper/card-list", Map.of("document", view.document(), "voucher", voucher)));
        try (PDDocument target = Loader.loadPDF(first); PDDocument second = Loader.loadPDF(list);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            new PDFMergerUtility().appendDocument(target, second);
            if (!voucher.reversal()) {   // 취소 전표의 영수증은 원래 전표에 있다
                addEvidences(new EvidencePages(target), voucher);
            }
            target.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void addEvidences(EvidencePages pages, CardVoucherService.CardVoucher voucher) throws IOException {
        int number = 0;
        for (CardTransaction t : voucher.transactions()) {
            number++;
            List<Evidence> evidences = voucher.evidences().get(t.getId());
            for (Evidence evidence : evidences) {
                pages.add(evidence, evidenceService.read(evidence), "%d번 · %s · %s %s · %,d원".formatted(number, evidence.getKind().getLabel(),
                        t.getUsedOn().format(DAY), t.getMerchantName() == null ? "" : t.getMerchantName(), t.getAmount()));
            }
        }
    }
}