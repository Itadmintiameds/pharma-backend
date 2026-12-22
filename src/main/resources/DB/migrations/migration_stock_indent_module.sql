-- Add the Stock Indent module, its STOCK_INDENT feature, and the VIEW, CREATE
-- and EDIT permissions on it.
-- Why: StockIndentController checks STOCK_INDENT/STOCK_INDENT/{VIEW,CREATE,EDIT}.
-- Those codes are built from pharma_module.module_name ('Stock Indent' ->
-- STOCK_INDENT) and pharma_feature.feature_code, so without these rows every
-- user except SUPER ADMIN is refused on /stock-indent.
-- Looks rows up by name rather than id, so it works in dev, test and prod.
-- Safe to run more than once: every insert skips rows that already exist.
-- This does not give the permission to any user: grant it per user in
-- User Management afterwards.

BEGIN;

-- 1. Before: Stock Indent module, feature and permissions (expect no rows)
SELECT m.module_id, m.module_name, f.feature_id, f.feature_code, p.permission_name
FROM pharma_module m
LEFT JOIN pharma_feature f            ON f.module_id = m.module_id
LEFT JOIN pharma_feature_permission fp ON fp.feature_id = f.feature_id
LEFT JOIN pharma_permission p          ON p.permission_id = fp.permission_id
WHERE m.module_name = 'Stock Indent'
ORDER BY p.permission_id;

-- 2. Move the id sequences past the existing rows, so the inserts below do not
--    collide with ids seeded explicitly. (No-op if a table has no sequence.)
SELECT setval(pg_get_serial_sequence('public.pharma_module', 'module_id'),
              (SELECT COALESCE(MAX(module_id), 0) + 1 FROM public.pharma_module), false);
SELECT setval(pg_get_serial_sequence('public.pharma_feature', 'feature_id'),
              (SELECT COALESCE(MAX(feature_id), 0) + 1 FROM public.pharma_feature), false);

-- 3. Module
INSERT INTO pharma_module (module_name)
VALUES ('Stock Indent')
ON CONFLICT (module_name) DO NOTHING;

-- 4. Feature, linked to the module by name
INSERT INTO pharma_feature (module_id, feature_name, feature_code)
SELECT m.module_id, 'Stock Indent', 'STOCK_INDENT'
FROM pharma_module m
WHERE m.module_name = 'Stock Indent'
ON CONFLICT (feature_code) DO NOTHING;

-- 5. Allowed permissions on the feature: VIEW, CREATE, EDIT
INSERT INTO pharma_feature_permission (feature_id, permission_id)
SELECT f.feature_id, p.permission_id
FROM pharma_feature f
JOIN pharma_module m     ON m.module_id = f.module_id
JOIN pharma_permission p ON p.permission_name IN ('VIEW', 'CREATE', 'EDIT')
WHERE m.module_name = 'Stock Indent'
  AND f.feature_code = 'STOCK_INDENT'
  AND NOT EXISTS (
        SELECT 1 FROM pharma_feature_permission x
        WHERE x.feature_id = f.feature_id AND x.permission_id = p.permission_id
  )
ON CONFLICT DO NOTHING;

-- 6. After: should list one module, one feature, and VIEW, CREATE, EDIT
SELECT m.module_id, m.module_name, f.feature_id, f.feature_code, p.permission_name
FROM pharma_module m
LEFT JOIN pharma_feature f            ON f.module_id = m.module_id
LEFT JOIN pharma_feature_permission fp ON fp.feature_id = f.feature_id
LEFT JOIN pharma_permission p          ON p.permission_id = fp.permission_id
WHERE m.module_name = 'Stock Indent'
ORDER BY p.permission_id;

COMMIT;
