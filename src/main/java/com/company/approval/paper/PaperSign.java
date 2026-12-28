package com.company.approval.paper;

import java.time.OffsetDateTime;

/** 결재란 한 칸. 아직 처리하지 않았으면 제목만 있고 나머지는 null이다. */
public record PaperSign(String title, PaperImage image, boolean rejected, OffsetDateTime signedAt) {
}
