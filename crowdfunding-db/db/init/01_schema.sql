-- =====================================================================
-- 크라우드펀딩 DB 스키마 (MySQL 8.0.16+ 권장: CHECK 제약조건이 실제로 동작함)
-- 실행 방법: MySQL Workbench > File > Open SQL Script > 번개(⚡) 버튼으로 전체 실행
--
-- [변경 이력] Notion "DB 테이블 세팅" 반영
--  * 상태/유형 컬럼 TINYINT → ENUM(문자열) (교수님 피드백)
--  * funding_support → support 테이블명 변경
--  * users.contact, project.progress_status, reward.sold_out_status, support.reward_count 추가
--  * project.project_status → approval_status, reward.stock_quantity → total_count,
--    support.supported_at → processed_at 이름 변경
--  * ENUM 값은 ERDCloud "fusion project ERD"의 도메인 값을 따름 (각 컬럼 COMMENT 참고)
--  * project.category 값은 팀에서 정한 카테고리 8종을 영문 소문자로 표기
-- =====================================================================

CREATE DATABASE IF NOT EXISTS crowdfunding
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE crowdfunding;

-- ---------------------------------------------------------------------
-- 1. users (사용자)
-- ---------------------------------------------------------------------
CREATE TABLE users (
  user_id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '사용자 ID',
  login_id        VARCHAR(50)  NOT NULL COMMENT '로그인 ID',
  password        VARCHAR(255) NOT NULL COMMENT '비밀번호 (반드시 bcrypt 등 해시값 저장)',
  role            ENUM('supporter', 'maker', 'admin')
                               NOT NULL DEFAULT 'supporter' COMMENT '사용자 유형 (supporter=서포터, maker=메이커, admin=관리자)',
  name            VARCHAR(50)  NOT NULL COMMENT '이름',
  contact         VARCHAR(20)  NOT NULL COMMENT '연락처 (예: 010-1234-5678)',
  nickname        VARCHAR(50)  NOT NULL COMMENT '별명',
  email           VARCHAR(255) NOT NULL COMMENT '이메일',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '가입 날짜',
  address         VARCHAR(255) NULL COMMENT '주소',
  detail_address  VARCHAR(255) NULL COMMENT '상세 주소',
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_users_login_id (login_id),
  UNIQUE KEY uk_users_email (email),
  UNIQUE KEY uk_users_nickname (nickname)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='사용자';

-- ---------------------------------------------------------------------
-- 2. project (프로젝트)
--   * approval_status : 심사 상태 (심사 이력은 project_approval에 보관)
--   * progress_status : 펀딩 진행 상태
-- ---------------------------------------------------------------------
CREATE TABLE project (
  project_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '프로젝트 ID',
  user_id           BIGINT       NOT NULL COMMENT '사용자 ID (프로젝트 개설자)',
  title             VARCHAR(255) NOT NULL COMMENT '제목',
  subtitle          VARCHAR(255) NULL COMMENT '부제목',
  introduction      TEXT         NOT NULL COMMENT '소개',
  item_info         TEXT         NULL COMMENT '선물 소개',
  goal_amount       BIGINT       NOT NULL COMMENT '목표 금액',
  category          ENUM('tech', 'fashion', 'beauty', 'food', 'living', 'hobby', 'pet', 'culture')
                                 NOT NULL COMMENT '카테고리 (tech=테크·가전, fashion=패션·잡화, beauty=뷰티, food=푸드, living=홈·리빙, hobby=취미·문구, pet=반려동물, culture=문화·레저)',
  funding_start_at  DATETIME     NULL COMMENT '시작일',
  funding_end_at    DATETIME     NULL COMMENT '마감일',
  payment_due_at    DATETIME     NULL COMMENT '예정 결제일',
  delivery_start_at DATETIME     NULL COMMENT '배송 시작일',
  approval_status   ENUM('awaiting', 'approved', 'unapproved')
                                 NOT NULL DEFAULT 'awaiting' COMMENT '심사 상태 (awaiting=심사대기, approved=승인, unapproved=반려)',
  progress_status   ENUM('ready', 'ongoing', 'success', 'fail')
                                 NOT NULL DEFAULT 'ready' COMMENT '진행 상태 (ready=준비 중, ongoing=진행 중, success=성공, fail=실패)',
  PRIMARY KEY (project_id),
  CONSTRAINT fk_project_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT ck_project_goal   CHECK (goal_amount > 0),
  CONSTRAINT ck_project_period CHECK (funding_end_at > funding_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='프로젝트';

-- ---------------------------------------------------------------------
-- 3. project_image (프로젝트 사진)
--   * BLOB은 최대 64KB라 일반 이미지가 들어가지 않으므로 MEDIUMBLOB(16MB) 사용
--   * 서버/외부 스토리지에 올리기로 결정하면:
--       img_blob MEDIUMBLOB  →  img_url VARCHAR(500)  로 교체
-- ---------------------------------------------------------------------
CREATE TABLE project_image (
  image_id      BIGINT     NOT NULL AUTO_INCREMENT COMMENT '사진 ID',
  project_id    BIGINT     NOT NULL COMMENT '프로젝트 ID',
  img_blob      MEDIUMBLOB NOT NULL COMMENT '사진 파일',
  is_thumbnail  BOOLEAN    NOT NULL DEFAULT FALSE COMMENT '대표 사진 여부',
  sort_order    INT        NOT NULL DEFAULT 0 COMMENT '노출 순서',
  created_at    DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '업로드 일시',
  PRIMARY KEY (image_id),
  CONSTRAINT fk_project_image_project_id
    FOREIGN KEY (project_id) REFERENCES project (project_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='프로젝트 사진';

-- ---------------------------------------------------------------------
-- 4. interest (관심 프로젝트)
-- ---------------------------------------------------------------------
CREATE TABLE interest (
  like_id     BIGINT   NOT NULL AUTO_INCREMENT COMMENT '좋아요 ID',
  user_id     BIGINT   NOT NULL COMMENT '사용자 ID',
  project_id  BIGINT   NOT NULL COMMENT '프로젝트 ID',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '좋아요 시각',
  PRIMARY KEY (like_id),
  UNIQUE KEY uk_interest_user_project (user_id, project_id),  -- 중복 좋아요 방지
  KEY idx_interest_project (project_id),
  CONSTRAINT fk_interest_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_interest_project
    FOREIGN KEY (project_id) REFERENCES project (project_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='관심 프로젝트';

-- ---------------------------------------------------------------------
-- 5. reward (펀딩 보상)
-- ---------------------------------------------------------------------
CREATE TABLE reward (
  reward_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '보상 ID',
  project_id       BIGINT       NOT NULL COMMENT '프로젝트 ID',
  title            VARCHAR(50)  NOT NULL COMMENT '보상 이름',
  content          VARCHAR(255) NULL COMMENT '보상 내용',
  img_blob         MEDIUMBLOB   NULL COMMENT '보상 사진 (img_url VARCHAR(500)로 교체 가능)',
  total_count      INT          NOT NULL DEFAULT 0 COMMENT '총수량',
  price            BIGINT       NOT NULL COMMENT '보상 가격',
  sold_out_status  BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '소진 상태 (0=소진 안 됨, 1=소진). 등록 시 0, 리워드가 매진되면 1',
  PRIMARY KEY (reward_id),
  KEY idx_reward_project (project_id),
  CONSTRAINT fk_reward_project
    FOREIGN KEY (project_id) REFERENCES project (project_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT ck_reward_total_count CHECK (total_count >= 0),
  CONSTRAINT ck_reward_price       CHECK (price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='펀딩 보상';

-- ---------------------------------------------------------------------
-- 6. project_approval (프로젝트 심사 이력)
-- ---------------------------------------------------------------------
CREATE TABLE project_approval (
  approval_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '심사 ID',
  project_id      BIGINT       NOT NULL COMMENT '프로젝트 ID',
  project_status  ENUM('awaiting', 'approved', 'unapproved')
                               NOT NULL DEFAULT 'awaiting' COMMENT '심사 상태 (awaiting=심사대기, approved=승인, unapproved=반려)',
  reject_reason   VARCHAR(500) NULL COMMENT '거절 사유',
  eval_at         DATETIME     NULL COMMENT '심사 날짜',
  submission_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '심사 요청 날짜',
  PRIMARY KEY (approval_id),
  CONSTRAINT fk_approval_project
    FOREIGN KEY (project_id) REFERENCES project (project_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='프로젝트 심사 이력';

-- ---------------------------------------------------------------------
-- 7. support (후원)  ※ 기존 funding_support
-- ---------------------------------------------------------------------
CREATE TABLE support (
  support_id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '후원 ID',
  reward_id                BIGINT       NOT NULL COMMENT '보상 ID',
  user_id                  BIGINT       NOT NULL COMMENT '사용자 ID (후원자)',
  reward_count             INT          NOT NULL DEFAULT 1 COMMENT '리워드 개수',
  processed_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '처리 날짜',
  recipient_name           VARCHAR(50)  NOT NULL COMMENT '수령인 이름',
  recipient_contact        VARCHAR(20)  NOT NULL COMMENT '수령인 연락처',
  delivery_address         VARCHAR(255) NOT NULL COMMENT '배송 주소',
  delivery_detail_address  VARCHAR(255) NULL COMMENT '배송 상세 주소',
  cancel_status            BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '후원 취소 여부 (FALSE=정상, TRUE=취소)',
  PRIMARY KEY (support_id),
  KEY idx_support_reward (reward_id),
  CONSTRAINT fk_support_reward
    FOREIGN KEY (reward_id) REFERENCES reward (reward_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_support_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT ck_support_reward_count CHECK (reward_count >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='후원';

-- ---------------------------------------------------------------------
-- 8. review (후기)
--   * support_id UNIQUE → 후원 1건당 후기 최대 1개 (ERD의 0..1 관계)
--   * score는 DECIMAL 기본값(10,0)이면 4.5가 5로 반올림되므로 DECIMAL(2,1) 지정
-- ---------------------------------------------------------------------
CREATE TABLE review (
  review_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '후기 ID',
  support_id  BIGINT       NOT NULL COMMENT '후원 ID',
  content     TEXT         NOT NULL COMMENT '후기 내용',
  score       DECIMAL(2,1) NOT NULL COMMENT '후기 별점 (0.0 ~ 5.0)',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 날짜',
  PRIMARY KEY (review_id),
  UNIQUE KEY uk_review_support (support_id),
  CONSTRAINT fk_review_support
    FOREIGN KEY (support_id) REFERENCES support (support_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT ck_review_score CHECK (score BETWEEN 0 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='후기';
