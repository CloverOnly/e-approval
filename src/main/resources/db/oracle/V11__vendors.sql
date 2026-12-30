-- 회계 메뉴에서 관리하는 거래처. 문서에는 이름을 글자로 저장하므로, 여기서 고치거나 지워도 예전 문서는 그대로다.
CREATE TABLE vendors (
    id              NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR2(100 CHAR) NOT NULL UNIQUE,   -- 이름으로 거래처를 찾으므로 겹치지 않게 한다
    business_no     VARCHAR2(12 CHAR)  UNIQUE,            -- 000-00-00000
    ceo_name        VARCHAR2(50 CHAR),
    business_type   VARCHAR2(50 CHAR),                    -- 업태
    business_item   VARCHAR2(100 CHAR),                   -- 종목
    address         VARCHAR2(200 CHAR),
    phone           VARCHAR2(20 CHAR),
    fax             VARCHAR2(20 CHAR),
    manager_name    VARCHAR2(50 CHAR),                    -- 거래처의 담당자
    manager_phone   VARCHAR2(20 CHAR),
    email           VARCHAR2(100 CHAR),
    bank_name       VARCHAR2(30 CHAR),
    account_no      VARCHAR2(30 CHAR),
    account_holder  VARCHAR2(50 CHAR),
    memo            VARCHAR2(500 CHAR),
    updated_at      TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);
