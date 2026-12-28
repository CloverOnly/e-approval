package com.company.approval.purchase;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.NumberFormat;

public class PurchaseItem {

    @Size(max = 60, message = "품명은 60자까지 쓸 수 있습니다.")
    private String itemName;

    @Size(max = 60, message = "규격은 60자까지 쓸 수 있습니다.")
    private String spec;

    @NumberFormat(pattern = "#,##0")
    @Min(value = 0, message = "수량은 0 이상이어야 합니다.")
    @Max(value = 999_999, message = "수량이 너무 큽니다.")
    private Long quantity;

    @NumberFormat(pattern = "#,##0")
    @Min(value = 0, message = "단가는 0원 이상이어야 합니다.")
    @Max(value = 99_999_999_999L, message = "단가가 너무 큽니다.")
    private Long unitPrice;

    public long getAmount() {
        return quantity == null || unitPrice == null ? 0 : quantity * unitPrice;
    }

    public boolean isEmpty() {
        return itemName == null && spec == null && quantity == null && unitPrice == null;
    }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }

    public Long getQuantity() { return quantity; }
    public void setQuantity(Long quantity) { this.quantity = quantity; }

    public Long getUnitPrice() { return unitPrice; }
    public void setUnitPrice(Long unitPrice) { this.unitPrice = unitPrice; }
}
