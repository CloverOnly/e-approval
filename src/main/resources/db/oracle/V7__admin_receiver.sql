-- 지금 있는 관리자 계정도 접수할 수 있게 한다. 필요 없으면 관리 화면에서 끌 수 있다.
INSERT INTO user_roles (user_id, role)
SELECT user_id, 'RECEIVER' FROM user_roles WHERE role = 'ADMIN' AND NOT EXISTS (SELECT 1 FROM user_roles r WHERE r.user_id = user_roles.user_id AND r.role = 'RECEIVER');
