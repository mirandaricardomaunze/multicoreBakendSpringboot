-- Supplier invoice on the purchase (number and date) and the supplier's payment term, from which the due date and
-- the payables ageing follow. One supplier invoice number is recorded once per supplier among live purchases.
ALTER TABLE suppliers ADD COLUMN IF NOT EXISTS payment_term_days integer NOT NULL DEFAULT 30;
ALTER TABLE purchases ADD COLUMN IF NOT EXISTS supplier_invoice_number varchar(60);
ALTER TABLE purchases ADD COLUMN IF NOT EXISTS supplier_invoice_date date;
CREATE UNIQUE INDEX IF NOT EXISTS uk_purchases_supplier_invoice
    ON purchases (supplier_id, lower(supplier_invoice_number))
    WHERE supplier_invoice_number IS NOT NULL AND status <> 'CANCELLED';
