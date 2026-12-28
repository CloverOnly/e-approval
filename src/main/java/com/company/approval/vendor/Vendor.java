package com.company.approval.vendor;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 거래처 한 곳. 등록 화면의 입력값이면서 vendors 테이블 한 행이다. 이름만 필수다. */
public class Vendor {

    private static final String PHONE = "[0-9+() -]{1,20}";

    private Long id;   // 아직 등록하지 않았으면 null

    @NotBlank(message = "거래처 이름을 입력해주세요.")
    @Size(max = 100, message = "거래처 이름은 100자까지 쓸 수 있습니다.")   // 전표의 지급처 칸과 같다
    private String name;

    @Pattern(regexp = "\\d{3}-?\\d{2}-?\\d{5}", message = "사업자등록번호는 숫자 10자리로 입력해주세요.")
    private String businessNo;

    @Size(max = 50, message = "대표자는 50자까지 쓸 수 있습니다.")
    private String ceoName;

    @Size(max = 50, message = "업태는 50자까지 쓸 수 있습니다.")
    private String businessType;

    @Size(max = 100, message = "종목은 100자까지 쓸 수 있습니다.")
    private String businessItem;

    @Size(max = 200, message = "주소는 200자까지 쓸 수 있습니다.")
    private String address;

    @Pattern(regexp = PHONE, message = "대표 전화는 숫자와 -로 20자까지 입력해주세요.")
    private String phone;

    @Pattern(regexp = PHONE, message = "팩스는 숫자와 -로 20자까지 입력해주세요.")
    private String fax;

    @Size(max = 50, message = "담당자 이름은 50자까지 쓸 수 있습니다.")
    private String managerName;

    @Pattern(regexp = PHONE, message = "담당자 연락처는 숫자와 -로 20자까지 입력해주세요.")
    private String managerPhone;

    @Email(message = "이메일 주소를 다시 확인해주세요.")
    @Size(max = 100, message = "이메일은 100자까지 쓸 수 있습니다.")
    private String email;

    @Size(max = 30, message = "은행은 30자까지 쓸 수 있습니다.")
    private String bankName;

    @Pattern(regexp = "[0-9-]{1,30}", message = "계좌번호는 숫자와 -로 30자까지 입력해주세요.")
    private String accountNo;

    @Size(max = 50, message = "예금주는 50자까지 쓸 수 있습니다.")
    private String accountHolder;

    @Size(max = 500, message = "메모는 500자까지 쓸 수 있습니다.")
    private String memo;

    /** 한쪽만 있으면 돈을 보낼 수 없다. */
    @AssertTrue(message = "은행과 계좌번호는 함께 입력해주세요.")
    public boolean isBankComplete() {
        return (bankName == null) == (accountNo == null);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getBusinessNo() { return businessNo; }
    public void setBusinessNo(String businessNo) { this.businessNo = businessNo; }

    public String getCeoName() { return ceoName; }
    public void setCeoName(String ceoName) { this.ceoName = ceoName; }

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }

    public String getBusinessItem() { return businessItem; }
    public void setBusinessItem(String businessItem) { this.businessItem = businessItem; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getFax() { return fax; }
    public void setFax(String fax) { this.fax = fax; }

    public String getManagerName() { return managerName; }
    public void setManagerName(String managerName) { this.managerName = managerName; }

    public String getManagerPhone() { return managerPhone; }
    public void setManagerPhone(String managerPhone) { this.managerPhone = managerPhone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }

    public String getAccountNo() { return accountNo; }
    public void setAccountNo(String accountNo) { this.accountNo = accountNo; }

    public String getAccountHolder() { return accountHolder; }
    public void setAccountHolder(String accountHolder) { this.accountHolder = accountHolder; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
}
