-- 월별 회계 마감. period_month는 그 달의 1일이다. 카드 내역은 사용일이 속한 달로 나눈다.
CREATE TABLE accounting_periods (
    period_month  DATE         PRIMARY KEY CHECK (extract(day FROM period_month) = 1),
    status        VARCHAR(10)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED'))
);

-- 마감과 해제 이력. 마감할 때 남아 있던 예외와 그 사유를 그대로 보관한다.
CREATE TABLE period_events (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_month  DATE         NOT NULL REFERENCES accounting_periods (period_month),
    action        VARCHAR(10)  NOT NULL CHECK (action IN ('CLOSE', 'REOPEN')),
    reason        VARCHAR(500),
    check_result  JSONB,
    user_id       BIGINT       NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (action = 'CLOSE' OR reason IS NOT NULL)
);
CREATE TRIGGER period_events_append_only BEFORE UPDATE OR DELETE ON period_events
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- 세무사무실에 낼 자료를 만든 기록. 파일 이름과 해시를 남겨 무엇을 냈는지 확인한다.
CREATE TABLE tax_exports (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_month  DATE         NOT NULL,
    closed        BOOLEAN      NOT NULL,             -- 마감한 뒤에 만들었는지
    manifest      JSONB        NOT NULL,
    created_by    BIGINT       NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);