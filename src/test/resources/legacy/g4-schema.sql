-- 테스트용 옛 2cpu.co.kr(그누보드4) 표: 변환기가 읽는 칸만, H2 MySQL 모드. 행은 테스트가 넣습니다.
CREATE TABLE IF NOT EXISTS g4_member (
    mb_no INT AUTO_INCREMENT PRIMARY KEY,
    mb_id VARCHAR(255) NOT NULL,
    mb_password VARCHAR(255) NOT NULL DEFAULT '',
    mb_name VARCHAR(255) NOT NULL DEFAULT '',
    mb_nick VARCHAR(255) NOT NULL DEFAULT '',
    mb_nick_date DATE,
    mb_email VARCHAR(255) NOT NULL DEFAULT '',
    mb_level TINYINT NOT NULL DEFAULT 0,
    mb_point INT NOT NULL DEFAULT 0,
    mb_datetime DATETIME,
    mb_today_login DATETIME,
    mb_leave_date VARCHAR(8) NOT NULL DEFAULT '',
    mb_intercept_date VARCHAR(8) NOT NULL DEFAULT '',
    mb_email_certify DATETIME,
    mb_signature TEXT,
    mb_profile TEXT,
    mb_open TINYINT NOT NULL DEFAULT 0,
    mb_hp VARCHAR(255) NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS g4_board (
    bo_table VARCHAR(20) PRIMARY KEY,
    gr_id VARCHAR(255) NOT NULL DEFAULT '',
    bo_subject VARCHAR(255) NOT NULL DEFAULT '',
    bo_notice TEXT
);
CREATE TABLE IF NOT EXISTS g4_write_free (
    wr_id INT AUTO_INCREMENT PRIMARY KEY,
    wr_num INT NOT NULL DEFAULT 0,
    wr_reply VARCHAR(10) NOT NULL DEFAULT '',
    wr_parent INT NOT NULL DEFAULT 0,
    wr_is_comment TINYINT NOT NULL DEFAULT 0,
    wr_comment INT NOT NULL DEFAULT 0,
    wr_comment_reply VARCHAR(5) NOT NULL DEFAULT '',
    ca_name VARCHAR(255) NOT NULL DEFAULT '',
    wr_option VARCHAR(40) NOT NULL DEFAULT '',
    wr_subject VARCHAR(255) NOT NULL DEFAULT '',
    wr_content TEXT,
    wr_hit INT NOT NULL DEFAULT 0,
    wr_good INT NOT NULL DEFAULT 0,
    wr_nogood INT NOT NULL DEFAULT 0,
    mb_id VARCHAR(255) NOT NULL DEFAULT '',
    wr_name VARCHAR(255) NOT NULL DEFAULT '',
    wr_datetime DATETIME,
    wr_last VARCHAR(19) NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS g4_write_gone (
    wr_id INT AUTO_INCREMENT PRIMARY KEY,
    wr_num INT NOT NULL DEFAULT 0,
    wr_reply VARCHAR(10) NOT NULL DEFAULT '',
    wr_parent INT NOT NULL DEFAULT 0,
    wr_is_comment TINYINT NOT NULL DEFAULT 0,
    mb_id VARCHAR(255) NOT NULL DEFAULT ''
);
