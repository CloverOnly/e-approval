-- 회계 메뉴에서 관리하는 거래처. 문서에는 이름을 글자로 저장하므로, 여기서 고치거나 지워도 예전 문서는 그대로다.
CREATE TABLE vendors (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(100) NOT NULL UNIQUE,   -- 이름으로 거래처를 찾으므로 겹치지 않게 한다
    business_no     VARCHAR(12)  UNIQUE,            -- 000-00-00000
    ceo_name        VARCHAR(50),
    business_type   VARCHAR(50),                    -- 업태
    business_item   VARCHAR(100),                   -- 종목
    address         VARCHAR(200),
    phone           VARCHAR(20),
    fax             VARCHAR(20),
    manager_name    VARCHAR(50),                    -- 거래처의 담당자
    manager_phone   VARCHAR(20),
    email           VARCHAR(100),
    bank_name       VARCHAR(30),
    account_no      VARCHAR(30),
    account_holder  VARCHAR(50),
    memo            VARCHAR(500),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
