# Postman request guide: search and paginated endpoints

These examples cover the five endpoints changed in commit `a0b4ce8` (`search and paginated endpoints`). They describe requests and representative response shapes for manual Postman checks; they are not test results from a live server.

## Postman environment

Create these environment variables:

| Variable | Example / value |
| --- | --- |
| `baseUrl` | `http://localhost:8080` (replace with the host/port for the environment being tested) |
| `accessToken` | A valid JWT obtained from the application's login/auth flow |
| `pharmacyId` | Pharmacy ID that the authenticated user is authorized to access |
| `warehouseId` | Optional warehouse ID, authorized for the authenticated user; used when testing product stock summary at a warehouse |

There is no deploy-independent base URL or usable credential in the source. Use the environment's actual host and a token for a user with access to the target pharmacy/location. Do not commit real tokens or API keys into this document or a shared collection.

## Common request setup

- Method: `GET`
- Authorization tab: **Bearer Token**, value `{{accessToken}}`.
- Headers:

  | Key | Value | When |
  | --- | --- | --- |
  | `Accept` | `application/json` | All five requests |
  | `X-Pharmacy-Id` | `{{pharmacyId}}` | Pharmacy context for these endpoints; needed for normal pharmacy requests |
  | `X-Warehouse-Id` | `{{warehouseId}}` | Product stock summary only when intentionally testing a warehouse location; send this instead of `X-Pharmacy-Id` |

No request body or `Content-Type` header is needed for these GET requests. The API is authenticated with JWT (`Authorization: Bearer ...`). `X-API-KEY` is for configured internal-service API-key routes; none of these five endpoints is an API-key-only route. The product stock summary has no method-level `@PreAuthorize` annotation in this controller, while the billing and sales-return list routes have the specific permissions listed below. Customer and doctor list methods rely on authentication and do not declare a method-level permission annotation.

`page` is zero-based. The default is `0`, and `size` defaults to `20` and is capped at `100`. `search` is optional. It matches a substring after lowercasing and removing spaces/punctuation from both the search term and candidate values. Omit it or send an empty value to list without a text filter.

## 1. Billing list

- Method: `GET`
- URL: `{{baseUrl}}/billing/allBilling`
- Permission: authenticated user needs `SALES/SALES/VIEW`.
- Query params:

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `9845 12` | Optional search across bill number, OP/IP number, customer name/phone/patient number, and doctor name |

- Postman URL example: `{{baseUrl}}/billing/allBilling?page=0&size=20&search=9845%2012`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response (illustrative field values; records depend on database):

```json
{
  "content": [
    {
      "billingId": 581,
      "billNo": "BILL-2026-00581",
      "pharmacyId": "{{pharmacyId}}",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "patientNumber": "P-103",
      "doctorName": "Dr. Rao",
      "totalNetAmount": 125.50,
      "billingDetails": [],
      "billingPayments": [],
      "salesReturns": [],
      "receivedAmount": 125.50,
      "returnedAmount": 0,
      "outstandingAmount": 0
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 2. Customer list

- Method: `GET`
- URL: `{{baseUrl}}/customer/allCustomer`
- Query params: `page=0`, `size=20`, optional `search` across customer name, phone, and patient number.
- Postman URL example: `{{baseUrl}}/customer/allCustomer?page=0&size=20&search=9845%2012`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "customerId": 42,
      "pharmacyId": "{{pharmacyId}}",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "customerAddress": "Example Road",
      "patientNumber": "P-103"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 3. Doctor list

- Method: `GET`
- URL: `{{baseUrl}}/doctor/allDoctor`
- Query params: `page=0`, `size=20`, optional `search` across doctor name.
- Postman URL example: `{{baseUrl}}/doctor/allDoctor?page=0&size=20&search=rao`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "doctorId": 7,
      "pharmacyId": "{{pharmacyId}}",
      "doctorName": "Dr. Rao"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 4. Sales return list

- Method: `GET`
- URL: `{{baseUrl}}/sales-return/allSalesReturn`
- Permission: authenticated user needs `SALES_RETURN/SALES_RETURN/VIEW`.
- Query params: `page=0`, `size=20`, optional `search` across return number, bill number, customer name, and customer phone.
- Postman URL example: `{{baseUrl}}/sales-return/allSalesReturn?page=0&size=20&search=bill-00581`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "salesReturnId": 18,
      "billingId": 581,
      "billNo": "BILL-2026-00581",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "pharmacyId": "{{pharmacyId}}",
      "salesReturnNo": "SR-2026-00018",
      "salesReturnStatus": "COMPLETED",
      "itemCount": 1,
      "salesReturnDetails": []
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 5. Product stock summary

- Method: `GET`
- URL: `{{baseUrl}}/product/stock-summary`
- Query params: `page=0`, `size=20`, optional `search` across product name and brand name.
- Postman URL example: `{{baseUrl}}/product/stock-summary?page=0&size=20&search=para`
- Headers: common JWT plus `X-Pharmacy-Id` for a pharmacy, or `X-Warehouse-Id` instead for a warehouse. The authenticated user must be permitted to use that location.
- Example `200 OK` response:

```json
{
  "message": "Product stock summaries retrieved successfully",
  "count": 1,
  "data": [
    {
      "productId": "PROD-001",
      "productName": "Paracetamol 500 mg",
      "brandName": "Example Brand",
      "productCategoryId": 3,
      "productCategoryName": "Tablet",
      "manufacturerName": "Example Pharma",
      "totalStock": 240,
      "activeBatches": 2,
      "nearExpiryBatches": 0,
      "expiredBatches": 0,
      "overallStatus": "ACTIVE",
      "nearestExpiryDate": "2027-06-30"
    }
  ],
  "page": 0,
  "size": 20,
  "totalPages": 1
}
```

For this route, `count` is the total matching record count across all pages; `data` contains only the current page. The JSON property order is not guaranteed. Response values above are examples, not seeded database data.

## Suggested manual checks

For each URL, send (1) the default page, (2) a later page such as `page=1&size=2`, (3) a matching search, and (4) a search with no matches. Confirm that page metadata and row count change as expected and results remain scoped to the selected pharmacy/location. Also check `size=500` to confirm the effective response size is capped at 100. For billing and sales returns, verify that the user has the required permission; without a valid JWT expect an authentication error, and a user lacking the endpoint permission should be denied.
