BEGIN;

-- Generated INSERT statements for public.pharma_purchase_smallest_unit_master
-- Source: "Packaging & Order Details" master document
-- created_at/modified_at = CURRENT_TIMESTAMP, created_by/modified_by = 'system', is_active = TRUE
--
-- NOTE ON CATEGORY MAPPING:
-- The document lists categories in the order Drugs, Supplements, Cosmetics, Food, ...
-- but product_category_id follows the reference table below (Food = 3, Cosmetics = 4).
-- Rows are mapped by category NAME, not by the document's section number.
--   1 = Drugs
--   2 = Supplements / Nutraceuticals
--   3 = Food & Infant Nutrition
--   4 = Cosmetic & Personal Care
--   5 = Consumable Medical Devices & Equipment
--   6 = Non-Consumable Medical Devices & Equipment
--
-- Column meaning (matches existing schema):
--   purchase_smallest_unit_name = document "Allowed Smallest Unit"
--   purchase_unit_name          = document "Purchase Unit"

INSERT INTO public.pharma_purchase_smallest_unit_master
	(purchase_smallest_unit_id, created_at, created_by, is_active, modified_at, modified_by, purchase_smallest_unit_name, purchase_unit_name, product_category_id)
VALUES
	-- ===== Category 1: Drugs =====
	(1,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tablet',          'Strip',          1),
	(2,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Capsule',         'Strip',          1),
	(3,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Softgel Capsule', 'Strip',          1),
	(4,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tablet',          'Blister',        1),
	(5,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Capsule',         'Blister',        1),
	(6,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Softgel Capsule', 'Blister',        1),
	(7,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Bottle',         1),
	(8,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tablet',          'Bottle',         1),
	(9,  CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Capsule',         'Bottle',         1),
	(10, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Softgel Capsule', 'Bottle',         1),
	(11, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tube',            'Tube',           1),
	(12, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Vial',            'Vial',           1),
	(13, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Ampoule',         'Ampoule',        1),
	(14, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Respule',         'Respule',        1),
	(15, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Dropper Bottle',  'Dropper Bottle', 1),
	(16, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Inhaler',         'Inhaler',        1),
	(17, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Pen',             'Pen',            1),
	(18, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Sachet',          'Sachet',         1),
	(19, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Pouch',           'Pouch',          1),
	(20, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Kit',             'Kit',            1),

	-- ===== Category 2: Supplements / Nutraceuticals =====
	(21, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Bottle',         2),
	(22, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tablet',          'Bottle',         2),
	(23, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Capsule',         'Bottle',         2),
	(24, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Softgel Capsule', 'Bottle',         2),
	(25, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Jar',             'Jar',            2),
	(26, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tablet',          'Jar',            2),
	(27, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Capsule',         'Jar',            2),
	(28, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Can',             'Can',            2),
	(29, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tube',            'Tube',           2),
	(30, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Sachet',          'Sachet',         2),
	(31, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Pouch',           'Pouch',          2),

	-- ===== Category 3: Food & Infant Nutrition =====
	(32, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Bottle',         3),
	(33, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Can',             'Can',            3),
	(34, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Jar',             'Jar',            3),
	(35, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Packet',          'Packet',         3),
	(36, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Pouch',           'Pouch',          3),
	(37, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Sachet',          'Sachet',         3),

	-- ===== Category 4: Cosmetic & Personal Care =====
	(38, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Bottle',         4),
	(39, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Tube',            'Tube',           4),
	(40, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Jar',             'Jar',            4),
	(41, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Pump Bottle',     'Pump Bottle',    4),
	(42, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Spray Bottle',    'Spray Bottle',   4),
	(43, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Roll On',         'Roll On',        4),
	(44, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Sachet',          'Sachet',         4),

	-- ===== Category 5: Consumable Medical Devices & Equipment =====
	(45, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Box',             'Carton',         5),
	(46, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Packet',          'Box',            5),
	(47, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Piece',           'Box',            5),
	(48, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Roll',            'Box',            5),
	(49, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Box',            5),
	(50, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Kit',             'Box',            5),
	(51, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Piece',           'Packet',         5),
	(52, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Roll',            'Roll',           5),
	(53, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Bottle',          'Bottle',         5),
	(54, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Piece',           'Piece',          5),
	(55, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Kit',             'Kit',            5),

	-- ===== Category 6: Non-Consumable Medical Devices & Equipment =====
	(56, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Box',             'Carton',         6),
	(57, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Piece',           'Box',            6),
	(58, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Kit',             'Box',            6),
	(59, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Machine',         'Box',            6),
	(60, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Instrument',      'Box',            6),
	(61, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Piece',           'Piece',          6),
	(62, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Kit',             'Kit',            6),
	(63, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Machine',         'Machine',        6),
	(64, CURRENT_TIMESTAMP, 'system', TRUE, CURRENT_TIMESTAMP, 'system', 'Instrument',      'Instrument',     6)
	ON CONFLICT (purchase_smallest_unit_id) DO NOTHING;

COMMIT;