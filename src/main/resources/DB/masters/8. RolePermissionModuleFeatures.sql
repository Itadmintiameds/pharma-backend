-- Pharma RBAC seed (idempotent)
-- roles, permissions, modules, features, feature->permission mapping
-- Uses explicit IDs + ON CONFLICT DO NOTHING; safe to re-run.

BEGIN;

-- Roles
INSERT INTO public.pharma_roles (role_id, role_name) VALUES
    (1, 'SUPER ADMIN'),
    (2, 'ADMIN'),
    (3, 'DESKROLE'),
    (4, 'WAREHOUSE MANAGER')
ON CONFLICT (role_id) DO NOTHING;

-- Permissions (id 5 is ACTIVATE_DEACTIVATE, was APPROVE)
INSERT INTO public.pharma_permission (permission_id, permission_name) VALUES
    (1, 'VIEW'),
    (2, 'CREATE'),
    (3, 'EDIT'),
    (4, 'DELETE'),
    (5, 'ACTIVATE_DEACTIVATE'),
    (6, 'PRINT'),
    (7, 'EXPORT')
ON CONFLICT (permission_id) DO NOTHING;

-- Modules (1..15, in display order)
INSERT INTO public.pharma_module (module_id, module_name) VALUES
    (1, 'Purchase'),
    (2, 'Sales'),
    (3, 'Warehouse Distribution'),
    (4, 'Warehouse Receipt'),
    (5, 'Inter Store Transfer'),
    (6, 'Products'),
    (7, 'User Management'),
    (8, 'Set Up Business'),
    (9, 'Sales Return'),
    (10, 'Purchase Return'),
    (11, 'Warehouse Return'),
    (12, 'Supplier Master'),
    (13, 'Supplier Payment'),
    (14, 'Stock Adjustment'),
    (15, 'Stock Indent')
ON CONFLICT (module_name) DO NOTHING;

-- Features (one per module, feature_id aligned to module_id)
INSERT INTO public.pharma_feature (feature_id, module_id, feature_name, feature_code) VALUES
    (1, 1, 'Purchase',               'PURCHASE'),
    (2, 2, 'Sales',                  'SALES'),
    (3, 3, 'Warehouse Distribution', 'WAREHOUSE_DISTRIBUTION'),
    (4, 4, 'Warehouse Receipt',      'WAREHOUSE_RECEIPT'),
    (5, 5, 'Inter Store Transfer',   'INTER_STORE_TRANSFER'),
    (6, 6, 'Products',               'PRODUCTS'),
    (7, 7, 'User Management',        'USER_MANAGEMENT'),
    (8, 8, 'Set Up Business',        'SET_UP_BUSINESS'),
    (9, 9, 'Sales Return',           'SALES_RETURN'),
    (10, 10, 'Purchase Return',      'PURCHASE_RETURN'),
    (11, 11, 'Warehouse Return',     'WAREHOUSE_RETURN'),
    (12, 12, 'Supplier Master',      'SUPPLIER_MASTER'),
    (13, 13, 'Supplier Payment',     'SUPPLIER_PAYMENT'),
    (14, 14, 'Stock Adjustment',     'STOCK_ADJUSTMENT'),
    (15, 15, 'Stock Indent',         'STOCK_INDENT')
ON CONFLICT (feature_code) DO NOTHING;

-- Feature -> Permission mapping (allowed permissions per feature)
-- (feature_id, permission_id)
--   VIEW=1 CREATE=2 EDIT=3 DELETE=4 ACTIVATE_DEACTIVATE=5 PRINT=6 EXPORT=7
INSERT INTO public.pharma_feature_permission (feature_id, permission_id) VALUES
    -- Purchase: View, Create, Export
    (1, 1), (1, 2), (1, 7),
    -- Sales: View, Create, Print, Export
    (2, 1), (2, 2), (2, 6), (2, 7),
    -- Warehouse Distribution: View, Create, Print, Export
    (3, 1), (3, 2), (3, 6), (3, 7),
    -- Warehouse Receipt: View, Create, Print, Export
    (4, 1), (4, 2), (4, 6), (4, 7),
    -- Inter Store Transfer: View, Create, Print
    (5, 1), (5, 2), (5, 6),
    -- Products: View
    (6, 1),
    -- User Management: View, Create, Edit, Activate/Deactivate, Export
    (7, 1), (7, 2), (7, 3), (7, 5), (7, 7),
    -- Set Up Business: View, Create, Edit
    (8, 1), (8, 2), (8, 3),
    -- Sales Return: View, Create
    (9, 1), (9, 2),
    -- Purchase Return: View, Create, Edit
    (10, 1), (10, 2), (10, 3),
    -- Warehouse Return: View, Create, Edit
    (11, 1), (11, 2), (11, 3),
    -- Supplier Master: View, Create, Edit
    (12, 1), (12, 2), (12, 3),
    -- Supplier Payment: View, Create
    (13, 1), (13, 2),
    -- Stock Adjustment: View, Create
    (14, 1), (14, 2),
    -- Stock Indent: View, Create, Edit
    (15, 1), (15, 2), (15, 3)
ON CONFLICT (feature_id, permission_id) DO NOTHING;

-- GST masters
INSERT INTO pharma_gst_master
(
    gst_id,
    gst_percentage,
    is_active,
    created_by,
    created_at,
    modified_by,
    modified_at
)
VALUES
(1, '0%', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP),
(2, '5%', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP),
(3, '12%', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP),
(4, '18%', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP),
(5, '28%', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP),
(6, 'Exempted', true, 'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP)
ON CONFLICT DO NOTHING;

-- The explicit ids above leave the identity sequences at 1, so the next row
-- the app inserts would collide. Move each sequence past the seeded rows.
-- (setval on a NULL sequence name is a no-op if a table has no sequence.)
SELECT setval(pg_get_serial_sequence('public.pharma_roles', 'role_id'),
              (SELECT COALESCE(MAX(role_id), 0) + 1 FROM public.pharma_roles), false);
SELECT setval(pg_get_serial_sequence('public.pharma_permission', 'permission_id'),
              (SELECT COALESCE(MAX(permission_id), 0) + 1 FROM public.pharma_permission), false);
SELECT setval(pg_get_serial_sequence('public.pharma_module', 'module_id'),
              (SELECT COALESCE(MAX(module_id), 0) + 1 FROM public.pharma_module), false);
SELECT setval(pg_get_serial_sequence('public.pharma_feature', 'feature_id'),
              (SELECT COALESCE(MAX(feature_id), 0) + 1 FROM public.pharma_feature), false);
SELECT setval(pg_get_serial_sequence('public.pharma_gst_master', 'gst_id'),
              (SELECT COALESCE(MAX(gst_id), 0) + 1 FROM public.pharma_gst_master), false);

COMMIT;

-- Verify:
-- SELECT * FROM public.pharma_permission ORDER BY permission_id;
-- SELECT * FROM public.pharma_module     ORDER BY module_id;
-- SELECT * FROM public.pharma_feature    ORDER BY feature_id;
-- SELECT f.feature_name, p.permission_name
--   FROM public.pharma_feature_permission fp
--   JOIN public.pharma_feature    f ON f.feature_id    = fp.feature_id
--   JOIN public.pharma_permission p ON p.permission_id = fp.permission_id
--  ORDER BY f.feature_id, p.permission_id;

