BEGIN;

-- Device Category Masters

INSERT INTO public.pharma_device_category_master(
    device_category_id, created_at, created_by, device_category_name, is_active, modified_at, modified_by, product_category_id)
VALUES
    (1,  '2026-04-06 08:40:04.031261', NULL, 'Syringes & Needles',                              true, '2026-04-06 08:40:04.031261', NULL, 5),
    (2,  '2026-04-06 08:40:04.031261', NULL, 'Gloves',                                          true, '2026-04-06 08:40:04.031261', NULL, 5),
    (3,  '2026-04-06 08:40:04.031261', NULL, 'Surgical Dressings & Bandages',                   true, '2026-04-06 08:40:04.031261', NULL, 5),
    (4,  '2026-04-06 08:40:04.031261', NULL, 'Catheters & Tubes',                               true, '2026-04-06 08:40:04.031261', NULL, 5),
    (5,  '2026-04-06 08:40:04.031261', NULL, 'Respiratory Consumables',                         true, '2026-04-06 08:40:04.031261', NULL, 5),
    (6,  '2026-04-06 08:40:04.031261', NULL, 'Diagnostic Consumables (IVDs)',                   true, '2026-04-06 08:40:04.031261', NULL, 5),
    (7,  '2026-04-06 08:40:04.031261', NULL, 'Infusion & Injection Consumables',                true, '2026-04-06 08:40:04.031261', NULL, 5),
    (8,  '2026-04-06 08:40:04.031261', NULL, 'PPE & Sterilization Consumables',                 true, '2026-04-06 08:40:04.031261', NULL, 5),
    (9,  '2026-04-06 08:40:04.031261', NULL, 'Orthopaedic Consumables',                         true, '2026-04-06 08:40:04.031261', NULL, 5),
    (10, '2026-04-06 08:40:04.031261', NULL, 'Maternal & Neonatal Consumables',                 true, '2026-04-06 08:40:04.031261', NULL, 5),
    (11, '2026-04-06 08:40:04.031261', NULL, 'Laboratory Consumables (IVD Consumable Devices)', true, '2026-04-06 08:40:04.031261', NULL, 5),
    (12, '2026-04-06 08:40:04.031261', NULL, 'Wound Care Consumables',                          true, '2026-04-06 08:40:04.031261', NULL, 5)
ON CONFLICT (device_category_id) DO NOTHING;

-- Device Sub Category Masters

INSERT INTO public.pharma_device_sub_category_master(
    device_sub_category_id, created_at, created_by, device_sub_category_name, is_active, modified_at, modified_by, device_category_id)
