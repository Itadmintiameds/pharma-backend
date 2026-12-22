# Database migrations

Scripts that change a database that is already running: production, and dev or test databases that hold data. Each script makes one change, such as adding a permission mapping or fixing master data.

For a new, empty database, run the scripts in [`../masters`](../masters/README.md) instead.

## How migrations run today

Migrations are run **by hand** against each database. Flyway is planned but not set up yet: `spring.flyway.enabled` is `false` in every profile.

Until Flyway is in place:

1. Run the script on dev, then test, then production, in that order.
2. Read the "before" and "after" output the script prints, and check it shows what you expect.
3. Fill in the date in the log below for that environment.

## Rules for a new migration script

- **Safe to run twice.** Use `ON CONFLICT DO NOTHING`, `NOT EXISTS`, `IF NOT EXISTS` and similar, so running it again does no harm.
- **Look rows up by name or code, not by ID.** IDs can differ between dev, test and production.
- **Wrap the change in `BEGIN; ... COMMIT;`**, so a failure leaves nothing half-written.
- **Show before and after.** Add a `SELECT` before and after the change so whoever runs it can check the result.
- **Start the file with a comment** saying what it changes and why.
- **Never edit a script after it has run on production.** Write a new script instead.
- **Update the master scripts too** when the change is to master data, so new databases get it as well.
- **Add a row to the log below** in the same commit as the script.

## Log

Add new scripts at the bottom. Fill in each environment's date when the script is run there; leave it as `pending` until then.

| # | File | What it does | Added | Dev | Test | Prod |
|---|---|---|---|---|---|---|
| 1 | `migration_product_edit_feature_map.sql` | Gives the Products feature (Products module) the EDIT permission, by adding the missing row to `pharma_feature_permission` | 2026-12-22 | pending | pending | pending |
| 2 | `migration_stock_indent_module.sql` | Adds the Stock Indent module, its `STOCK_INDENT` feature, and VIEW, CREATE and EDIT on it (`pharma_module`, `pharma_feature`, `pharma_feature_permission`), so the `/stock-indent` endpoints can be granted to users | 2026-12-22 | pending | pending | pending |
