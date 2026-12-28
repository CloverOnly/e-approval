package com.company.approval.paper;

import com.company.approval.approval.Approval;
import com.company.approval.document.Document;
import com.company.approval.document.DocumentForm;
import java.util.List;

/**
 * A4 양식(templates/paper/paper.html)에 필요한 값.
 * signs는 결재란의 칸을 왼쪽부터 담는다: 접수자들, 대표.
 * inlineRows는 전표 아래에 붙는 사진, photoPages는 다음 장부터 넣는 사진이다. 사진은 두 장씩 한 줄이다.
 */
public record Paper(Document document, DocumentForm form, Approval decision,
                    List<PaperSign> signs,
                    List<List<PaperImage>> inlineRows, List<List<List<PaperImage>>> photoPages,
                    String companyName, boolean unapprovedMark) {
}
