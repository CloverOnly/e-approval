package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.company.approval.corpcard.voucher.CardVoucherService;
import com.company.approval.corpcard.voucher.VoucherGrouping;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

/** 카드 내역에서 대체전표를 만들어 승인하고 취소하기까지. */
class CardVoucherTest extends CardTestSupport {

    @Autowired CardVoucherService voucherService;

    @Test
    void 비용과_부가세와_카드_채무로_나뉜_초안이_만들어진다() throws Exception {
        List<Long> ids = register(row(3, "20000001", "공제가게", 11000, 1000L, "승인"), row(4, "20000002", "불공제식당", 22000, 2000L, "승인"),
                row(5, "20000001", "공제가게", 11000, 1000L, "취소"));
        assertTrue(createRefused(ids.get(0)).contains("전부 취소"));
        String canceled = page(accountant, "/accounting/transactions/" + ids.get(2));
        assertTrue(canceled.contains("영수증 불필요") && !canceled.contains("data-status=\"NONE\""));
        assertTrue(createRefused(ids.get(1)).contains("계정과목"));
        ready(ids.get(1), "복리후생비", "NON_DEDUCTIBLE");
        long id = create(ids.get(1));
        assertEquals("DRAFT", statusOf(id), "자동으로 상신하지 않는다");
        assertEquals(Map.of("복리후생비", 22000L, "미지급금", -22000L), net(id));

        long deductible = register(row(7, "20000003", "공제가게", 5500, 500L, "승인")).get(0);
        ready(deductible, "소모품비", "UNKNOWN");
        assertTrue(createRefused(deductible).contains("부가세 공제 여부"));
        ready(deductible, "소모품비", "DEDUCTIBLE");
        long second = create(deductible);
        assertEquals(Map.of("소모품비", 5000L, "부가세대급금", 500L, "미지급금", -5500L), net(second));
        assertTrue(createRefused(deductible).contains("이미 전표"));
        assertTrue(page(accountant, "/documents/transfer/" + second + "/edit").contains("공제가게"));
        assertTrue(page(accountant, "/accounting/vouchers?month=" + month).contains("카드 사용"));
        assertTrue(refused(accountant, "/accounting/transactions/assign", "ids", "" + deductible, "accountName", "접대비").contains("이미 전표"));
    }

    @Test
    void 사용자별로_나누고_많으면_계정과목으로_합치고_부분취소는_뺀다() throws Exception {
        String[] rows = new String[12];
        for (int i = 0; i < 10; i++) {
            rows[i] = row(i + 1, "2100000" + i, "가게" + i, 1000, null, "승인");
        }
        rows[10] = row(20, "21000000", "가게0", 300, null, "부분취소");
        rows[11] = row(21, "21000099", "다른사람", 7000, null, "승인");
        List<Long> ids = register(rows);
        for (Long id : ids) {
            ready(id, "소모품비", "NON_DEDUCTIBLE");
        }
        send(accountant, "/accounting/transactions/assign", "ids", "" + ids.get(11), "userId", "" + idOf(other));
        List<Long> documents = voucherService.create(accountant, ids, VoucherGrouping.BY_USER);
        assertEquals(2, documents.size());
        assertEquals(Map.of("소모품비", 9700L, "미지급금", -9700L), net(documents.get(0)));
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM voucher_lines WHERE document_id = ? AND side = 'DEBIT'", Long.class, documents.get(0)) <= 8);
        assertEquals(Map.of("소모품비", 7000L, "미지급금", -7000L), net(documents.get(1)));
    }

    @Test
    void 취소만_남은_달은_차변과_대변이_뒤집힌다() throws Exception {
        long id = register(row(3, "20000009", "환불가게", 4000, null, "취소")).get(0);
        ready(id, "소모품비", "NON_DEDUCTIBLE");
        assertEquals(Map.of("소모품비", -4000L, "미지급금", 4000L), net(create(id)));
    }

