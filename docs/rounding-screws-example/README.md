# 3 screws for 1 cent: the valid invoice and the correct invoice

Two sample invoices for the rounding problem in EN 16931-1:2026, each as UBL and as CII.

## The deal

- Agreed price: 3 robot screws for EUR 0.01 net, in any size.
- Order: 1,000,000,000 screws in each of three sizes, so three invoice lines.
- Agreed amount: 3,000,000,000 screws, EUR 10,000,000.00 net, EUR 11,900,000.00 including 19 % VAT.

The unit price is stated per screw. One screw costs EUR 0.003333…, and EN 16931-1:2026 allows a unit price in euro 4 decimals: 0.0033.

## The two invoices

| Invoice | Line amounts | Net | VAT | Total | Result under EN 16931-1:2026 |
|---|---|---:|---:|---:|---|
| Valid, but EUR 100,000 short: [UBL](screws_valid-but-short_UBL.xml), [CII](screws_valid-but-short_CII.xml) | 3 × 3,300,000.00 | 9,900,000.00 | 1,881,000.00 | 11,781,000.00 | valid, no error, no warning |
| Correct, but rejected: [UBL](screws_correct-but-rejected_UBL.xml), [CII](screws_correct-but-rejected_CII.xml) | 3,333,333.33 + 3,333,333.33 + 3,333,333.34 | 10,000,000.00 | 1,900,000.00 | 11,900,000.00 | invalid: BR-CO-32 on each of the three lines |

## Why the correct invoice is rejected

BR-CO-32 recalculates every invoice line: unit price × quantity = 0.0033 × 1,000,000,000 = 3,300,000.00. It allows a difference of 0.02. The agreed line amount of 3,333,333.33 is 33,333.33 away.

Stating the price as 0.01 per 3 pieces (item price base quantity 3) repairs the price. The correct invoice is then valid, but only because one line takes a cent from the tolerance.

## How the files were checked

- Against the XML schemas of UBL 2.5 and CII D25A-1: all four files are schema-valid.
- Against the business rules of EN 16931-1:2026, with the specification identifier `urn:cen.eu:en16931:2026`: the results are in the table above.

## Invented data

All parties, addresses and identifiers are invented: the seller Alice im Wunderland Robotik GmbH, the buyer Gebrüder Grimm Märchenwerkstatt OHG, their VAT identifiers and e-mail addresses. The IBAN is the example IBAN that documentation commonly uses.
