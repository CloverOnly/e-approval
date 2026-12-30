-- 대시보드에 보여주는 공지사항. 작성자 이름은 쓸 때의 이름을 그대로 남긴다.
CREATE TABLE notices (
    id           NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title        VARCHAR2(200 CHAR) NOT NULL,
    content      CLOB         NOT NULL,
    writer_id    NUMBER(19)       NOT NULL REFERENCES users (id),
    writer_name  VARCHAR2(50 CHAR)  NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at   TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);