    @Test
    void 동시에_만들어도_전표는_하나다() throws Exception {
        long id = register(row(3, "20000010", "가게", 4000, null, "승인")).get(0);
        ready(id, "소모품비", "NON_DEDUCTIBLE");
        Callable<Boolean> work = () -> {
            String url = postForm(accountant, "/accounting/vouchers", "ids", "" + id).getRedirectedUrl();
            return url.startsWith("/documents/transfer/");
        };
        var pool = Executors.newFixedThreadPool(4);
        try {
            int made = 0;
            for (Future<Boolean> result : pool.invokeAll(List.of(work, work, work, work))) {
                made += result.get() ? 1 : 0;
            }
            assertEquals(1, made);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM card_voucher_links WHERE transaction_id = ?", Long.class, id));
    }

    @Test
    void 초안_금액을_고치면_상신을_막고_올린_뒤에는_영수증도_잠긴다() throws Exception {
        long transaction = register(row(3, "20000011", "가게", 4000, null, "승인")).get(0);
        ready(transaction, "소모품비", "NON_DEDUCTIBLE");
        attach(staff, transaction);
        long id = create(transaction);
        String changed = submitVoucher(id, "소모품비", "3,000", "미지급금", "3,000").getContentAsString(StandardCharsets.UTF_8);
        assertTrue(changed.contains("카드 사용액 4,000원"));
        assertEquals("DRAFT", statusOf(id));
        submitVoucher(id, "소모품비", "4,000", "미지급금", "4,000");
        assertEquals("PENDING", statusOf(id));

        assertTrue(flash(staff, transaction, photo("files")).get("error").toString().contains("결재 대기"));
        assertTrue(refused(accountant, "/accounting/vouchers/" + id + "/release", "reason", "다시").contains("버릴 수 없습니다"));
        // 결재하는 사장님은 전표를 통해서만 영수증을 본다
        long evidence = evidenceOf(transaction);
        assertTrue(page(ceo, "/documents/" + id).contains("/documents/" + id + "/evidences/" + evidence));
        assertEquals(200, statusCode(ceo, "/documents/" + id + "/evidences/" + evidence));
        assertEquals(404, statusCode(ceo, "/accounting/my/evidences/" + evidence + "/file"));
        assertEquals(404, statusCode(other, "/documents/" + id + "/evidences/" + evidence));
        assertEquals(404, statusCode(other, "/documents/" + id + "/bundle"));
        assertEquals(404, statusCode(ceo, "/documents/" + id + "/evidences/" + (evidence + 1000)));
    }

    @Test
    void 초안을_버리면_다시_만들_수_있고_버린_초안은_올릴_수_없다() throws Exception {
        long transaction = register(row(3, "20000012", "가게", 4000, null, "승인")).get(0);
        ready(transaction, "소모품비", "NON_DEDUCTIBLE");
        long id = create(transaction);
        send(accountant, "/accounting/vouchers/" + id + "/release", "reason", "계정 틀림");
        assertTrue(submitVoucher(id, "소모품비", "4,000", "미지급금", "4,000").getContentAsString(StandardCharsets.UTF_8).contains("연결을 푼 전표"));
        assertTrue(create(transaction) != id);
    }

    @Test
    void 승인된_전표는_취소_전표가_승인되어야_풀린다() throws Exception {
        long transaction = register(row(3, "20000013", "가게", 11000, 1000L, "승인")).get(0);
        ready(transaction, "소모품비", "DEDUCTIBLE");
        long id = create(transaction);
        submitSaved(id);
        mvc.perform(approve(id, ceo, "CEO"));
        assertEquals("APPROVED", statusOf(id));
        assertTrue(refused(accountant, "/documents/" + id + "/copy").contains("복사할 수 없습니다"));
        assertFalse(page(accountant, "/documents/" + id).contains("복사해서 새로"));

        send(accountant, "/accounting/vouchers/" + id + "/reverse", "reason", "사용자 착오");
        long reversal = jdbc.queryForObject("SELECT document_id FROM card_voucher_reversals WHERE original_document_id = ?", Long.class, id);
        assertEquals(Map.of("소모품비", -10000L, "부가세대급금", -1000L, "미지급금", 11000L), net(reversal));
        assertTrue(refused(accountant, "/accounting/vouchers/" + id + "/reverse", "reason", "또").contains("이미 취소 전표"));
        assertTrue(createRefused(transaction).contains("이미 전표"), "승인되기 전에는 풀리지 않는다");
        assertTrue(submitVoucher(reversal, "미지급금", "11,000", "소모품비", "11,000").getContentAsString(StandardCharsets.UTF_8).contains("뒤집은 것과 같아야"));
        // 고쳐 저장하려던 내용은 되돌려졌으므로 처음 초안을 그대로 올린다
        submitSaved(reversal);
        mvc.perform(approve(reversal, ceo, "CEO"));
        assertEquals("APPROVED", statusOf(reversal));
        assertNull(jdbc.queryForList("SELECT 1 FROM card_voucher_links WHERE transaction_id = ? AND released_at IS NULL", transaction)
                .stream().findFirst().orElse(null));
        assertTrue(page(accountant, "/documents/" + id).contains("취소 전표 보기"));
        assertTrue(create(transaction) > reversal);
    }

    @Test
    void 카드대금은_비용이_아니라_채무를_없앤다() throws Exception {
        send(accountant, "/accounting/vouchers/payment", "issuer", issuer, "paidOn", month + "-25", "amount", "33,000");
        long id = jdbc.queryForObject("SELECT document_id FROM card_payments WHERE issuer = ?", Long.class, issuer);
        assertEquals(Map.of("미지급금", 33000L, "보통예금", -33000L), net(id));
        assertTrue(submitVoucher(id, "소모품비", "33,000", "보통예금", "33,000").getContentAsString(StandardCharsets.UTF_8).contains("이미 들어 있습니다"));
        submitVoucher(id, "미지급금", "30,000", "보통예금", "30,000");
        assertEquals("PENDING", statusOf(id));
        assertEquals(30000L, jdbc.queryForObject("SELECT amount FROM card_payments WHERE document_id = ?", Long.class, id));
    }

    @Test
    void 통합_PDF에는_전표와_내역과_모든_영수증이_잘리지_않고_들어간다() throws Exception {
        long transaction = register(row(3, "20000015", "긴영수증☃가게", 4000, null, "승인")).get(0);
        ready(transaction, "소모품비", "NON_DEDUCTIBLE");
        flash(staff, transaction, new MockMultipartFile("files", "보통.png", "image/png", receipt(700, 900)),
                new MockMultipartFile("files", "길다.png", "image/png", receipt(600, 4200)),
                new MockMultipartFile("files", "돌린.pdf", "application/pdf", sidewaysPdf()));
        long id = create(transaction);
        submitSaved(id);
        mvc.perform(approve(id, ceo, "CEO"));
        byte[] approved = mvc.perform(get("/documents/" + id + "/pdf").with(user(ceo))).andReturn().getResponse().getContentAsByteArray();
        byte[] bundle = mvc.perform(get("/documents/" + id + "/bundle").with(user(ceo))).andReturn().getResponse().getContentAsByteArray();
        byte[] again = mvc.perform(get("/documents/" + id + "/pdf").with(user(ceo))).andReturn().getResponse().getContentAsByteArray();
        assertTrue(java.util.Arrays.equals(approved, again), "승인한 전표 PDF는 그대로다");
        File folder = new File("build/pdf-check");
        folder.mkdirs();
        try (PDDocument pdf = Loader.loadPDF(bundle)) {
            PDFRenderer renderer = new PDFRenderer(pdf);
            for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                ImageIO.write(renderer.renderImageWithDPI(i, 50), "png", new File(folder, "bundle-" + (i + 1) + ".png"));
            }
            String text = new PDFTextStripper().getText(pdf);
            java.nio.file.Files.writeString(new File(folder, "bundle.txt").toPath(), text);
            assertTrue(text.contains("세법상 적격증빙이 아닙니다"));
            assertTrue(text.contains("긴영수증"));
            assertTrue(text.contains("(1/") && text.replaceAll("\\s", "").contains("SIDEWAYS"));
            // 전표 1 + 내역 1 + 보통 1 + 긴 영수증 3 이상 + PDF 1
            assertTrue(pdf.getNumberOfPages() >= 7, "쪽 수 " + pdf.getNumberOfPages());
            for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                PDRectangle box = pdf.getPage(i).getMediaBox();
                assertEquals(PDRectangle.A4.getWidth(), box.getWidth(), 1);
                assertEquals(PDRectangle.A4.getHeight(), box.getHeight(), 1);
            }
        }
    }

    // ---------- 도우미 ----------

    /** 계정마다 차변 - 대변. */
    private Map<String, Long> net(long documentId) {
        Map<String, Long> net = new java.util.TreeMap<>();
        jdbc.queryForList("SELECT account_name, sum(CASE side WHEN 'DEBIT' THEN amount ELSE -amount END)::bigint AS net FROM voucher_lines "
                + "WHERE document_id = ? AND account_name IS NOT NULL GROUP BY account_name", documentId)
                .forEach(line -> net.put((String) line.get("account_name"), (Long) line.get("net")));
        return net;
    }

    /** 위에서 아래까지 줄 번호를 적은 영수증. 나눈 쪽에서 빠진 줄이 있는지 그림으로 볼 수 있다. */
    private byte[] receipt(int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.setColor(Color.BLACK);
        g.drawRect(2, 2, width - 5, height - 5);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 60));
        for (int y = 80; y < height; y += 100) {
            g.drawString("LINE " + (y + 20) / 100, 40, y);
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private byte[] sidewaysPdf() throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(300, 600));
            page.setRotation(90);
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.addRect(5, 5, 290, 590);
                content.stroke();
                content.beginText();
                content.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 40);
                content.newLineAtOffset(40, 300);
                content.showText("SIDEWAYS");
                content.endText();
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
