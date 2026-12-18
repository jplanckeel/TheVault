-- When the eBay quoting last tried an item, found listings or not. Items eBay returns
-- nothing for wait for the normal refresh delay instead of heading every batch.
ALTER TABLE items ADD COLUMN IF NOT EXISTS ebay_checked_at TIMESTAMPTZ;
