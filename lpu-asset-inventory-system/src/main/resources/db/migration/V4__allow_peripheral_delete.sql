-- Bundled mouse, keyboard, and monitor rows can be removed when their checkbox is cleared.
-- Every other inventory delete, including assignment history, stays rejected.
CREATE OR REPLACE FUNCTION reject_inventory_delete()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_TABLE_NAME = 'assets'
        AND current_setting('asset.allow_peripheral_delete', true) = 'on'
        AND OLD.category IN ('MOUSE', 'KEYBOARD', 'MONITOR') THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Historical inventory records cannot be deleted';
END;
$$;
