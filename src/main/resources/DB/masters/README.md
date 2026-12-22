# Master data scripts

These scripts load the reference (master) data the application needs to work: product categories, molecules, product types, device categories, units, roles and permissions, GST slabs, and terms and conditions.

## When to run them

| Environment | Run these scripts? |
|---|---|
| New, empty database (local, dev, test) | Yes, once, after the tables exist |
| Test database rebuilt by `ddl-auto: create` / `create-drop` | Yes, after every rebuild, because Hibernate drops the data with the tables |
| Production | **No.** Production already holds this data. Changes to master data in production go through a script in [`../migrations`](../migrations/README.md) |

`ddl-auto: create` or `create-drop` deletes every table on startup. Use it only on a throwaway test database, never on production.

## How to run them

1. Start the application once against the empty database, so Hibernate creates the tables.
2. Run the scripts **in number order**. Later files depend on rows from earlier ones (for example, file 2 points at product category 4, created in file 1).
3. Check each script finished with `COMMIT` and no errors before running the next.

Example with `psql`:

```bash
psql -h <host> -U <user> -d <database> -f "1. ProductCategoryAnd.Drug&SupplimentsMastersData.sql"
```

## Files

| # | File | Tables it fills | Depends on |
|---|---|---|---|
| 1 | `1. ProductCategoryAnd.Drug&SupplimentsMastersData.sql` | `pharma_product_category_master`, `pharma_molecules_master`, `pharma_molecule_strength_master`, `pharma_therapeutic_category_master`, `pharma_therapeutic_subcategory_master`, `pharma_flavour_master`, `pharma_dosage_form_master`, `pharma_age_group_master`, `pharma_net_quantity_unit_master` | None |
| 2 | `2. CosmeticsMastersData.sql` | `pharma_product_type_master`, `pharma_product_sub_type_master`, `pharma_product_form_master`, `pharma_skin_type_master`, `pharma_hair_type_master`, `pharma_net_quantity_unit_master`, `pharma_intended_use_area_master` | 1 |
| 3 | `3. Food&InfantMasters.sql` | `pharma_product_type_master`, `pharma_product_sub_type_master`, `pharma_product_form_master`, `pharma_net_quantity_unit_master` | 1, 2 |
| 4 | `4. ConsumableDevicesMastersData.sql` | `pharma_device_category_master`, `pharma_device_sub_category_master`, `pharma_material_type_master` | 1 |
| 5 | `5. NonConsumableDevicesMastersData.sql` | `pharma_device_category_master`, `pharma_device_sub_category_master`, `pharma_material_type_master`, `pharma_power_source_master`, `pharma_country_master` | 1, 4 |
| 6 | `6. DeviceSpecificationUnitForConumable&NonCon.sql` | `pharma_device_specification_unit_master` | 4, 5 |
| 7 | `7. PackaginUnitMasters.sql` | `pharma_purchase_smallest_unit_master` | 1 |
| 8 | `8. RolePermissionModuleFeatures.sql` | `pharma_roles`, `pharma_permission`, `pharma_module`, `pharma_feature`, `pharma_feature_permission`, `pharma_gst_master` | None |
| 9 | `9. TermsAndConditions.sql` | `pharma_terms_conditions_policies` | None |

## Things to know

- **Re-running.** Files 1 to 8 use `ON CONFLICT ... DO NOTHING`, so running them twice does not duplicate rows. File 9 has no conflict handling: a second run fails on the duplicate `id`.
- **Transactions.** Files 1 to 8 are wrapped in `BEGIN; ... COMMIT;`, so a failure leaves nothing half-written. File 9 is a single statement.
- **ID sequences.** The scripts insert fixed IDs. File 8 moves the ID sequences of its tables past the seeded rows (`setval`). Files 1 to 7 and 9 do not, so if the app later inserts into one of those tables and gets a duplicate key error, reset that table's sequence the same way.
- **Terms and conditions URL.** File 9 points at the test S3 bucket (`pharma-bucket-test`). Change the URL if the script is used against another environment.

## Changing master data

- **Fresh databases:** edit the matching file here, so new databases get the change.
- **Databases that already exist (including production):** also add a script to [`../migrations`](../migrations/README.md) and log it there. Editing a file here does not change a database that has already been seeded.
