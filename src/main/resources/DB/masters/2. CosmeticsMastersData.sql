BEGIN;

    -- Product Type Masters

	INSERT INTO public.pharma_product_type_master(
    product_type_id, created_at, created_by, is_active, modified_at, modified_by, product_type_name, product_category_id)
VALUES
    (1, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Care',                4),
    (2, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Eye Care',                 4),
    (3, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Fragrance',                4),
    (4, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Care',                4),
    (5, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Care',                 4),
    (6, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Makeup / Color Cosmetics', 4),
    (7, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Men''s Grooming',          4),
    (8, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Personal Hygiene',         4),
    (9, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Skin Care (Face)',         4)
    ON CONFLICT (product_type_id) DO NOTHING;


    -- Product Sub Type Masters

INSERT INTO public.pharma_product_sub_type_master(
    product_sub_type_id, created_at, created_by, is_active, modified_at, modified_by, product_sub_type_name, product_type_id)
VALUES
    -- Body Care (type 1)
    (1,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Lotion',           1),
    (2,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Cream',            1),
    (3,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Butter',           1),
    (4,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Wash',             1),
    (5,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Scrub',            1),
    (6,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Soap / Bathing Bar',    1),
    (7,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Shower Gel',            1),
    -- Eye Care (type 2)
    (8,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Under Eye Cream',       2),
    (9,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Eye Serum',             2),
    (10, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Eye Gel',               2),
    -- Fragrance (type 3)
    (11, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Perfume',               3),
    (12, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Deodorant',             3),
    (13, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Body Mist',             3),
    -- Hair Care (type 4)
    (14, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Shampoo',               4),
    (15, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Conditioner',           4),
    (16, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Oil',              4),
    (17, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Serum',            4),
    (18, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Mask',             4),
    (19, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Cream',            4),
    (20, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Gel',              4),
    (21, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Spray',            4),
    (22, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Color / Dye',      4),
    (23, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hair Removal Cream',    4),
    -- Lip Care (type 5)
    (24, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Balm',              5),
    (25, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Scrub',             5),
    (26, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Mask',              5),
    -- Makeup / Color Cosmetics (type 6)
    (27, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Foundation',            6),
    (28, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Compact Powder',        6),
    (29, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Loose Powder',          6),
    (30, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'BB Cream / CC Cream',   6),
    (31, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Primer',                6),
    (32, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Concealer',             6),
    (33, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Blush',                 6),
    (34, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Highlighter',           6),
    (35, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Kajal',                 6),
    (36, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Eyeliner',              6),
    (37, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Mascara',               6),
    (38, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Eyeshadow',             6),
    (39, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lipstick',              6),
    (40, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Gloss',             6),
    (41, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Lip Liner',             6),
    (42, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Nail Polish',           6),
    (43, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Makeup Remover',        6),
    -- Men's Grooming (type 7)
    (44, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Beard Oil',             7),
    (45, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Beard Wash',            7),
    (46, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'After Shave Lotion',    7),
    (47, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Shaving Cream / Foam',  7),
    -- Personal Hygiene (type 8)
    (48, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hand Wash',             8),
    (49, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Hand Sanitizer',        8),
    (50, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Intimate Wash',         8),
    (51, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Wet Wipes',             8),
    -- Skin Care (Face) (type 9)
    (52, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Wash / Cleanser',  9),
    (53, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Scrub',            9),
    (54, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Cream',            9),
    (55, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Serum',            9),
    (56, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Gel',              9),
    (57, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Mask',             9),
    (58, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Sunscreen',             9),
    (59, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Toner',                 9),
    (60, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Essence',               9),
    (61, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Face Oil',              9)
    ON CONFLICT (product_sub_type_id) DO NOTHING;

    -- Product Form Masters

INSERT INTO public.pharma_product_form_master(
    product_form_id, created_at, created_by, is_active, modified_at, modified_by, product_form_name, product_category_id)
VALUES
    (1,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Liquid',   4),
    (2,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Lotion',   4),
    (3,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Serum',    4),
    (4,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Oil',      4),
    (5,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Spray',    4),
    (6,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Mist',     4),
    (7,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Foam',     4),
    (8,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Cream',    4),
    (9,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Gel',      4),
    (10, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Paste',    4),
    (11, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Balm',     4),
    (12, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Wax',      4),
    (13, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Powder',   4),
    (14, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Solid',    4),
    (15, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Stick',    4),
    (16, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Roll-On',  4),
    (17, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Tablet',   4),
    (18, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Capsule',  4),
    (19, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Sachet',   4),
    (20, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Wipes',    4),
    (21, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Patch',    4),
    (22, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Soap Bar', 4),
    (23, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Kit',      4),
    (24, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Set',      4)
    ON CONFLICT (product_form_id) DO NOTHING;

    -- Skin Type Masters

    	INSERT INTO public.pharma_skin_type_master(
    skin_type_id, created_at, created_by, is_active, modified_at, modified_by, skin_type_name)
VALUES
    (1, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Normal Skin'),
    (2, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Dry Skin'),
    (3, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Oily Skin'),
    (4, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Combination Skin'),
    (5, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Sensitive Skin'),
    (6, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Acne-Prone Skin')
ON CONFLICT (skin_type_id) DO NOTHING;


    -- Hair Type Masters

    INSERT INTO public.pharma_hair_type_master(
    hair_type_id, created_at, created_by, hair_type_name, is_active, modified_at, modified_by)
VALUES
    (1, NOW(), 'SYSTEM', 'Normal Hair',  true, NOW(), 'SYSTEM'),
    (2, NOW(), 'SYSTEM', 'Dry Hair',     true, NOW(), 'SYSTEM'),
    (3, NOW(), 'SYSTEM', 'Oily Hair',    true, NOW(), 'SYSTEM'),
    (4, NOW(), 'SYSTEM', 'Damaged Hair', true, NOW(), 'SYSTEM'),
    (5, NOW(), 'SYSTEM', 'Frizzy Hair',  true, NOW(), 'SYSTEM'),
    (6, NOW(), 'SYSTEM', 'Curly Hair',   true, NOW(), 'SYSTEM')
    ON CONFLICT (hair_type_id) DO NOTHING;

    -- Net Quantity Type Masters

    INSERT INTO public.pharma_net_quantity_unit_master(
    net_quantity_unit_id, created_at, created_by, is_active, modified_at, modified_by, net_quantity_unit_name, product_category_id)
VALUES
    (1,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Millilitre (ml)', 4),
    (2,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Litre (L)',       4),
    (3,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Milligram (mg)',  4),
    (4,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Gram (g)',        4),
    (5,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Kilogram (kg)',   4),
    (6,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Tablet(s)',       4),
    (7,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Capsule(s)',      4),
    (8,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Sachet(s)',       4),
    (9,  NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Sheet(s)',        4),
    (10, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Patch(es)',       4),
    (11, NOW(), 'SYSTEM', true, NOW(), 'SYSTEM', 'Unit(s)',         4)
    ON CONFLICT (net_quantity_unit_id) DO NOTHING;

    -- Intended Use Area Masters

    INSERT INTO public.pharma_intended_use_area_master(
    intended_use_area_id, created_at, created_by, intended_use_area_name, is_active, modified_at, modified_by)
VALUES
    (1, NOW(), 'SYSTEM', 'Face',  true, NOW(), 'SYSTEM'),
    (2, NOW(), 'SYSTEM', 'Hair',  true, NOW(), 'SYSTEM'),
    (3, NOW(), 'SYSTEM', 'Body',  true, NOW(), 'SYSTEM'),
    (4, NOW(), 'SYSTEM', 'Lips',  true, NOW(), 'SYSTEM'),
    (5, NOW(), 'SYSTEM', 'Eyes',  true, NOW(), 'SYSTEM'),
    (6, NOW(), 'SYSTEM', 'Nails', true, NOW(), 'SYSTEM'),
    (7, NOW(), 'SYSTEM', 'Hands', true, NOW(), 'SYSTEM'),
    (8, NOW(), 'SYSTEM', 'Feet',  true, NOW(), 'SYSTEM')
    ON CONFLICT (intended_use_area_id) DO NOTHING;

    COMMIT;