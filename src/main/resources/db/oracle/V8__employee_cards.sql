-- 내 정보 화면의 인사카드. 주민등록번호와 가족사항은 쓸 곳이 없어 받지 않는다.
CREATE TABLE employee_cards (
    user_id             NUMBER(19)       PRIMARY KEY REFERENCES users (id),
    photo_name          VARCHAR2(50 CHAR),              -- files 폴더에 저장된 이름
    hire_date           DATE,
    department          VARCHAR2(50 CHAR),
    job                 VARCHAR2(100 CHAR),
    employment_type     VARCHAR2(10 CHAR),
    birth_date          DATE,
    gender              VARCHAR2(1 CHAR),
    phone               VARCHAR2(20 CHAR),
    email               VARCHAR2(100 CHAR),
    address             VARCHAR2(200 CHAR),
    emergency_name      VARCHAR2(50 CHAR),
    emergency_relation  VARCHAR2(20 CHAR),
    emergency_phone     VARCHAR2(20 CHAR),
    updated_at          TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);

-- 학력, 경력, 자격증은 모양이 같아 한 테이블에 둔다. 날짜는 2020-03처럼 연월까지만 적는다.
CREATE TABLE employee_histories (
    user_id      NUMBER(19)       NOT NULL REFERENCES employee_cards (user_id),
    kind         VARCHAR2(10 CHAR)  NOT NULL CHECK (kind IN ('EDUCATION', 'CAREER', 'LICENSE')),
    line_no      NUMBER(10)      NOT NULL,
    title        VARCHAR2(100 CHAR) NOT NULL,           -- 학교, 회사, 자격증 이름
    detail       VARCHAR2(100 CHAR),                    -- 전공·학위, 부서·직위·업무, 발급기관
    start_month  VARCHAR2(7 CHAR),
    end_month    VARCHAR2(7 CHAR),
    PRIMARY KEY (user_id, kind, line_no)
);
