-- Supplier returns (DF) get their own stock movement type instead of a negative PURCHASE.
-- Earlier returns keep PURCHASE: they cannot be told apart from other purchase movements with certainty.
ALTER TABLE stock_movements DROP CONSTRAINT IF EXISTS stock_movements_movement_type_check;
ALTER TABLE stock_movements ADD CONSTRAINT stock_movements_movement_type_check
    CHECK (movement_type IN ('PURCHASE', 'ENTRY', 'SALE', 'TRANSFER', 'ADJUSTMENT', 'RETURN', 'REVERSAL', 'WASTE',
                             'PRODUCTION', 'SUPPLIER_RETURN'));
