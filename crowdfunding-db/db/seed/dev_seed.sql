-- =====================================================================
-- 개발용 더미 데이터 (재실행 가능)
--  * 실행하면 모든 테이블의 기존 데이터를 비우고(TRUNCATE) 아래 데이터로 다시 채움
--  * TRUNCATE는 AUTO_INCREMENT도 1로 되돌리므로 ID가 항상 같은 값(1, 2, 3 ...)으로 들어감
-- =====================================================================
USE crowdfunding;
 
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE review;
TRUNCATE TABLE support;
TRUNCATE TABLE project_approval;
TRUNCATE TABLE reward;
TRUNCATE TABLE interest;
TRUNCATE TABLE project_image;
TRUNCATE TABLE project;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

