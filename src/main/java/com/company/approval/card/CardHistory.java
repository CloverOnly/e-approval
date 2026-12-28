package com.company.approval.card;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 학력, 경력, 자격증 한 줄. 자격증은 취득한 달을 startMonth에 넣는다. */
public class CardHistory {

    private static final String MONTH = "[0-9]{4}-(0[1-9]|1[0-2])";

    @Size(max = 100, message = "학교, 회사, 자격증 이름은 100자까지 쓸 수 있습니다.")
    private String title;

    @Size(max = 100, message = "학력, 경력, 자격증의 설명은 100자까지 쓸 수 있습니다.")
    private String detail;

    @Pattern(regexp = MONTH, message = "연월은 2020-03처럼 입력해주세요.")
    private String startMonth;

    @Pattern(regexp = MONTH, message = "연월은 2020-03처럼 입력해주세요.")
    private String endMonth;

    public boolean isEmpty() {
        return title == null && detail == null && startMonth == null && endMonth == null;
    }

    @AssertTrue(message = "학력, 경력, 자격증을 적은 줄에는 학교, 회사, 자격증 이름을 입력해주세요.")
    public boolean isTitleGiven() {
        return title != null || isEmpty();
    }

    /** 2020-03 모양이라 글자 순서가 곧 날짜 순서다. */
    @AssertTrue(message = "학력과 경력의 끝난 달은 시작한 달보다 빠를 수 없습니다.")
    public boolean isMonthOrderValid() {
        return startMonth == null || endMonth == null || endMonth.compareTo(startMonth) >= 0;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }

    public String getStartMonth() { return startMonth; }
    public void setStartMonth(String startMonth) { this.startMonth = startMonth; }

    public String getEndMonth() { return endMonth; }
    public void setEndMonth(String endMonth) { this.endMonth = endMonth; }
}
