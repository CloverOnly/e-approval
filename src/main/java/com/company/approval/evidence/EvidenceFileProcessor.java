package com.company.approval.evidence;

import com.company.approval.attachment.PhotoProcessor;
import com.company.approval.common.BusinessException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

/** 올린 파일이 실제 사진이나 PDF인지 내용으로 확인한다. 확장자는 믿지 않는다. */
@Component
public class EvidenceFileProcessor {

    private static final int MAX_PAGES = 20;

    public record StoredFile(byte[] content, String extension, String contentType) {
    }

    private final PhotoProcessor photoProcessor;

    public EvidenceFileProcessor(PhotoProcessor photoProcessor) {
        this.photoProcessor = photoProcessor;
    }

    public StoredFile process(byte[] bytes) {
        if (new String(bytes, 0, Math.min(bytes.length, 5), StandardCharsets.US_ASCII).equals("%PDF-")) {
            checkPdf(bytes);
            return new StoredFile(bytes, "pdf", "application/pdf");
        }
        return new StoredFile(photoProcessor.processReceipt(bytes).jpeg(), "jpg", "image/jpeg");
    }

    /** 결재 묶음에 합칠 수 있는 PDF만 받는다. */
    private void checkPdf(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw new BusinessException("암호나 권한 제한이 있는 PDF는 올릴 수 없습니다. 제한을 풀고 다시 저장해 올려주세요.");
            }
            if (document.getNumberOfPages() < 1 || document.getNumberOfPages() > MAX_PAGES) {
                throw new BusinessException("PDF는 1쪽부터 " + MAX_PAGES + "쪽까지 올릴 수 있습니다.");
            }
        } catch (IOException e) {
            throw new BusinessException("PDF를 읽지 못했습니다. 암호가 걸려 있으면 풀고 다시 저장해 올려주세요.");
        }
    }
}