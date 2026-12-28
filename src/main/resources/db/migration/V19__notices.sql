-- 대시보드에 보여주는 공지사항. 작성자 이름은 쓸 때의 이름을 그대로 남긴다.
CREATE TABLE notices (
    id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title        VARCHAR(200) NOT NULL,
    content      TEXT         NOT NULL,
    writer_id    BIGINT       NOT NULL REFERENCES users (id),
    writer_name  VARCHAR(50)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
