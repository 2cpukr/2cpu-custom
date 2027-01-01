-- 배너 광고의 뒷일: 돌려준 돈을 보낸 때와, 산 회원에게 시작과 끝을 알린 때.
ALTER TABLE twocpu_spot_items ADD COLUMN refund_sent_at TIMESTAMP;
ALTER TABLE twocpu_spot_items ADD COLUMN start_told_at TIMESTAMP;
ALTER TABLE twocpu_spot_items ADD COLUMN end_told_at TIMESTAMP;

-- 발행한 세금계산서의 금액. 그 뒤에 돈을 돌려주면 받은 돈과 달라져 고쳐 발행할 것이 된다.
ALTER TABLE twocpu_spot_orders ADD COLUMN tax_issued_won INTEGER;
UPDATE twocpu_spot_orders SET tax_issued_won = amount WHERE tax_issued_at IS NOT NULL;
