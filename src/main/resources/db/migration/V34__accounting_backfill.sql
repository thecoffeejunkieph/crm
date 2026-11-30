-- Past cash lands as Unassigned (account_id NULL); each statement skips sources that already have a live movement.
INSERT INTO cash_movement (account_id, occurred_on, direction, amount, activity, line, source_type, source_id, description)
SELECT NULL, p.received_on, 'IN', p.cash_amount, 'OPERATING', 'CUSTOMER_RECEIPTS', 'CUSTOMER_PAYMENT', p.id,
       'Payment for ' || o.number
FROM payment p JOIN sales_order o ON o.id = p.order_id
WHERE p.status = 'VERIFIED' AND p.cash_amount > 0
  AND NOT EXISTS (SELECT 1 FROM cash_movement m WHERE m.source_type = 'CUSTOMER_PAYMENT' AND m.source_id = p.id
                  AND m.direction = 'IN' AND m.reverses_id IS NULL AND m.reversed_by IS NULL);

INSERT INTO cash_movement (account_id, occurred_on, direction, amount, activity, line, source_type, source_id, description)
SELECT NULL, r.paid_on, 'OUT', r.amount, 'OPERATING', 'REFUNDS', 'REFUND', r.id, 'Refund ' || r.credit_memo_no
FROM refund r
WHERE r.status = 'PAID' AND r.paid_on IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM cash_movement m WHERE m.source_type = 'REFUND' AND m.source_id = r.id
                  AND m.direction = 'OUT' AND m.reverses_id IS NULL AND m.reversed_by IS NULL);

INSERT INTO cash_movement (account_id, occurred_on, direction, amount, activity, line, source_type, source_id, description)
SELECT NULL, sp.paid_on, 'OUT', sp.amount, 'OPERATING', 'SUPPLIER_PAYMENTS', 'SUPPLIER_PAYMENT', sp.id,
       'Payment to ' || s.code
FROM supplier_payment sp JOIN supplier s ON s.id = sp.supplier_id
WHERE NOT EXISTS (SELECT 1 FROM cash_movement m WHERE m.source_type = 'SUPPLIER_PAYMENT' AND m.source_id = sp.id
                  AND m.direction = 'OUT' AND m.reverses_id IS NULL AND m.reversed_by IS NULL);

INSERT INTO cash_movement (account_id, occurred_on, direction, amount, activity, line, source_type, source_id, description)
SELECT NULL, (a.month + interval '1 month - 1 day')::date, 'OUT', a.amount, 'OPERATING', 'ADVERTISING', 'AD_SPEND', a.id,
       'Ad spend ' || ls.name
FROM ad_spend a JOIN lead_source ls ON ls.id = a.source_id
WHERE a.amount > 0
  AND NOT EXISTS (SELECT 1 FROM cash_movement m WHERE m.source_type = 'AD_SPEND' AND m.source_id = a.id
                  AND m.direction = 'OUT' AND m.reverses_id IS NULL AND m.reversed_by IS NULL);