VALUES
    (1,  '2026-04-06 08:43:02.901454', NULL, 'Disposable Syringe',                    true, '2026-04-06 08:43:02.901454', NULL, 1),
    (2,  '2026-04-06 08:43:02.901454', NULL, 'Auto-Disable Syringe',                  true, '2026-04-06 08:43:02.901454', NULL, 1),
    (3,  '2026-04-06 08:43:02.901454', NULL, 'Insulin Syringe',                       true, '2026-04-06 08:43:02.901454', NULL, 1),
    (4,  '2026-04-06 08:43:02.901454', NULL, 'Hypodermic Needle',                     true, '2026-04-06 08:43:02.901454', NULL, 1),
    (5,  '2026-04-06 08:43:02.901454', NULL, 'Spinal Needle',                         true, '2026-04-06 08:43:02.901454', NULL, 1),
    (6,  '2026-04-06 08:43:02.901454', NULL, 'Blood Collection Needle',               true, '2026-04-06 08:43:02.901454', NULL, 1),
    (7,  '2026-04-06 08:43:02.901454', NULL, 'IV Cannula Needle',                     true, '2026-04-06 08:43:02.901454', NULL, 1),
    (8,  '2026-04-06 08:43:02.901454', NULL, 'Safety Needle / Safety Syringe',        true, '2026-04-06 08:43:02.901454', NULL, 1),
    (9,  '2026-04-06 08:43:02.901454', NULL, 'Latex Examination Gloves',              true, '2026-04-06 08:43:02.901454', NULL, 2),
    (10, '2026-04-06 08:43:02.901454', NULL, 'Nitrile Examination Gloves',            true, '2026-04-06 08:43:02.901454', NULL, 2),
    (11, '2026-04-06 08:43:02.901454', NULL, 'Vinyl Gloves',                          true, '2026-04-06 08:43:02.901454', NULL, 2),
    (12, '2026-04-06 08:43:02.901454', NULL, 'Surgical Gloves – Sterile',            true, '2026-04-06 08:43:02.901454', NULL, 2),
    (13, '2026-04-06 08:43:02.901454', NULL, 'Surgical Gloves – Non-Sterile',        true, '2026-04-06 08:43:02.901454', NULL, 2),
    (14, '2026-04-06 08:43:02.901454', NULL, 'Powdered / Powder-Free Gloves',         true, '2026-04-06 08:43:02.901454', NULL, 2),
    (15, '2026-04-06 08:43:02.901454', NULL, 'Gauze Dressing',                        true, '2026-04-06 08:43:02.901454', NULL, 3),
    (16, '2026-04-06 08:43:02.901454', NULL, 'Gauze Swab',                            true, '2026-04-06 08:43:02.901454', NULL, 3),
    (17, '2026-04-06 08:43:02.901454', NULL, 'Cotton Bandage',                        true, '2026-04-06 08:43:02.901454', NULL, 3),
    (18, '2026-04-06 08:43:02.901454', NULL, 'Crepe Bandage',                         true, '2026-04-06 08:43:02.901454', NULL, 3),
    (19, '2026-04-06 08:43:02.901454', NULL, 'Adhesive Bandage',                      true, '2026-04-06 08:43:02.901454', NULL, 3),
    (20, '2026-04-06 08:43:02.901454', NULL, 'Wound Dressing Pad',                    true, '2026-04-06 08:43:02.901454', NULL, 3),
    (21, '2026-04-06 08:43:02.901454', NULL, 'Abdominal Pad',                         true, '2026-04-06 08:43:02.901454', NULL, 3),
    (22, '2026-04-06 08:43:02.901454', NULL, 'POP Bandage',                           true, '2026-04-06 08:43:02.901454', NULL, 3),
    (23, '2026-04-06 08:43:02.901454', NULL, 'Elastic Adhesive Bandage',             true, '2026-04-06 08:43:02.901454', NULL, 3),
    (24, '2026-04-06 08:43:02.901454', NULL, 'Foley Catheter',                        true, '2026-04-06 08:43:02.901454', NULL, 4),
    (25, '2026-04-06 08:43:02.901454', NULL, 'Feeding Tube (Ryles Tube)',            true, '2026-04-06 08:43:02.901454', NULL, 4),
    (26, '2026-04-06 08:43:02.901454', NULL, 'Suction Catheter',                      true, '2026-04-06 08:43:02.901454', NULL, 4),
    (27, '2026-04-06 08:43:02.901454', NULL, 'IV Cannula',                            true, '2026-04-06 08:43:02.901454', NULL, 4),
    (28, '2026-04-06 08:43:02.901454', NULL, 'Endotracheal Tube',                     true, '2026-04-06 08:43:02.901454', NULL, 4),
    (29, '2026-04-06 08:43:02.901454', NULL, 'Tracheostomy Tube',                     true, '2026-04-06 08:43:02.901454', NULL, 4),
    (30, '2026-04-06 08:43:02.901454', NULL, 'Urine Collection Bag',                  true, '2026-04-06 08:43:02.901454', NULL, 4),
    (31, '2026-04-06 08:43:02.901454', NULL, 'Nebulizer Mask Kit',                    true, '2026-04-06 08:43:02.901454', NULL, 5),
    (32, '2026-04-06 08:43:02.901454', NULL, 'Oxygen Mask',                           true, '2026-04-06 08:43:02.901454', NULL, 5),
    (33, '2026-04-06 08:43:02.901454', NULL, 'Venturi Mask',                          true, '2026-04-06 08:43:02.901454', NULL, 5),
    (34, '2026-04-06 08:43:02.901454', NULL, 'Nasal Oxygen Cannula',                  true, '2026-04-06 08:43:02.901454', NULL, 5),
    (35, '2026-04-06 08:43:02.901454', NULL, 'HFNC Cannula',                          true, '2026-04-06 08:43:02.901454', NULL, 5),
    (36, '2026-04-06 08:43:02.901454', NULL, 'CPAP/BIPAP Disposable Mask',            true, '2026-04-06 08:43:02.901454', NULL, 5),
    (37, '2026-04-06 08:43:02.901454', NULL, 'Spirometry Mouthpiece (Disposable)',    true, '2026-04-06 08:43:02.901454', NULL, 5),
    (38, '2026-04-06 08:43:02.901454', NULL, 'HME Filter',                            true, '2026-04-06 08:43:02.901454', NULL, 5),
    (39, '2026-04-06 08:43:02.901454', NULL, 'Bacterial Viral Filter',               true, '2026-04-06 08:43:02.901454', NULL, 5),
    (40, '2026-04-06 08:43:02.901454', NULL, 'Glucometer Strips',                     true, '2026-04-06 08:43:02.901454', NULL, 6),
    (41, '2026-04-06 08:43:02.901454', NULL, 'Lancets',                               true, '2026-04-06 08:43:02.901454', NULL, 6),
    (42, '2026-04-06 08:43:02.901454', NULL, 'Pregnancy Test Kit',                    true, '2026-04-06 08:43:02.901454', NULL, 6),
    (43, '2026-04-06 08:43:02.901454', NULL, 'Rapid Test Kits (Dengue/Malaria/HIV)',  true, '2026-04-06 08:43:02.901454', NULL, 6),
    (44, '2026-04-06 08:43:02.901454', NULL, 'Urine Reagent Strips',                  true, '2026-04-06 08:43:02.901454', NULL, 6),
    (45, '2026-04-06 08:43:02.901454', NULL, 'Cholesterol Test Strips',              true, '2026-04-06 08:43:02.901454', NULL, 6),
    (46, '2026-04-06 08:43:02.901454', NULL, 'Haemoglobin Strips',                    true, '2026-04-06 08:43:02.901454', NULL, 6),
    (47, '2026-04-06 08:43:02.901454', NULL, 'IV Infusion Set',                       true, '2026-04-06 08:43:02.901454', NULL, 7),
    (48, '2026-04-06 08:43:02.901454', NULL, 'Blood Transfusion Set',                 true, '2026-04-06 08:43:02.901454', NULL, 7),
    (49, '2026-04-06 08:43:02.901454', NULL, 'Burette Set',                           true, '2026-04-06 08:43:02.901454', NULL, 7),
    (50, '2026-04-06 08:43:02.901454', NULL, 'Butterfly Needle Set',                  true, '2026-04-06 08:43:02.901454', NULL, 7),
    (51, '2026-04-06 08:43:02.901454', NULL, 'Extension Line',                        true, '2026-04-06 08:43:02.901454', NULL, 7),
    (52, '2026-04-06 08:43:02.901454', NULL, 'Syringe Filter',                        true, '2026-04-06 08:43:02.901454', NULL, 7),
    (53, '2026-04-06 08:43:02.901454', NULL, '3-Ply Surgical Mask',                   true, '2026-04-06 08:43:02.901454', NULL, 8),
    (54, '2026-04-06 08:43:02.901454', NULL, 'N95 Mask (Medical Grade)',              true, '2026-04-06 08:43:02.901454', NULL, 8),
    (55, '2026-04-06 08:43:02.901454', NULL, 'Face Shield (Disposable)',              true, '2026-04-06 08:43:02.901454', NULL, 8),
    (56, '2026-04-06 08:43:02.901454', NULL, 'Shoe Cover',                            true, '2026-04-06 08:43:02.901454', NULL, 8),
    (57, '2026-04-06 08:43:02.901454', NULL, 'Head Cap',                              true, '2026-04-06 08:43:02.901454', NULL, 8),
    (58, '2026-04-06 08:43:02.901454', NULL, 'PPE Kit',                               true, '2026-04-06 08:43:02.901454', NULL, 8),
    (59, '2026-04-06 08:43:02.901454', NULL, 'Alcohol Swabs',                         true, '2026-04-06 08:43:02.901454', NULL, 8),
    (60, '2026-04-06 08:43:02.901454', NULL, 'Iodine Prep Pads',                      true, '2026-04-06 08:43:02.901454', NULL, 8),
    (61, '2026-04-06 08:43:02.901454', NULL, 'Sterilization Pouches',                 true, '2026-04-06 08:43:02.901454', NULL, 8),
    (62, '2026-04-06 08:43:02.901454', NULL, 'Autoclave Tape',                        true, '2026-04-06 08:43:02.901454', NULL, 8),
    (63, '2026-04-06 08:43:02.901454', NULL, 'Cast Padding',                          true, '2026-04-06 08:43:02.901454', NULL, 9),
    (64, '2026-04-06 08:43:02.901454', NULL, 'POP Cast Roll',                         true, '2026-04-06 08:43:02.901454', NULL, 9),
    (65, '2026-04-06 08:43:02.901454', NULL, 'Fiberglass Casting Tape',              true, '2026-04-06 08:43:02.901454', NULL, 9),
    (66, '2026-04-06 08:43:02.901454', NULL, 'Disposable Cervical Collar',            true, '2026-04-06 08:43:02.901454', NULL, 9),
    (67, '2026-04-06 08:43:02.901454', NULL, 'Disposable Knee Support',               true, '2026-04-06 08:43:02.901454', NULL, 9),
    (68, '2026-04-06 08:43:02.901454', NULL, 'Umbilical Cord Clamp',                  true, '2026-04-06 08:43:02.901454', NULL, 10),
    (69, '2026-04-06 08:43:02.901454', NULL, 'Baby Diaper (Hospital Grade)',          true, '2026-04-06 08:43:02.901454', NULL, 10),
    (70, '2026-04-06 08:43:02.901454', NULL, 'Maternity Pads',                        true, '2026-04-06 08:43:02.901454', NULL, 10),
    (71, '2026-04-06 08:43:02.901454', NULL, 'Disposable Delivery Kit',              true, '2026-04-06 08:43:02.901454', NULL, 10),
    (72, '2026-04-06 08:43:02.901454', NULL, 'Neonatal Suction Tube',                 true, '2026-04-06 08:43:02.901454', NULL, 10),
    (73, '2026-04-06 08:43:02.901454', NULL, 'Sample Collection Tubes',              true, '2026-04-06 08:43:02.901454', NULL, 11),
    (74, '2026-04-06 08:43:02.901454', NULL, 'Cryovials',                             true, '2026-04-06 08:43:02.901454', NULL, 11),
    (75, '2026-04-06 08:43:02.901454', NULL, 'Petri Dish',                            true, '2026-04-06 08:43:02.901454', NULL, 11),
    (76, '2026-04-06 08:43:02.901454', NULL, 'Pipette Tips',                          true, '2026-04-06 08:43:02.901454', NULL, 11),
    (77, '2026-04-06 08:43:02.901454', NULL, 'Slides & Cover Slips',                  true, '2026-04-06 08:43:02.901454', NULL, 11),
    (78, '2026-04-06 08:43:02.901454', NULL, 'Urine Collection Cups',                 true, '2026-04-06 08:43:02.901454', NULL, 11),
    (79, '2026-04-06 08:43:02.901454', NULL, 'Blood Collection Vials',               true, '2026-04-06 08:43:02.901454', NULL, 11),
    (80, '2026-04-06 08:43:02.901454', NULL, 'Hydrocolloid Dressing',                 true, '2026-04-06 08:43:02.901454', NULL, 12),
    (81, '2026-04-06 08:43:02.901454', NULL, 'Film Dressing',                         true, '2026-04-06 08:43:02.901454', NULL, 12),
    (82, '2026-04-06 08:43:02.901454', NULL, 'Silicone Dressing',                     true, '2026-04-06 08:43:02.901454', NULL, 12),
    (83, '2026-04-06 08:43:02.901454', NULL, 'Alginate Dressing',                     true, '2026-04-06 08:43:02.901454', NULL, 12)
