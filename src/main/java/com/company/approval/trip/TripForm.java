package com.company.approval.trip;

import com.company.approval.document.DocumentForm;
import com.company.approval.document.OnSubmit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** 출장신청서 화면에서 입력한 값. Thymeleaf가 읽고 쓸 수 있게 일반 클래스로 둔다. */
public class TripForm extends DocumentForm {

    @NotNull(message = "출발일을 입력해주세요.", groups = OnSubmit.class)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull(message = "복귀일을 입력해주세요.", groups = OnSubmit.class)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @NotBlank(message = "출장지를 입력해주세요.", groups = OnSubmit.class)
    @Size(max = 100)
    private String destination;

    @Size(max = 100)
    private String visitPlace;

    @Size(max = 100)
    private String companions;

    @Size(max = 50)
    private String transport;

    @NotBlank(message = "출장목적을 입력해주세요.", groups = OnSubmit.class)
    @Size(max = 200)
    private String purpose;

    @Size(max = 1000)
    private String plan;

    @Valid
    @Size(max = 8, message = "경비는 8줄까지 쓸 수 있습니다.")
    private List<TripExpense> expenses = new ArrayList<>();

    @Override
    public long getTotal() {
        return expenses.stream().filter(e -> e.getAmount() != null).mapToLong(TripExpense::getAmount).sum();
    }

    @Override
    public String summary() {
        return text(destination) + " " + text(purpose);
    }

    @Override
    public void removeEmptyLines() {
        expenses.removeIf(TripExpense::isEmpty);
    }

    @Override
    public void addBlankLine() {
        if (expenses.isEmpty()) {
            expenses.add(new TripExpense());
        }
    }

    /** 비어 있는 날짜는 @NotNull이 알려주므로 여기서는 통과시킨다. */
    @AssertTrue(message = "복귀일은 출발일보다 빠를 수 없습니다.")
    public boolean isDateOrderValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public String getVisitPlace() { return visitPlace; }
    public void setVisitPlace(String visitPlace) { this.visitPlace = visitPlace; }

    public String getCompanions() { return companions; }
    public void setCompanions(String companions) { this.companions = companions; }

    public String getTransport() { return transport; }
    public void setTransport(String transport) { this.transport = transport; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getPlan() { return plan; }
    public void setPlan(String plan) { this.plan = plan; }

    public List<TripExpense> getExpenses() { return expenses; }
    public void setExpenses(List<TripExpense> expenses) { this.expenses = expenses; }
}
