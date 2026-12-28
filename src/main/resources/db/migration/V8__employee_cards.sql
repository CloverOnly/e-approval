-- 내 정보 화면의 인사카드. 주민등록번호와 가족사항은 쓸 곳이 없어 받지 않는다.
CREATE TABLE employee_cards (
    user_id             BIGINT       PRIMARY KEY REFERENCES users (id),
    photo_name          VARCHAR(50),              -- files 폴더에 저장된 이름
    hire_date           DATE,
    department          VARCHAR(50),
    job                 VARCHAR(100),
    employment_type     VARCHAR(10),
    birth_date          DATE,
    gender              VARCHAR(1),
    phone               VARCHAR(20),
    email               VARCHAR(100),
    address             VARCHAR(200),
    emergency_name      VARCHAR(50),
    emergency_relation  VARCHAR(20),
    emergency_phone     VARCHAR(20),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 학력, 경력, 자격증은 모양이 같아 한 테이블에 둔다. 날짜는 2020-03처럼 연월까지만 적는다.
CREATE TABLE employee_histories (
    user_id      BIGINT       NOT NULL REFERENCES employee_cards (user_id),
    kind         VARCHAR(10)  NOT NULL CHECK (kind IN ('EDUCATION', 'CAREER', 'LICENSE')),
    line_no      INTEGER      NOT NULL,
    title        VARCHAR(100) NOT NULL,           -- 학교, 회사, 자격증 이름
    detail       VARCHAR(100),                    -- 전공·학위, 부서·직위·업무, 발급기관
    start_month  VARCHAR(7),
    end_month    VARCHAR(7),
    PRIMARY KEY (user_id, kind, line_no)
);
