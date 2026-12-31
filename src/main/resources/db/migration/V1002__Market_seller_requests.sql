-- 장터 판매자 신청(com.javaboard.sites.twocpu.seller): 회원마다 한 줄. 판매자인지는 회원그룹이 정하고, 여기에는 신청이 어떻게 되었는지만 둔다.
CREATE TABLE twocpu_seller_requests (
    user_id BIGINT PRIMARY KEY,
    goods VARCHAR(100),
    status VARCHAR(10) NOT NULL,
    changed_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_twocpu_seller_requests_user FOREIGN KEY (user_id) REFERENCES users (id)
);
CREATE INDEX idx_twocpu_seller_requests_status ON twocpu_seller_requests (status, changed_at);
