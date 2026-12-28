package com.company.approval.evidence;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** 영수증 파일을 브라우저에서 바로 볼 수 있게 보낸다. 볼 권한은 부르는 쪽에서 먼저 확인한다. */
public final class EvidenceFiles {

    private EvidenceFiles() {
    }

    public static ResponseEntity<byte[]> inline(Evidence evidence, byte[] content) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(evidence.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(evidence.getOriginalName(), StandardCharsets.UTF_8).build().toString())
                .body(content);
    }
}