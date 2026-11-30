-- Cost of goods frozen on the invoice at issue, so revising an order never changes an earlier month's P&L
-- (spec 2026-11-30-accounting, "P&L"). Existing invoices are backfilled from their order's current lines.
ALTER TABLE invoice ADD COLUMN cogs_amount numeric(14,2),
  ADD COLUMN missing_cost_lines int NOT NULL DEFAULT 0;

UPDATE invoice i SET cogs_amount = coalesce(c.cogs, 0), missing_cost_lines = coalesce(c.missing, 0)
  FROM invoice x LEFT JOIN (SELECT order_id, round(sum(unit_cost * qty), 2) cogs,
                                   count(*) FILTER (WHERE unit_cost IS NULL) missing
                              FROM order_line GROUP BY order_id) c ON c.order_id = x.order_id
 WHERE x.id = i.id;
