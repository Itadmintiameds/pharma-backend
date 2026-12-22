-- Add EDIT to the Products feature (Products module).
-- Looks rows up by name rather than id, so it works in dev, test and prod.
-- Safe to run more than once: inserts only if the mapping is missing.

BEGIN;

-- 1. Before: current permissions on Products
SELECT f.feature_id, f.feature_code, p.permission_id, p.permission_name
FROM pharma_feature f
JOIN pharma_module m              ON m.module_id = f.module_id
JOIN pharma_feature_permission fp ON fp.feature_id = f.feature_id
JOIN pharma_permission p          ON p.permission_id = fp.permission_id
WHERE m.module_name = 'Products' AND f.feature_code = 'PRODUCTS'
ORDER BY p.permission_id;

-- 2. Insert the EDIT mapping only if it is not already there
INSERT INTO pharma_feature_permission (feature_id, permission_id)
SELECT f.feature_id, p.permission_id
FROM pharma_feature f
JOIN pharma_module m     ON m.module_id = f.module_id
JOIN pharma_permission p ON p.permission_name = 'EDIT'
WHERE m.module_name = 'Products'
  AND f.feature_code = 'PRODUCTS'
  AND NOT EXISTS (
        SELECT 1 FROM pharma_feature_permission x
        WHERE x.feature_id = f.feature_id AND x.permission_id = p.permission_id
  )
ON CONFLICT DO NOTHING;

-- 3. After: should now list VIEW and EDIT
SELECT f.feature_id, f.feature_code, p.permission_id, p.permission_name
FROM pharma_feature f
JOIN pharma_module m              ON m.module_id = f.module_id
JOIN pharma_feature_permission fp ON fp.feature_id = f.feature_id
JOIN pharma_permission p          ON p.permission_id = fp.permission_id
WHERE m.module_name = 'Products' AND f.feature_code = 'PRODUCTS'
ORDER BY p.permission_id;

COMMIT;
