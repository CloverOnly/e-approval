-- 출금전표의 상대과목 칸에서 추천하는 이름. 전표에는 이름을 글자로 저장하므로, 여기서 고치거나 지워도 예전 전표는 그대로다.
CREATE TABLE counter_accounts (
    id    BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name  VARCHAR(50)  NOT NULL UNIQUE
);

-- 지금까지 화면에서 추천하던 목록을 그대로 옮긴다
INSERT INTO counter_accounts (name) VALUES
    ('보통예금'), ('현금'), ('미수금'), ('미지급금'), ('외상매입금'), ('통신비'), ('여비교통비'), ('소모품비'),
    ('복리후생비'), ('접대비'), ('지급수수료'), ('운반비'), ('차량유지비'), ('임차료'), ('도서인쇄비');
