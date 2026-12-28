package com.company.approval.purchase;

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

public class PurchaseForm extends DocumentForm {

    @Size(max = 100, message = "구매처는 100자까지 쓸 수 있습니다.")
    private String shop;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    @NotNull(message = "결제방법을 골라주세요.")
    private PayMethod payMethod = PayMethod.CORPORATE_CARD;

    @NotBlank(message = "구매사유를 입력해주세요.", groups = OnSubmit.class)
    @Size(max = 500, message = "구매사유는 500자까지 쓸 수 있습니다.")
    private String reason;

    @Size(max = 200, message = "비고는 200자까지 쓸 수 있습니다.")
    private String memo;

    @Valid
    @Size(max = 8, message = "품목은 8줄까지 쓸 수 있습니다.")
    private List<PurchaseItem> items = new ArrayList<>();

    @AssertTrue(message = "품명, 수량, 단가를 모두 입력해주세요.", groups = OnSubmit.class)
    public boolean isItemsComplete() {
        List<PurchaseItem> written = items.stream().filter(item -> !item.isEmpty()).toList();
        return !written.isEmpty()
                && written.stream().allMatch(item -> item.getItemName() != null && item.getAmount() > 0);
    }

    @Override
    public long getTotal() {
        return items.stream().mapToLong(PurchaseItem::getAmount).sum();
    }

    @Override
    public String summary() {
        if (items.isEmpty()) {
            return "";
        }
        return text(items.getFirst().getItemName()) + (items.size() > 1 ? " 외 " + (items.size() - 1) + "건" : "");
    }

    @Override
    public void removeEmptyLines() {
        items.removeIf(PurchaseItem::isEmpty);
    }

    @Override
    public void addBlankLine() {
        if (items.isEmpty()) {
            items.add(new PurchaseItem());
        }
    }

    public String getShop() { return shop; }
    public void setShop(String shop) { this.shop = shop; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public PayMethod getPayMethod() { return payMethod; }
    public void setPayMethod(PayMethod payMethod) { this.payMethod = payMethod; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public List<PurchaseItem> getItems() { return items; }
    public void setItems(List<PurchaseItem> items) { this.items = items; }
}
