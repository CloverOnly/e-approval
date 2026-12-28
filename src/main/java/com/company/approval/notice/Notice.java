package com.company.approval.notice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/** notices 테이블 한 행이면서 작성 화면의 입력값이다. 작성자는 화면에서 받지 않고 서버가 넣는다. */
public class Notice {

    private Long id;
    @NotBlank(message = "제목을 입력해주세요.")
    @Size(max = 200, message = "제목은 200자까지 쓸 수 있습니다.")
    private String title;
    @NotBlank(message = "내용을 입력해주세요.")
    @Size(max = 10000, message = "내용이 너무 깁니다. 줄여주세요.")   // 줄바꿈이 두 글자로 오므로 화면의 5000자보다 넉넉히 둔다
    private String content;
    private Long writerId;
    private String writerName;
    private OffsetDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Long getWriterId() { return writerId; }
    public void setWriterId(Long writerId) { this.writerId = writerId; }

    public String getWriterName() { return writerName; }
    public void setWriterName(String writerName) { this.writerName = writerName; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
