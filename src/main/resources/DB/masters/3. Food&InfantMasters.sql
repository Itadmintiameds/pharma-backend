BEGIN;

-- Product type Masters

INSERT INTO public.pharma_product_type_master(
    product_type_id, created_at, created_by, is_active, modified_at, modified_by, product_type_name, product_category_id)
VALUES
    (10, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Infant Nutrition', 3),
    (11, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Health Drinks & Nutrition', 3),
    (12, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Dairy Products', 3),
    (13, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Beverages', 3),
    (14, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Snacks & Foods', 3),
    (15, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Special Nutrition', 3),
    (16, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Sweeteners & Functional Ingredients', 3),
    (17, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Oils & Fats', 3)
ON CONFLICT (product_type_id) DO NOTHING;


-- Product Sub Type Masters

INSERT INTO public.pharma_product_sub_type_master(
    product_sub_type_id, created_at, created_by, is_active, modified_at, modified_by, product_sub_type_name, product_type_id)
VALUES
    -- Infant Nutrition (type 10)
    (62,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Infant Formula (Stage 1)', 10),
    (63,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Follow-up Formula (Stage 2/3)', 10),
    (64,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Growing-Up Milk', 10),
    (65,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Baby Cereals', 10),
    (66,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Baby Food Purees', 10),
    (67,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Baby Snacks', 10),
    (68,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Baby Juices', 10),
    (69,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Baby Supplements', 10),
    -- Health Drinks & Nutrition (type 11)
    (70,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Protein Powder', 11),
    (71,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Nutrition Powder', 11),
    (72,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Meal Replacement', 11),
    (73,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Energy Drink', 11),
    (74,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Mass Gainer', 11),
    (75,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Weight Management Drink', 11),
    -- Dairy Products (type 12)
    (76,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Milk Powder', 12),
    (77,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Flavoured Milk', 12),
    (78,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Yogurt / Curd', 12),
    (79,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Cheese', 12),
    (80,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Butter & Spreads', 12),
    (81,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Infant Dairy Products', 12),
    -- Beverages (type 13)
    (82,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Fruit Juice', 13),
    (83,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Health Beverage', 13),
    (84,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Electrolyte Drink', 13),
    (85,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Herbal Drinks', 13),
    (86,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Ready-to-Drink Nutrition', 13),
    -- Snacks & Foods (type 14)
    (87,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Biscuits', 14),
    (88,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Energy Bars', 14),
    (89,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Breakfast Cereals', 14),
    (90,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Ready-to-Eat Foods', 14),
    (91,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Ready-to-Cook Foods', 14),
    (92,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Healthy Snacks', 14),
    (93,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Granola / Muesli', 14),
    -- Special Nutrition (type 15)
    (94,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Diabetic Food', 15),
    (95,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Gluten-Free Food', 15),
    (96,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Weight Management Food', 15),
    (97,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'High Protein Foods', 15),
    (98,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Low Carb Foods', 15),
    (99,  CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Low Sugar Foods', 15),
    -- Sweeteners & Functional Ingredients (type 16)
    (100, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Sugar Substitutes', 16),
    (101, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Stevia', 16),
    (102, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Artificial Sweeteners', 16),
    (103, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Fortified Foods', 16),
    -- Oils & Fats (type 17)
    (104, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Edible Oils', 17),
    (105, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Olive Oil', 17),
    (106, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Coconut Oil', 17),
    (107, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Fortified Oils', 17)
ON CONFLICT (product_sub_type_id) DO NOTHING;


-- Product Form Masters

INSERT INTO public.pharma_product_form_master(
    product_form_id, created_at, created_by, is_active, modified_at, modified_by, product_form_name, product_category_id)
VALUES
    (25, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Powder',         3),
    (26, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Liquid',         3),
    (27, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Semi-Solid',     3),
    (28, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Solid',          3),
    (29, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Granules',       3),
    (30, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Paste',          3),
    (31, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Ready-to-Drink', 3),
    (32, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Ready-to-Eat',   3),
    (33, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Bar',            3),
    (34, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Puree',          3)
    ON CONFLICT (product_form_id) DO NOTHING;


-- Net Quantity Masters

INSERT INTO public.pharma_net_quantity_unit_master(
    net_quantity_unit_id, created_at, created_by, is_active, modified_at, modified_by, net_quantity_unit_name, product_category_id)
VALUES
    (12, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Milligram (mg)',  3),
    (13, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Gram (g)',        3),
    (14, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Kilogram (kg)',   3),
    (15, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Litre (L)',       3),
    (16, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Millilitre (ml)', 3),
    (17, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Bar(s)',          3),
    (18, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Pack(s)',         3),
    (19, CURRENT_TIMESTAMP, 'SYSTEM', true, CURRENT_TIMESTAMP, 'SYSTEM', 'Unit(s)',         3)
    ON CONFLICT (net_quantity_unit_id) DO NOTHING;

    COMMIT;