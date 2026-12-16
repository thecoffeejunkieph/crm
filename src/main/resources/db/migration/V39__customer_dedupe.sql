-- One customer per email (spec 2026-12-15). Existing duplicates rule out a unique index; CustomerEmails enforces it.
UPDATE customer SET email = 'customer-' || id || '@placeholder.invalid' WHERE email IS NULL OR trim(email) = '';
CREATE INDEX customer_email_idx ON customer (lower(email));
ALTER TABLE customer ADD COLUMN merged_into_id bigint REFERENCES customer(id);
CREATE INDEX customer_merged_into_idx ON customer (merged_into_id);
