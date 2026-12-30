-- 월별 회계 마감. period_month는 그 달의 1일이다. 카드 내역은 사용일이 속한 달로 나눈다.
CREATE TABLE accounting_periods (
    period_month  DATE         PRIMARY KEY CHECK (extract(day FROM period_month) = 1),
    status        VARCHAR2(10 CHAR)  DEFAULT 'OPEN' NOT NULL CHECK (status IN ('OPEN', 'CLOSED'))
);

-- 마감과 해제 이력. 마감할 때 남아 있던 예외와 그 사유를 그대로 보관한다.
CREATE TABLE period_events (
    id            NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_month  DATE         NOT NULL REFERENCES accounting_periods (period_month),
    action        VARCHAR2(10 CHAR)  NOT NULL CHECK (action IN ('CLOSE', 'REOPEN')),
    reason        VARCHAR2(500 CHAR),
    check_result  CLOB,
    user_id       NUMBER(19)       NOT NULL REFERENCES users (id),
    created_at    TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CHECK (action = 'CLOSE' OR reason IS NOT NULL)
);
CREATE OR REPLACE TRIGGER period_events_append_only
BEFORE UPDATE OR DELETE ON period_events
BEGIN
    RAISE_APPLICATION_ERROR(-20001, 'Period events are append-only');
END;
/

-- 세무사무실에 낼 자료를 만든 기록. 파일 이름과 해시를 남겨 무엇을 냈는지 확인한다.
CREATE TABLE tax_exports (
    id            NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_month  DATE         NOT NULL,
    closed NUMBER(1)      NOT NULL CHECK (closed IN (0, 1)),             -- 마감한 뒤에 만들었는지
    manifest      CLOB        NOT NULL,
    created_by    NUMBER(19)       NOT NULL REFERENCES users (id),
    created_at    TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);