package com.company.approval.leave;

import com.company.approval.document.DocumentForm;
import com.company.approval.document.OnSubmit;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

public class LeaveForm extends DocumentForm {

    @NotNull(message = "휴가종류를 골라주세요.")
    private LeaveKind kind = LeaveKind.ANNUAL;

    @NotNull(message = "시작일을 입력해주세요.", groups = OnSubmit.class)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull(message = "종료일을 입력해주세요.", groups = OnSubmit.class)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @NotBlank(message = "사유를 입력해주세요.", groups = OnSubmit.class)
    @Size(max = 500, message = "사유는 500자까지 쓸 수 있습니다.")
    private String reason;

    @Size(max = 50, message = "업무 대행자는 50자까지 쓸 수 있습니다.")
    private String substitute;

    @Size(max = 50, message = "비상연락처는 50자까지 쓸 수 있습니다.")
    private String contact;

    // 아래 네 값은 화면에서 보내도 LeaveService.calculate가 덮어쓴다
    private BigDecimal days = BigDecimal.ZERO;
    private BigDecimal grantedDays = BigDecimal.ZERO;
    private BigDecimal usedDays = BigDecimal.ZERO;
    private BigDecimal pendingDays = BigDecimal.ZERO;

    @AssertTrue(message = "종료일은 시작일보다 빠를 수 없습니다.")
    public boolean isDateOrderValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }

    @AssertTrue(message = "휴가 기간은 1년을 넘을 수 없습니다.")
    public boolean isPeriodValid() {
        return startDate == null || endDate == null || !endDate.isAfter(startDate.plusYears(1));
    }

    /** 이번 신청으로 연차에서 빠지는 일수. 경조나 병가는 0일이다. */
    public BigDecimal getDeductedDays() {
        return kind != null && kind.isDeducted() ? days : BigDecimal.ZERO;
    }

    public BigDecimal getRemainingDays() {
        return grantedDays.subtract(usedDays).subtract(getDeductedDays());
    }

    @Override
    public long getTotal() {
        return 0;
    }

    @Override
    public String summary() {
        return kind.getLabel() + (startDate == null ? "" : " " + startDate)
                + (endDate == null || endDate.equals(startDate) ? "" : " ~ " + endDate);
    }

    @Override
    public List<String> notices() {
        List<String> notices = new ArrayList<>();
        if (getDeductedDays().signum() > 0 && getRemainingDays().signum() < 0) {
            notices.add("남은 연차보다 " + plain(getRemainingDays().negate()) + "일 많이 신청했습니다.");
        }
        if (pendingDays.signum() > 0) {
            notices.add("결재를 기다리는 다른 연차 신청이 " + plain(pendingDays) + "일 있습니다.");
        }
        return notices;
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    public LeaveKind getKind() { return kind; }
    public void setKind(LeaveKind kind) { this.kind = kind; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getSubstitute() { return substitute; }
    public void setSubstitute(String substitute) { this.substitute = substitute; }

    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }

    public BigDecimal getDays() { return days; }
    public void setDays(BigDecimal days) { this.days = days; }

    public BigDecimal getGrantedDays() { return grantedDays; }
    public void setGrantedDays(BigDecimal grantedDays) { this.grantedDays = grantedDays; }

    public BigDecimal getUsedDays() { return usedDays; }
    public void setUsedDays(BigDecimal usedDays) { this.usedDays = usedDays; }

    public BigDecimal getPendingDays() { return pendingDays; }
    public void setPendingDays(BigDecimal pendingDays) { this.pendingDays = pendingDays; }
}
