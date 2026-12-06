-- The weighted average cost is kept with 4 decimals (was 2): on cheap items sold by the thousand, rounding the
-- average to the cent at every purchase drifted the stock value and the margin. Copies of the cost follow it.
-- Precision grows with the scale so no integer digit is lost.
ALTER TABLE products ALTER COLUMN purchase_price TYPE numeric(38, 4);
ALTER TABLE invoice_lines ALTER COLUMN unit_cost TYPE numeric(16, 4);
ALTER TABLE stock_waste_records ALTER COLUMN unit_cost TYPE numeric(16, 4);
ALTER TABLE landed_cost_allocations ALTER COLUMN unit_cost_before TYPE numeric(16, 4);
ALTER TABLE landed_cost_allocations ALTER COLUMN unit_cost_after TYPE numeric(16, 4);
ALTER TABLE production_orders ALTER COLUMN unit_cost TYPE numeric(17, 4);
ALTER TABLE production_order_lines ALTER COLUMN unit_cost TYPE numeric(17, 4);
