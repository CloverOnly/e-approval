-- 출금전표의 상대과목 칸에서 추천하는 이름. 전표에는 이름을 글자로 저장하므로, 여기서 고치거나 지워도 예전 전표는 그대로다.
CREATE TABLE counter_accounts (
    id    NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name  VARCHAR2(50 CHAR)  NOT NULL CONSTRAINT counter_accounts_name_key UNIQUE
);

-- 지금까지 화면에서 추천하던 목록을 그대로 옮긴다
INSERT INTO counter_accounts (name) VALUES ('보통예금');
INSERT INTO counter_accounts (name) VALUES ('현금');
INSERT INTO counter_accounts (name) VALUES ('미수금');
INSERT INTO counter_accounts (name) VALUES ('미지급금');
INSERT INTO counter_accounts (name) VALUES ('외상매입금');
INSERT INTO counter_accounts (name) VALUES ('통신비');
INSERT INTO counter_accounts (name) VALUES ('여비교통비');
INSERT INTO counter_accounts (name) VALUES ('소모품비');
INSERT INTO counter_accounts (name) VALUES ('복리후생비');
INSERT INTO counter_accounts (name) VALUES ('접대비');
INSERT INTO counter_accounts (name) VALUES ('지급수수료');
INSERT INTO counter_accounts (name) VALUES ('운반비');
INSERT INTO counter_accounts (name) VALUES ('차량유지비');
INSERT INTO counter_accounts (name) VALUES ('임차료');
INSERT INTO counter_accounts (name) VALUES ('도서인쇄비');
