package com.company.approval.corpcard;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 법인카드 한 장. 등록 화면의 입력값이면서 corporate_cards 테이블 한 행이다. */
public class CorporateCard {

    private Long id;

    @NotBlank(message = "카드사를 입력해주세요.")
    @Size(max = 30, message = "카드사는 30자까지 쓸 수 있습니다.")
    private String issuer;

    @NotBlank(message = "카드 담당자를 입력해주세요.")
    @Size(max = 50, message = "카드 담당자는 50자까지 쓸 수 있습니다.")
    private String cardName;     // 화면에서는 "카드 담당자"라고 부른다

    @NotNull(message = "카드번호 끝 네 자리를 입력해주세요.")
    @Pattern(regexp = "[0-9]{4}", message = "카드번호는 끝 네 자리 숫자만 입력해주세요.")
    private String last4;

    @NotNull(message = "개인 지정인지 공용인지 골라주세요.")
    private CardType cardType = CardType.PERSONAL;

    private boolean active = true;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate issuedOn;

    @Size(max = 500, message = "비고는 500자까지 쓸 수 있습니다.")
    private String memo;

    private String holderName;   // 목록에서만 채운다. 지금 담당자

    @AssertTrue(message = "전체 카드번호는 저장할 수 없습니다. 카드 담당자와 비고에서 지워주세요.")
    public boolean isWithoutFullNumber() {
        return !CardNumbers.containsFullNumber(cardName) && !CardNumbers.containsFullNumber(memo);
    }

    /** 화면에 보여줄 이름. */
    public String getLabel() { return issuer + " " + cardName + " (" + last4 + ")"; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }

    public String getCardName() { return cardName; }
    public void setCardName(String cardName) { this.cardName = cardName; }

    public String getLast4() { return last4; }
    public void setLast4(String last4) { this.last4 = last4; }

    public CardType getCardType() { return cardType; }
    public void setCardType(CardType cardType) { this.cardType = cardType; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public LocalDate getIssuedOn() { return issuedOn; }
    public void setIssuedOn(LocalDate issuedOn) { this.issuedOn = issuedOn; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getHolderName() { return holderName; }
    public void setHolderName(String holderName) { this.holderName = holderName; }
}