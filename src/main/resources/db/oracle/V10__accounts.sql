-- 계정과목도 회계 메뉴에서 관리한다. 상대과목과 모양이 같아 한 테이블에 두고 종류로 나눈다.
ALTER TABLE counter_accounts RENAME TO accounts;
ALTER TABLE accounts ADD kind VARCHAR2(10 CHAR) DEFAULT 'COUNTER' NOT NULL CHECK (kind IN ('ACCOUNT', 'COUNTER'));
ALTER TABLE accounts MODIFY (kind DEFAULT NULL);   -- 이미 있던 상대과목에 값을 넣는 데만 쓴다

-- 보통예금처럼 두 목록에 모두 있는 이름이 있어, 같은 종류 안에서만 겹치지 않게 한다
ALTER TABLE accounts DROP CONSTRAINT counter_accounts_name_key;
ALTER TABLE accounts ADD CONSTRAINT accounts_kind_name_key UNIQUE (kind, name);

-- 지금까지 화면에서 추천하던 계정과목을 그대로 옮긴다
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '보통예금');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '현금');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '미수금');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '미지급금');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '외상매입금');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '통신비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '여비교통비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '소모품비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '복리후생비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '접대비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '지급수수료');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '운반비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '차량유지비');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '임차료');
INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '도서인쇄비');
