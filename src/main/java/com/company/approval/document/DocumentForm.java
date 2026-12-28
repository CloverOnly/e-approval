package com.company.approval.document;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** 문서 6종의 입력값이 함께 갖는 항목. */
public abstract class DocumentForm {

    @NotNull(message = "작성일을 입력해주세요.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate writtenOn = LocalDate.now();

    /** 화면을 열었을 때의 버전. 그사이 다른 곳에서 고쳤는지 확인한다. */
    private int version;

    private List<Long> removePhotoIds = new ArrayList<>();

    /** 합계는 항상 서버에서 계산한다. 화면에서 보낸 합계는 받지 않는다. */
    public abstract long getTotal();

    /** 문서함에 보여줄 한 줄 요약. */
    public abstract String summary();

    /** 아무것도 쓰지 않은 줄은 저장하지 않는다. */
    public void removeEmptyLines() {
    }

    /** 입력 화면에 적어도 한 줄은 보이게 한다. */
    public void addBlankLine() {
    }

    /** 예전 양식으로 저장한 문서를 고치거나 복사하기 전에 지금 양식으로 바꾼다. */
    public void prepareForEdit() {
    }

    /** 저장은 되지만 작성자와 사장님이 알아야 할 내용. */
    public List<String> notices() {
        return List.of();
    }

    protected static String text(String value) {
        return value == null ? "" : value;
    }

    public LocalDate getWrittenOn() { return writtenOn; }
    public void setWrittenOn(LocalDate writtenOn) { this.writtenOn = writtenOn; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public List<Long> getRemovePhotoIds() { return removePhotoIds; }
    public void setRemovePhotoIds(List<Long> removePhotoIds) { this.removePhotoIds = removePhotoIds; }
}
