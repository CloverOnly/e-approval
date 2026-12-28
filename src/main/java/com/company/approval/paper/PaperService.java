package com.company.approval.paper;

import com.company.approval.approval.Approval;
import com.company.approval.attachment.Attachment;
import com.company.approval.document.Document;
import com.company.approval.document.DocumentView;
import com.company.approval.file.FileStorage;
import com.company.approval.receipt.Receipt;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 문서 내용을 A4 양식에 넣을 모양으로 바꾼다. 화면과 PDF가 같은 양식을 쓴다. */
@Service
public class PaperService {

    private static final int INLINE_PHOTOS = 2;   // 전표는 두 장까지 같은 종이에 넣는다
    private static final int PHOTOS_PER_PAGE = 4;
    private static final int PHOTO_WIDTH = 315;

    private final FileStorage fileStorage;
    private final String companyName;

    public PaperService(FileStorage fileStorage, @Value("${app.company-name}") String companyName) {
        this.fileStorage = fileStorage;
        this.companyName = companyName;
    }

    /** 화면에서는 사진을 주소로 불러온다. 볼 권한은 그 주소에서 다시 확인한다. */
    public Paper forScreen(DocumentView view) {
        return build(view, photo -> "/documents/" + photo.getDocumentId() + "/photos/" + photo.getId(), false);
    }

    /** PDF에서는 사진을 문서 안에 직접 넣는다. */
    public Paper forPdf(DocumentView view) {
        return build(view, photo -> dataUrl("image/jpeg", fileStorage.read(photo.getStoredName())), true);
    }

    private Paper build(DocumentView view, Function<Attachment, String> source, boolean pdf) {
        Document document = view.document();
        Approval decision = document.isApproved() || document.isRejected() ? view.decision() : null;
        List<Attachment> photos = view.photos();
        int inline = document.getDocType().isVoucher() ? Math.min(INLINE_PHOTOS, photos.size()) : 0;

        List<List<List<PaperImage>>> pages = split(photos.subList(inline, photos.size()), PHOTOS_PER_PAGE).stream()
                .map(page -> rows(page, source, 440)).toList();
        return new Paper(document, view.form(), decision,
                signs(document, view.receipts(), decision),
                rows(photos.subList(0, inline), source, 250), pages,
                companyName, pdf && !document.isApproved());
    }

    /** 신청자 서명은 받지 않는다. 접수자와 대표의 칸만 만들고, 사장님 승인이 없는 문서는 대표 칸도 뺀다. */
    private List<PaperSign> signs(Document document, List<Receipt> receipts, Approval decision) {
        List<PaperSign> signs = new ArrayList<>();
        boolean rejectedByReceiver = false;
        for (Receipt receipt : receipts) {
            boolean rejected = document.isRejected() && !receipt.isReceived()
                    && receipt.getReceiverId().equals(decision.getApproverId());
            rejectedByReceiver |= rejected;
            signs.add(new PaperSign("접수자", signature(receipt.getSignature()), rejected,
                    rejected ? decision.getDecidedAt() : receipt.getReceivedAt()));
        }
        if (!document.isNeedsApproval()) {
            return signs;
        }
        boolean decided = decision != null && !rejectedByReceiver;
        signs.add(new PaperSign("대표", document.isApproved() ? signature(decision.getSignature()) : null,
                decided && document.isRejected(), decided ? decision.getDecidedAt() : null));
        return signs;
    }

    private List<List<PaperImage>> rows(List<Attachment> photos, Function<Attachment, String> source, int boxHeight) {
        List<PaperImage> images = photos.stream()
                .map(p -> PaperImage.fit(source.apply(p), p.getWidth(), p.getHeight(), PHOTO_WIDTH, boxHeight))
                .toList();
        return split(images, 2);
    }

    private PaperImage signature(String storedName) {
        if (storedName == null) {
            return null;
        }
        byte[] png = fileStorage.read(storedName);
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            return PaperImage.fit(dataUrl("image/png", png), image.getWidth(), image.getHeight(), 88, 58);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String dataUrl(String contentType, byte[] bytes) {
        return "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private <T> List<List<T>> split(List<T> list, int size) {
        List<List<T>> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return parts;
    }
}
