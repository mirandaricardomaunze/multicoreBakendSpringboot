-- System products priced by the document that issues them (CRM labour at the rate of the work date).
-- The CRM support products are flagged when next provided; existing ones are flagged here too.
ALTER TABLE products ADD COLUMN IF NOT EXISTS price_from_document BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE products SET price_from_document = TRUE
WHERE sku IN ('SERV-TEC', 'PECAS-SUP') OR sku LIKE 'SERV-TEC-%' OR sku LIKE 'PECAS-SUP-%';