ON CONFLICT (device_sub_category_id) DO NOTHING;

-- Material Type Masters

INSERT INTO public.pharma_material_type_master(
    material_type_id, created_at, created_by, is_active, material_type_name, modified_at, modified_by, product_category_id)
VALUES
    (1,  '2026-04-06 08:48:05.302506', NULL, true, 'Latex',            '2026-04-06 08:48:05.302506', NULL, 5),
    (2,  '2026-04-06 08:48:05.302506', NULL, true, 'Latex-Free',       '2026-04-06 08:48:05.302506', NULL, 5),
    (3,  '2026-04-06 08:48:05.302506', NULL, true, 'Nitrile',          '2026-04-06 08:48:05.302506', NULL, 5),
    (4,  '2026-04-06 08:48:05.302506', NULL, true, 'Vinyl',            '2026-04-06 08:48:05.302506', NULL, 5),
    (5,  '2026-04-06 08:48:05.302506', NULL, true, 'Plastic',          '2026-04-06 08:48:05.302506', NULL, 5),
    (6,  '2026-04-06 08:48:05.302506', NULL, true, 'Non-woven Fabric', '2026-04-06 08:48:05.302506', NULL, 5),
    (7,  '2026-04-06 08:48:05.302506', NULL, true, 'Stainless Steel',  '2026-04-06 08:48:05.302506', NULL, 5),
    (8,  '2026-04-06 08:48:05.302506', NULL, true, 'Rubber',           '2026-04-06 08:48:05.302506', NULL, 5),
    (9,  '2026-04-06 08:48:05.302506', NULL, true, 'Glass',            '2026-04-06 08:48:05.302506', NULL, 5),
    (10, '2026-04-06 08:48:05.302506', NULL, true, 'Silicone',         '2026-04-06 08:48:05.302506', NULL, 5),
    (11, '2026-04-21 11:42:03.987377', NULL, true, 'Spandex',          '2026-04-21 11:42:03.987377', NULL, 5),
    (12, '2026-04-21 11:42:03.987377', NULL, true, 'Cotton',           '2026-04-21 11:42:03.987377', NULL, 5)
ON CONFLICT (material_type_id) DO NOTHING;

COMMIT;