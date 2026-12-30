-- 왼쪽 메뉴에서 숨긴 항목. 여기에 없는 메뉴는 보인다. menu_key는 MenuItem의 이름이다.
CREATE TABLE hidden_menus (
    menu_key  VARCHAR2(50 CHAR) PRIMARY KEY
);

-- 지금까지 코드에서 숨겨 두었던 신청서
INSERT INTO hidden_menus (menu_key) VALUES ('TRIP');
INSERT INTO hidden_menus (menu_key) VALUES ('PURCHASE');
