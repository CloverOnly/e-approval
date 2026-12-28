package com.company.approval.paper;

import com.company.approval.common.Formats;
import com.company.approval.document.DocumentView;
import com.company.approval.file.FileStorage;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

@Service
public class PdfService {

    private final SpringTemplateEngine templateEngine;
    private final PaperService paperService;
    private final FileStorage fileStorage;
    private final Formats formats;

    public PdfService(SpringTemplateEngine templateEngine, PaperService paperService, FileStorage fileStorage,
                      Formats formats) {
        this.templateEngine = templateEngine;
        this.paperService = paperService;
        this.fileStorage = fileStorage;
        this.formats = formats;
    }

    /** 승인된 문서는 승인할 때 저장한 PDF를 그대로 준다. 다시 만들지 않으므로 내용이 바뀌지 않는다. */
    public byte[] pdfOf(DocumentView view) {
        return view.document().isApproved()
                ? fileStorage.read(view.decision().getPdfFile())
                : render(html(view));
    }

    /** PDF로 바꾸기 전의 HTML. 글자, 서명, 사진이 모두 들어 있어 승인할 때 해시로 남긴다. */
    public String html(DocumentView view) {
        return html("paper/pdf", Map.of("paper", paperService.forPdf(view)));
    }

    /** templates/paper 안의 PDF용 틀을 채운다. */
    public String html(String template, Map<String, Object> values) {
        Context context = new Context(Locale.KOREAN, values);
        context.setVariable("fmt", formats);
        String html = templateEngine.process(template, context)
                .replace("/*PAPER_CSS*/", readText("static/css/paper.css"));
        // XML에서 쓸 수 없는 제어 문자가 입력에 섞여 있으면 PDF를 만들지 못한다
        return html.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]", "");
    }

    public byte[] render(String html) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFont(() -> open("fonts/NanumGothic-Regular.ttf"), "Nanum Gothic", 400, FontStyle.NORMAL, true);
            builder.useFont(() -> open("fonts/NanumGothic-Bold.ttf"), "Nanum Gothic", 700, FontStyle.NORMAL, true);
            // 문서 안에 든 그림만 쓰고 외부 주소는 불러오지 않는다
            builder.useUriResolver((baseUri, uri) -> uri != null && uri.startsWith("data:") ? uri : null);
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private InputStream open(String path) {
        try {
            return new ClassPathResource(path).getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String readText(String path) {
        try (InputStream in = open(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
