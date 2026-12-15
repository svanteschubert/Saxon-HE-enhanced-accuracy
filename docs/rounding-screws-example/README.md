# 3 screws for 1 euro: the accurate invoice and the valid invoice

Two sample invoices for the rounding problem in EN 16931-1:2026, each as UBL and as CII.

## The deal

- Agreed price: 3 robot screws for EUR 1.00 net, in any size.
- Order: one screw in each of 100 sizes, so 100 invoice lines.
- Agreed amount: 100 screws, EUR 33.33 net (33.3333…).

The price is exact in the invoice: an item net price of 1.00 with an item price base quantity of 3. One screw costs EUR 0.3333…, and a line amount is stated in cents.

## The two invoices

| Invoice | Each line | Net total | Result under EN 16931-1:2026 |
|---|---:|---:|---|
| Accurate, but rejected: [UBL](screws_correct-but-rejected_UBL.xml), [CII](screws_correct-but-rejected_CII.xml) | 0.33 | 33.33 | invalid: BR-CO-10, BR-CO-13, BR-S-8 |
| Valid, but EUR 2.33 short: [UBL](screws_valid-but-short_UBL.xml), [CII](screws_valid-but-short_CII.xml) | 0.31 | 31.00 | valid, no error, no warning |

Further results with the same 100 lines:

| Each line | Net total | Result |
|---:|---:|---|
| 0.33 | 33.00 | valid, 33 cents short |
| 0.30 | 30.00 | invalid: BR-CO-32 on every line |
| 0.35 | 35.00 | valid, EUR 1.67 too much |
| 67 lines at 0.33, 33 lines at 0.34 | 33.33 | valid |

## Why the accurate invoice is rejected

Every amount of the accurate invoice is correctly rounded: one screw costs 0.3333…, so each line says 0.33, and 100 screws cost 33.3333…, so the total says 33.33. But the total has to be the sum of the rounded lines, 100 × 0.33 = 33.00, and sums have no tolerance (BR-CO-10).

## Why the short invoice is valid

BR-CO-32 recalculates every line as item net price ÷ item price base quantity × quantity, 1.00 ÷ 3 × 1 = 0.33, and allows a difference of 0.02. So 0.31 passes on every line, and the invoice is EUR 2.33 short.

The agreed total of 33.33 is reachable only if 33 of the 100 lines say 0.34, a price nobody agreed on.

## How the files were checked

- Against the XML schemas of UBL 2.5 and CII D25A-1: all four files are schema-valid.
- Against the business rules of EN 16931-1:2026, with the specification identifier `urn:cen.eu:en16931:2026`: the results are in the tables above.

## Invented data

All parties, addresses and identifiers are invented: the seller Alice im Wunderland Robotik GmbH, the buyer Gebrüder Grimm Märchenwerkstatt OHG, their VAT identifiers and e-mail addresses. The IBAN is the example IBAN that documentation commonly uses.
