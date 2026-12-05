-- Customers, orders and deliveries point at the Settings lists instead of hard-coded codes (spec 2026-12-04-settings-lists-profit, section 4).
ALTER TABLE customer ADD COLUMN payment_term_id bigint NOT NULL DEFAULT 1 REFERENCES payment_term;
ALTER TABLE customer ADD COLUMN shipping_method_id bigint REFERENCES shipping_method;
ALTER TABLE sales_order ADD COLUMN payment_term_id bigint NOT NULL DEFAULT 1 REFERENCES payment_term;
ALTER TABLE delivery_order ADD COLUMN shipping_method_id bigint REFERENCES shipping_method;

UPDATE customer SET payment_term_id = CASE payment_terms
    WHEN 'NET_15' THEN 2 WHEN 'NET_30' THEN 3 WHEN 'NET_60' THEN 4 ELSE 1 END,
  shipping_method_id = CASE preferred_shipping
    WHEN 'LALAMOVE' THEN 1 WHEN 'CAPEX' THEN 2 WHEN 'AP_CARGO' THEN 3 WHEN 'MORETA_SHIPPING_LINES' THEN 4
    WHEN 'DROP_AND_GO' THEN 5 WHEN 'SELF_PICKUP' THEN 6 END;
UPDATE sales_order SET payment_term_id = CASE payment_terms
    WHEN 'NET_15' THEN 2 WHEN 'NET_30' THEN 3 WHEN 'NET_60' THEN 4 ELSE 1 END;
UPDATE delivery_order SET shipping_method_id = CASE shipping_method
    WHEN 'LALAMOVE' THEN 1 WHEN 'CAPEX' THEN 2 WHEN 'AP_CARGO' THEN 3 WHEN 'MORETA_SHIPPING_LINES' THEN 4
    WHEN 'DROP_AND_GO' THEN 5 WHEN 'SELF_PICKUP' THEN 6 END
  WHERE shipping_method IS NOT NULL;

-- Shipping columns had no CHECK: refuse to drop a value the mapping above doesn't know.
DO $$
DECLARE bad text;
BEGIN
  SELECT preferred_shipping INTO bad FROM customer
    WHERE preferred_shipping IS NOT NULL AND shipping_method_id IS NULL LIMIT 1;
  IF bad IS NULL THEN
    SELECT shipping_method INTO bad FROM delivery_order
      WHERE shipping_method IS NOT NULL AND shipping_method_id IS NULL LIMIT 1;
  END IF;
  IF bad IS NOT NULL THEN
    RAISE EXCEPTION 'Unmapped shipping code: %', bad;
  END IF;
END $$;

ALTER TABLE customer DROP COLUMN payment_terms, DROP COLUMN preferred_shipping;
ALTER TABLE sales_order DROP COLUMN payment_terms;
ALTER TABLE delivery_order DROP COLUMN shipping_method;

CREATE INDEX customer_payment_term_idx ON customer (payment_term_id);
CREATE INDEX customer_shipping_method_idx ON customer (shipping_method_id);
CREATE INDEX sales_order_payment_term_idx ON sales_order (payment_term_id);
