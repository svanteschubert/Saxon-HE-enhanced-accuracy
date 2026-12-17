# 3 screws for 1 euro: the accurate invoice and the valid invoice

Sample invoices for the rounding problem in EN 16931-1, each as UBL and as CII:

- [`2017`](2017) for EN 16931-1:2017, the edition that most validators support today.
- [`2017.4decimals`](2017.4decimals) for EN 16931-1:2017, with a unit price of 0.3333 instead of 1.00 per 3 pieces.
- [`2026`](2026) for EN 16931-1:2026. A validator for the 2017 edition normally rejects all of these files, because it does not know the specification identifier or the newer syntax versions.

## The deal

- Agreed price: 3 robot screws for EUR 1.00 net, in any size.
- Order: one screw in each of 100 sizes, so 100 invoice lines.
- Agreed amount: 100 screws, EUR 33.33 net (33.3333…).

The price is exact in the invoice: an item net price of 1.00 with an item price base quantity of 3. One screw costs EUR 0.3333…, and a line amount is stated in cents.

## The two invoices

| Invoice | Each line | Net total | EN 16931-1:2017 | EN 16931-1:2026 |
|---|---:|---:|---|---|
| Accurate, but rejected | 0.33 | 33.33 | invalid: BR-CO-10, in CII also BR-S-08<br>[UBL](2017/screws_correct-but-rejected_UBL.xml), [CII](2017/screws_correct-but-rejected_CII.xml) | invalid: BR-CO-10, BR-CO-13, BR-S-8<br>[UBL](2026/screws_correct-but-rejected_UBL.xml), [CII](2026/screws_correct-but-rejected_CII.xml) |
| Valid, but EUR 2.33 short | 0.31 | 31.00 | valid, no error, no warning<br>[UBL](2017/screws_valid-but-short_UBL.xml), [CII](2017/screws_valid-but-short_CII.xml) | valid, no error, no warning<br>[UBL](2026/screws_valid-but-short_UBL.xml), [CII](2026/screws_valid-but-short_CII.xml) |

Further results with the same 100 lines:

| Each line | Net total | EN 16931-1:2017 | EN 16931-1:2026 |
|---:|---:|---|---|
| 0.33 | 33.00 | valid, 33 cents short | valid, 33 cents short |
| 0.35 | 35.00 | valid, EUR 1.67 too much | valid, EUR 1.67 too much |
| 67 lines at 0.33, 33 lines at 0.34 | 33.33 | valid | valid |
| 0.30 | 30.00 | valid, EUR 3.33 short | invalid: BR-CO-32 on every line |
| 0.01 | 1.00 | valid, EUR 32.33 short | invalid: BR-CO-32 on every line |
| 1.00 | 100.00 | valid, EUR 66.67 too much | invalid: BR-CO-32 on every line |

## Why the accurate invoice is rejected

Every amount of the accurate invoice is correctly rounded: one screw costs 0.3333…, so each line says 0.33, and 100 screws cost 33.3333…, so the total says 33.33. But in both editions the total has to be the sum of the rounded lines, 100 × 0.33 = 33.00, and this sum has no tolerance (BR-CO-10).

## Why the short invoice is valid

- **2017:** no business rule of EN 16931-1 compares the line amount with price times quantity. Any line amount passes, as long as the sums add up. The standard leaves this check out on purpose, to give the trade parties flexibility in rounding (A.1.1).
  Some specifications that build on the 2017 edition add the check. Peppol BIS Billing and XRechnung compare the line amount with the unrounded 0.3333 and allow a difference of 0.02 ([PEPPOL-EN16931-R120](https://docs.peppol.eu/poacc/billing/3.0/rules/ubl-peppol/PEPPOL-EN16931-R120/)). There, 0.31 is an error in Peppol and a warning in XRechnung, and 0.32 to 0.35 pass.
- **2026:** the new rule BR-CO-32 recalculates every line as item net price ÷ item price base quantity × quantity, 1.00 ÷ 3 × 1 = 0.33, and allows a difference of 0.02. So 0.31 passes on every line, and the invoice is EUR 2.33 short.

## Does a unit price with 4 decimals help?

No. The unit price is not the limit, the line amount is: it may have 2 decimals only. With a unit price of 0.3333, 100 screws cost exactly 33.33, and the three possible invoices with 100 equal lines have these results under EN 16931-1:2017:

| Invoice | Each line | Net total | Result |
|---|---:|---:|---|
| Lines rounded to the cent, accurate total: [UBL](2017.4decimals/screws_correct-but-rejected_UBL.xml), [CII](2017.4decimals/screws_correct-but-rejected_CII.xml) | 0.33 | 33.33 | invalid: BR-CO-10, in CII also BR-S-08 |
| Exact lines, accurate total: [UBL](2017.4decimals/screws_exact-lines-but-rejected_UBL.xml), [CII](2017.4decimals/screws_exact-lines-but-rejected_CII.xml) | 0.3333 | 33.33 | invalid: BR-DEC-23 on every line, in UBL also UBL-DT-01 |
| Lines rounded to the cent, total of the rounded lines: [UBL](2017.4decimals/screws_valid-but-short_UBL.xml), [CII](2017.4decimals/screws_valid-but-short_CII.xml) | 0.33 | 33.00 | valid, 33 cents short |

## Is there a valid invoice for 33.33?

Yes. The example does not show that a net total of 33.33 is impossible. It shows that the invoice with the correctly rounded amounts is rejected. A valid invoice needs a workaround, and each of these is valid in both editions, with either unit price:

| Workaround | Net total | What it costs |
|---|---:|---|
| 67 lines at 0.33, 33 lines at 0.34 | 33.33 | 33 lines state an amount that does not follow from the price |
| 100 lines at 0.33, and a document level charge of 0.33 | 33.33 | the invoice states a charge that nobody agreed on |
| One line with 100 screws | 33.33 | the 100 sizes are no longer separate lines |
| 100 lines at 0.33, and a rounding amount (BT-114) of 0.39 | 33.00 | only the amount due is right, 39.66; the net total and the VAT, 6.27 instead of 6.33, stay too low |

## How the two editions differ in the files

| | [`2017`](2017) | [`2026`](2026) |
|---|---|---|
| Specification identifier | `urn:cen.eu:en16931:2017` | `urn:cen.eu:en16931:2026` |
| UBL | 2.1 | 2.5 |
| CII | D16B | D25A-1 |
| Delivery date, 24 November 2026 | actual delivery date | in the invoice note |

Parties, prices, quantities and amounts are the same.

## How the files were checked

- Against the XML schemas of the syntax versions above: all files are schema-valid.
- 2017 and 2017.4decimals: against the business rules of the [official validation artefacts, release 1.3.17](https://github.com/ConnectingEurope/eInvoicing-EN16931/releases/tag/validation-1.3.17). The [KoSIT validator configuration of 31 August 2026](https://github.com/itplr-kosit/validator-configuration-xrechnung/releases/tag/v2026-08-31) rejects and accepts the same files.
- 2026: against the business rules of EN 16931-1:2026.

The results are in the tables above.

## Invented data

All parties, addresses and identifiers are invented: the seller Alice im Wunderland Robotik GmbH, the buyer Gebrüder Grimm Märchenwerkstatt OHG, their VAT identifiers and e-mail addresses. The IBAN is the example IBAN that documentation commonly uses.
