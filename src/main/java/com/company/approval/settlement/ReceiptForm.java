package com.company.approval.settlement;

import com.company.approval.settlement.SettlementData.EvidenceType;
import com.company.approval.settlement.SettlementData.PayMethod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record ReceiptForm(
        @NotNull(message = "사용일을 입력해주세요.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate usedOn,
        @NotBlank(message = "사용처를 입력해주세요.") @Size(max = 100) String merchant,
        @Pattern(regexp = "(?:[0-9]{10}|[0-9]{3}-[0-9]{2}-[0-9]{5})?", message = "사업자번호는 숫자 10자리로 입력해주세요.") String businessNo,
        @NotNull @PositiveOrZero @Max(999_999_999_999L) Long supplyAmount,
        @NotNull @PositiveOrZero @Max(999_999_999_999L) Long taxAmount,
        @NotBlank(message = "계정과목을 입력해주세요.") @Size(max = 50) String accountName,
        @NotBlank(message = "용도를 입력해주세요.") @Size(max = 300) String purpose,
        @NotNull(message = "결제수단을 선택해주세요.") PayMethod payMethod,
        @NotNull(message = "증빙 종류를 선택해주세요.") EvidenceType evidenceType) {

    public String getBusinessDigits() {
        return businessNo == null || businessNo.isBlank() ? null : businessNo.replace("-", "");
    }
}
