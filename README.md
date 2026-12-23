# Saxon Home e-Commerce Edition ("Svanton")

Svanton is [Saxon-HE](https://www.saxonica.com/), the XSLT and XQuery processor, with two changes for
invoices and other commercial documents: it calculates in **decimal** instead of binary numbers,
and it rounds **commercially**, halves away from zero.

## In one minute

*What is 0.1 + 0.2?* The [joke about JavaScript](docs/binary-numbers.md) works for XSLT, too, as soon as the numbers come from XML:

| Numbers from XML | Saxon-HE 13.1 | Svanton |
| --- | --- | --- |
| 0.1 + 0.2 | 0.30000000000000004 | **0.3** |
| 0.1 + 0.2 = 0.3 | false | **true** |
| `round(-2.5)` | -2 | **-3** |
| `format-number(0.285, '0.00')` | 0.28 | **0.29** |
| Official EU validator, invoice with a VAT taxable amount 1.00 EUR too low | accepted | **rejected** |

Saxon is not wrong: it follows the W3C specifications. The specifications do not fit commercial calculations.

| I want to … | Read |
| --- | --- |
| try it | [Validate an EU e-invoice](#start-here-validate-an-eu-e-invoice), [Get the BETA release](#try-it-the-beta-release) |
| see the proof | [Calculations compared](#proof-simple-invoice-calculations-that-are-incorrect-in-saxon-he-131), [Regression tests](#regression-tests-stock-saxon-fails-svanton-passes) |
| know exactly what differs from Saxon | [All changes by topic, side effects and fixed defects](docs/changes-to-saxon.md) |
| understand the binary number problem, or find other XSLT 3.0 processors | [What is 0.1 + 0.2?](docs/binary-numbers.md) |
| write accurate invoice stylesheets | [Principles for accurate invoice calculations](#principles-for-accurate-invoice-calculations) |
| build, update or release Svanton | [Maintainer guide](docs/maintaining.md) |

## Start here: validate an EU e-invoice

**Try Svanton with the bundled invoices and the unchanged official EU EN16931 validator.**
With Java 25 or newer, run these commands from the repository root:

~~~ bash
sh validate-invoice-example.sh
sh validate-invoice-example.sh invalid
~~~

* The first example prints **`PASS: 0 failed assertions.`**
* The second prints **`FAIL: 1 failed assertion.`** and explains **`BR-S-08`**.
  This is the expected result: Svanton rejects an incorrect VAT taxable amount that
  stock Saxon-HE 13.1 accepts with the same validator XSLT.

**No standalone JAR yet?** The script tells you to run `mvn clean install`, then try again.
Both commands print the full path to their XML validation report in `target/`.
They also work from the extracted release ZIP's directory.

See [example details and the direct Java command](#try-the-bundled-eu-e-invoice-validator)
or [the BETA status and limitations](#status-a-proof-of-concept-released-as-beta).

## Purpose

This fork of Michael Kay's Saxon shows how accurate an XSLT processor can be in e-commerce:

1. **Decimal numbers.** Binary floating-point cannot store 0.1 exactly. This fork calculates with Java's `BigDecimal` instead.
2. **Commercial rounding.** In some EU countries, such as Germany, VAT is rounded half away from zero: 0.5 becomes 1 and
   -0.5 becomes -1. XPath rounds a half toward positive infinity: 0.5 becomes 1, but -0.5 becomes 0.

In the ZUGFeRD/Factur-X community this **Saxon** fork is known as **Svanton**, a name coined in honour of its author by Jochen Stärk, author of the [Mustang validator](https://github.com/ZUGFeRD/mustangproject).
It sounds like a Swedish furniture series, which fits: a Saxon that you assemble yourself.

After convincing [CEN TC 434 WG1](https://standards.cen.eu/dyn/www/f?p=204:22:0::::FSP_ORG_ID,FSP_LANG_ID:1971326,25&cs=1F9CEADFE13744B476C348D55B8E70B74) to add decimal-based floating-point-support as a recommendation of the [EU e-invoice standard (EN16931)](https://ec.europa.eu/digital-building-blocks/sites/display/DIGITAL/Compliance+with+eInvoicing+standard), this project aims to enhance [the EN16931 XSLT Schematron validation reference implementation](https://github.com/ConnectingEurope/eInvoicing-EN16931) with the support of decimal-based floating-point.

### Deliberate deviation from the W3C specifications

This fork deliberately deviates from the XPath and XSLT specifications. It is meant for
XSLT used in commercial applications, such as e-invoicing, that expect commercial
rounding and decimal floating-point:

* `round()` rounds halves away from zero by default (commercial rounding, "kaufmännisches
  Runden"): `round(-2.5)` is −3, not −2. The specified rule remains available as
  `round-half-to-positive-infinity()`.
* `format-number()` rounds halves away from zero as well: `format-number(0.285, '0.00')`
  is 0.29, not 0.28 as with the specified round-half-to-even. For half-to-even, call
  `round-half-to-even()` before formatting.
* Untyped XML values, `number()`, scientific-notation literals and the arithmetic of
  `version="1.0"` stylesheets use `xs:decimal`. Binary floating-point remains where a
  stylesheet asks for it with `xs:double` or `xs:float`, for `NaN` and `INF`, and in a few
  functions such as `parse-json()` and `math:sqrt()`.

Stylesheets that rely on the specified binary behaviour get different results with this
fork. For example, dividing by zero is an error instead of `INF`. The
[list of all changes](docs/changes-to-saxon.md) names every deviation with its source in the
specification, the [side effects](docs/changes-to-saxon.md#side-effects-to-know-before-switching)
and the [defects fixed in 13.1.1-BETA](docs/changes-to-saxon.md#defects-fixed-in-1311-beta).

### Will this become standard?

Partly. The proposal [qt4cg/qtspecs#2935](https://github.com/qt4cg/qtspecs/issues/2935)
([copy](docs/qt4cg-proposal-commercial-arithmetic.md)) was closed on 15 December 2026:

* **Decimal arithmetic: yes.** The [XPath 4.0 draft](https://qt4cg.org/specifications/xquery-40/xpath-40.html)
  now has a *decimal arithmetic mode*, which a processor may support. Literals with an exponent and `number()` stay binary.
* **Commercial rounding as the default: no.** XPath 4.0 offers `round($v, 2, 'half-away-from-zero')`, and a
  stylesheet can define its own `round()` that calls it.

XPath 4.0 is a draft, and Saxon-HE does not offer it: it requires Saxon-PE or Saxon-EE. The current EN16931 rules use XSLT 2.0.

## Status: a proof of concept, released as BETA

This repository is a proof of concept. It shows that an XSLT processor can calculate
e-commerce documents, such as e-invoices, in decimal arithmetic and with commercial
rounding. It is not a finished product, and use in production may require further testing.

Please test it; that is why this release is a BETA:

* Run the stylesheets and e-commerce documents you work with, for example invoices, credit
  notes and orders, on this fork and on your existing XSLT processor, and compare the
  results. [Try it](#try-it-the-beta-release) describes how to get the BETA.
* The only intended differences concern numbers: decimal instead of binary floating-point,
  commercial rounding of negative halves and a higher division precision.
  [All changes by topic](docs/changes-to-saxon.md) explains them and lists the defects of released versions.
* Please report your results, and above all any other difference, as a
  [GitHub issue](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/issues).

The [release check](#release-check-only-jars-xml-and-xslt) of this repository makes such a
comparison for the official EN16931 validator.

### No warranty: use at your own risk

You use this software at your own risk. It is provided "as is", without warranty of any
kind. To the extent permitted by law, neither the author of this fork nor any other
contributor is liable for damage that results from using it, for example from an incorrect
calculation, an incorrect validation result, or an invoice that is wrongly accepted or
rejected. Checking that the results are correct for your purpose remains your
responsibility.

The open-source licences under which this software is provided state these terms in full:

* Saxon-HE and this fork: [Mozilla Public License 2.0](LICENSE), section 6 "Disclaimer of
  Warranty" and section 7 "Limitation of Liability".
* XML Resolver, which Saxon needs and the standalone JAR contains:
  [Apache License 2.0](src/assembly/licenses/xmlresolver-LICENSE.txt), section 7
  "Disclaimer of Warranty" and section 8 "Limitation of Liability".

[NOTICE.txt](NOTICE.txt) carries a short version of this statement. It is part of every
JAR and of the release ZIP, together with the licences.

### Support and contributions

Patches are always welcome: please send a
[pull request](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/pulls).

At present there is no support commitment for this fork. I may take on commercial support
over several years, provided that several parties are interested; otherwise it might become
too expensive. If you are interested, please say so in a
[GitHub issue](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/issues).
Such support would be a separate agreement. Without one, the terms above apply.


## Proof: simple invoice calculations that are incorrect in Saxon-HE 13.1

### The official EU validator accepts an incorrect VAT taxable amount

The unchanged [official EN16931 validation XSLT](https://github.com/ConnectingEurope/eInvoicing-EN16931/releases/tag/validation-1.3.16)
(release 1.3.16) running on stock Saxon-HE 13.1 accepts a UBL invoice whose VAT category
taxable amount (BT-116) is off by exactly 1.00 EUR. Rule BR-S-08 only tolerates a
deviation *below* 1.00, and stock Saxon does reject the same invoice in CII syntax and
the same error in the other direction:

| 19% VAT taxable amount (the lines add up to 197.37) | UBL, Saxon-HE 13.1 | UBL, Svanton | CII, Saxon-HE 13.1 | CII, Svanton |
| --- | --- | --- | --- | --- |
| 197.37, correct | $\color{green}\textsf{valid}$ | $\color{green}\textsf{valid}$ | $\color{green}\textsf{valid}$ | $\color{green}\textsf{valid}$ |
| 196.37, 1.00 too low | $\color{red}\textsf{valid}$ $\color{red}\textsf{(incorrect)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ |
| 198.37, 1.00 too high | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ | $\color{green}\textsf{invalid}$ $\color{green}\textsf{(BR-S-08)}$ |

UBL BR-S-08 tests `xs:decimal(cbc:TaxableAmount + 1) > sum(…line amounts…)`. Without a
schema `cbc:TaxableAmount` is untyped, so stock Saxon adds 1 in binary floating-point:
196.37 + 1 = 197.37000000000000455, which is greater than 197.37. The fork adds in
decimal, and 197.37 is not greater than 197.37. About half of all two-decimal amounts
behave like this in one of the two directions.

UBL and CII get different verdicts on stock Saxon because the official rules implement
BR-S-08 differently for the two syntaxes. The CII rule compares the taxable amount
exactly, without tolerance, with the decimal sum of the line amounts: every deviation,
even a cent, is invalid, and binary arithmetic plays no role. Only the UBL rule has the
tolerance, and it computes `cbc:TaxableAmount + 1` before casting to `xs:decimal`. Only
this one value differs from the
[UBL](src/test/resources/en16931/invoice-2017-ubl.xml) and
[CII](src/test/resources/en16931/invoice-2017-cii.xml) baseline invoices. Run
`mvn -Pen16931-comparison -Dmaven.javadoc.skip=true verify` to validate all variants with
both engines; see the [comparison report](docs/en16931-comparison.md).

### Simple calculations

Each row is a test. [AccuracyExamplesTest](src/test/java/net/sf/saxon/AccuracyExamplesTest.java)
checks the fork column with `mvn test`, and the comparison above checks the Saxon-HE 13.1
column against the original JAR.
[StockSaxonRegressionIT](src/test/java/net/sf/saxon/StockSaxonRegressionIT.java) checks both
columns with `mvn verify`. All read
[accuracy-examples.xml](src/test/resources/examples/accuracy-examples.xml); add a row there
and here to extend the proof.

#### Binary floating-point: the numbers come from XML

Without a schema every XML value is untyped, as in each Schematron validation. Stock Saxon turns it into a binary `xs:double`; the fork into an `xs:decimal`. The same happens to scientific notation such as `0.1e0` and to `number()`.

| # | XML input | XPath | Saxon-HE 13.1 (all incorrect) | Svanton (all correct) |
| --- | --- | --- | ---: | ---: |
| B01 | `<v a="0.1" b="0.2"/>` | `@a + @b` | $\color{red}\texttt{0.30000000000000004}$ | $\color{green}\texttt{0.3}$ |
| B02 | `<v a="0.1" b="0.2"/>` | `@a + @b = 0.3` | $\color{red}\texttt{false}$ | $\color{green}\texttt{true}$ |
| B03 | `<v a="0.1" b="0.2"/>` | `@a + @b > 0.3` | $\color{red}\texttt{true}$ | $\color{green}\texttt{false}$ |
| B04 | `<v net="0.10" vat="0.20" gross="0.30"/>` | `@net + @vat = @gross` | $\color{red}\texttt{false}$ | $\color{green}\texttt{true}$ |
| B05 | `<v a="0.1" b="0.2"/>` | `sum((@a, @b))` | $\color{red}\texttt{0.30000000000000004}$ | $\color{green}\texttt{0.3}$ |
| B06 | `<v a="0.1" b="0.2"/>` | `avg((@a, @b))` | $\color{red}\texttt{0.15000000000000002}$ | $\color{green}\texttt{0.15}$ |
| B07 | `<v a="0.1"/>` | `@a * 3` | $\color{red}\texttt{0.30000000000000004}$ | $\color{green}\texttt{0.3}$ |
| B08 | `<v x="1.1"/>` | `@x * @x` | $\color{red}\texttt{1.2100000000000002}$ | $\color{green}\texttt{1.21}$ |
| B09 | `<v a="1.0" b="0.9"/>` | `@a - @b` | $\color{red}\texttt{0.09999999999999998}$ | $\color{green}\texttt{0.1}$ |
| B10 | `<v a="0.3" b="0.1"/>` | `@a mod @b` | $\color{red}\texttt{0.09999999999999998}$ | $\color{green}\texttt{0}$ |
| B11 | `<v amount="133.70"/>` | `@amount * 100` | $\color{red}\texttt{13369.999999999998}$ | $\color{green}\texttt{13370}$ |
| B12 | `<v price="4.35"/>` | `@price * 100` | $\color{red}\texttt{434.99999999999994}$ | $\color{green}\texttt{435}$ |
| B13 | `<v a="0.7" b="0.1"/>` | `floor((@a + @b) * 10)` | $\color{red}\texttt{7}$ | $\color{green}\texttt{8}$ |
| B14 | `<v price="1.005"/>` | `round(@price, 2)` | $\color{red}\texttt{1}$ | $\color{green}\texttt{1.01}$ |
| B15 | `<v price="1.005"/>` | `round(@price * 100) div 100` | $\color{red}\texttt{1}$ | $\color{green}\texttt{1.01}$ |
| B16 | `<v qty="1" price="1.005"/>` | `round(@qty * @price, 2)` | $\color{red}\texttt{1}$ | $\color{green}\texttt{1.01}$ |
| B17 | – | `0.1e0 + 0.2e0` | $\color{red}\texttt{0.30000000000000004}$ | $\color{green}\texttt{0.3}$ |
| B18 | – | `round(1.005e0, 2)` | $\color{red}\texttt{1}$ | $\color{green}\texttt{1.01}$ |
| B19 | `<v a="0.1" b="0.2"/>` | `number(@a) + number(@b)` | $\color{red}\texttt{0.30000000000000004}$ | $\color{green}\texttt{0.3}$ |
| B20 | `<v a="0.1" b="0.2"/>` | `round(@a, 2) + round(@b, 2) = 0.3` | $\color{red}\texttt{false}$ | $\color{green}\texttt{true}$ |
| B21 | `<v total="0.6"><l>0.1</l><l>0.2</l><l>0.3</l></v>` | `sum(l) = @total` | $\color{red}\texttt{false}$ | $\color{green}\texttt{true}$ |
| B22 | `<v a="12345678901234567890.12"/>` | `@a = 12345678901234567890.13` | $\color{red}\texttt{true}$ | $\color{green}\texttt{false}$ |

#### Rounding: negative halves

XPath `round()` takes a half toward positive infinity, so −2.5 becomes −2. Commercial rounding (German VAT law, EN16931) takes it away from zero: −3. This hits every credit note. `format-number()` rounds a half to even, so even the positive 0.285 becomes 0.28 instead of 0.29 (R09).

| # | XML input | XPath | Saxon-HE 13.1 (all incorrect) | Svanton (all correct) |
| --- | --- | --- | ---: | ---: |
| R01 | – | `round(-0.5)` | $\color{red}\texttt{0}$ | $\color{green}\texttt{-1}$ |
| R02 | – | `round(-1.5)` | $\color{red}\texttt{-1}$ | $\color{green}\texttt{-2}$ |
| R03 | – | `round(-2.5)` | $\color{red}\texttt{-2}$ | $\color{green}\texttt{-3}$ |
| R04 | – | `round(-0.665, 2)` | $\color{red}\texttt{-0.66}$ | $\color{green}\texttt{-0.67}$ |
| R05 | – | `round(-0.665 * 100) div 100` | $\color{red}\texttt{-0.66}$ | $\color{green}\texttt{-0.67}$ |
| R06 | `<v qty="-3" price="2.125"/>` | `round(@qty * @price, 2)` | $\color{red}\texttt{-6.37}$ | $\color{green}\texttt{-6.38}$ |
| R07 | `<v net="-3.50" rate="19"/>` | `round(xs:decimal(@net) * xs:decimal(@rate) div 100, 2)` | $\color{red}\texttt{-0.66}$ | $\color{green}\texttt{-0.67}$ |
| R08 | – | `format-number(round(-1.005, 2), '0.00')` | $\color{red}\texttt{-1.00}$ | $\color{green}\texttt{-1.01}$ |
| R09 | `<v net="1.50" rate="19"/>` | `format-number(xs:decimal(@net) * xs:decimal(@rate) div 100, '0.00')` | $\color{red}\texttt{0.28}$ | $\color{green}\texttt{0.29}$ |
| R10 | `<v net="-1.50" rate="19"/>` | `format-number(xs:decimal(@net) * xs:decimal(@rate) div 100, '0.00')` | $\color{red}\texttt{-0.28}$ | $\color{green}\texttt{-0.29}$ |

#### Division precision

Stock Saxon stops a nonterminating decimal division after 18 decimal places. The fork keeps at least 34 decimal places and at least 34 significant digits, the precision of IEEE 754 decimal128.

| # | XML input | XPath | Saxon-HE 13.1 (all incorrect) | Svanton (all correct) |
| --- | --- | --- | ---: | ---: |
| P01 | – | `1 div 3` | $\color{red}\texttt{0.333333333333333333}$ | $\color{green}\texttt{0.3333333333333333333333333333333333}$ |
| P02 | – | `2 div 3` | $\color{red}\texttt{0.666666666666666667}$ | $\color{green}\texttt{0.6666666666666666666666666666666667}$ |
| P03 | – | `1000000000.0 * (1.0 div 3)` | $\color{red}\texttt{333333333.333333333}$ | $\color{green}\texttt{333333333.3333333333333333333333333}$ |

#### IEEE 754 decimal levels

IEEE 754 defines three decimal floating-point formats: decimal32 with 7, decimal64 with 16 and decimal128 with 34 significant digits. Each test divides two numbers whose quotient never ends and returns the highest level whose number of significant digits the result reaches. The tests are plain XPath 3.0, so they show the level of any validator. Green marks the higher level of the two engines.

| # | XML input | XPath | Saxon-HE 13.1 | Svanton |
| --- | --- | --- | ---: | ---: |
| L01 | `<v a="2" b="3"/>` | `let $q := xs:decimal(@a div @b) return if (round-half-to-even($q, 34) = 0.6666666666666666666666666666666667) then 'decimal128' else if (round-half-to-even($q, 16) = 0.6666666666666667) then 'decimal64' else if (round-half-to-even($q, 7) = 0.6666667) then 'decimal32' else 'below decimal32'` | $\color{red}\texttt{decimal32}$ | $\color{green}\texttt{decimal128}$ |
| L02 | – | `let $q := 2 div 3 return if (round-half-to-even($q, 34) = 0.6666666666666666666666666666666667) then 'decimal128' else if (round-half-to-even($q, 16) = 0.6666666666666667) then 'decimal64' else if (round-half-to-even($q, 7) = 0.6666667) then 'decimal32' else 'below decimal32'` | $\color{red}\texttt{decimal64}$ | $\color{green}\texttt{decimal128}$ |
| L03 | – | `let $q := 2 div 3000000 return if (round-half-to-even($q, 40) = 0.0000006666666666666666666666666666666667) then 'decimal128' else if (round-half-to-even($q, 22) = 0.0000006666666666666667) then 'decimal64' else if (round-half-to-even($q, 13) = 0.0000006666667) then 'decimal32' else 'below decimal32'` | $\color{red}\texttt{decimal32}$ | $\color{green}\texttt{decimal128}$ |
| L04 | `<v a="2" b="3000000"/>` | `let $q := xs:decimal(@a div @b) return if (round-half-to-even($q, 40) = 0.0000006666666666666666666666666666666667) then 'decimal128' else if (round-half-to-even($q, 22) = 0.0000006666666666666667) then 'decimal64' else if (round-half-to-even($q, 13) = 0.0000006666667) then 'decimal32' else 'below decimal32'` | $\color{red}\texttt{decimal64}$ | $\color{green}\texttt{decimal128}$ |

In these tests, stock Saxon reaches decimal64 at most: it keeps 18 decimal places and calculates untyped input in binary (L01). The fork keeps at least 34 decimal places and at least 34 significant digits, so it reaches decimal128 even when the quotient starts with zeros after the decimal point (L03, L04).

#### Durations and times

Stock Saxon divides a duration by multiplying it with a rounded reciprocal, so a third of an hour is less than 20 minutes. And `distinct-values()` and `xsl:for-each-group` treat equal times as different if one of them was calculated and its seconds are 10, 20, 30, 40 or 50 (T03).

| # | XML input | XPath | Saxon-HE 13.1 (all incorrect) | Svanton (all correct) |
| --- | --- | --- | ---: | ---: |
| T01 | – | `xs:dayTimeDuration('PT1H') div 3` | $\color{red}\texttt{PT19M59.999999999999999988S}$ | $\color{green}\texttt{PT20M}$ |
| T02 | – | `days-from-duration(xs:dayTimeDuration('P3D') div 3)` | $\color{red}\texttt{0}$ | $\color{green}\texttt{1}$ |
| T03 | – | `count(distinct-values((xs:time('10:20:30'), xs:time('10:20:29') + xs:dayTimeDuration('PT1S'))))` | $\color{red}\texttt{2}$ | $\color{green}\texttt{1}$ |

#### Same result on both engines

Explicit `xs:decimal` casts are the portable workaround for binary floating-point, and positive halves round the same way on both engines.

| # | XML input | XPath | Saxon-HE 13.1 | Svanton |
| --- | --- | --- | ---: | ---: |
| S01 | `<v a="0.1" b="0.2"/>` | `xs:decimal(@a) + xs:decimal(@b)` | $\color{green}\texttt{0.3}$ | $\color{green}\texttt{0.3}$ |
| S02 | – | `round(2.5)` | $\color{green}\texttt{3}$ | $\color{green}\texttt{3}$ |
| S03 | – | `0.1 + 0.2` | $\color{green}\texttt{0.3}$ | $\color{green}\texttt{0.3}$ |

## Regression tests: stock Saxon fails, Svanton passes

~~~ bash
mvn verify
~~~

[StockSaxonRegressionIT](src/test/java/net/sf/saxon/StockSaxonRegressionIT.java) runs the unchanged Saxon-HE 13.1 from
Maven Central and this fork side by side. A test passes only if **stock Saxon is wrong and Svanton is right**:

* each of the 42 calculations in the tables above whose results differ,
* the EU validator with the invoice that is 1.00 EUR off,
* 0.1 + 0.2 in a `version="1.0"` stylesheet.

If a future Saxon release corrects a case, its test fails and says that the fork may no longer be needed for it. The
Saxon version is `stock.saxon.version` in the [pom.xml](pom.xml).

You can run the same calculations on any engine without Maven. The
[stylesheet](src/test/resources/examples/accuracy-regression.xsl) prints `PASS` or `FAIL` for each and ends with an error if one is wrong:

~~~ bash
java -jar target/Saxon-HE-accuracy-13.1.1-BETA-standalone.jar -s:src/test/resources/examples/accuracy-examples.xml -xsl:src/test/resources/examples/accuracy-regression.xsl
~~~

Svanton ends with `REGRESSION TEST PASSED: all 45 calculations are correct.` Replace the JAR with stock Saxon-HE and it
ends with `REGRESSION TEST FAILED: 42 of 45 calculations are wrong.`

## Official EN16931 invoice comparison

The [UBL and CII examples and comparison report](docs/en16931-comparison.md)
use fictional German companies, 2017 dates, and 19%/7% VAT. Run
`mvn -Pen16931-comparison -Dmaven.javadoc.skip=true verify` with JDK 25 to compare the unchanged
EN16931 1.3.16 XSLT under stock Saxon-HE 13.1 and this fork in separate JVMs.
Both baseline invoices pass both engines; the VAT basis variants above show the
difference. The same run checks the stock column of the example tables above.

### Release check: only JARs, XML and XSLT

~~~ bash
mvn -Prelease-check verify
~~~

This validates every invoice in [cases.xml](src/test/resources/en16931/cases.xml) with the unchanged official
validator XSLT, running each engine exactly as a user would:
`java -jar <engine>.jar -s:<invoice> -xsl:EN16931-UBL-validation.xslt -o:<report>`.
The two engines are Saxon-HE 13.1 as Saxonica distributes it and the standalone Svanton JAR of this build. Both engines also compute the example tables above. A stylesheet run by stock Saxon compares all results with the expected
ones, writes `target/release-check/report.html`, and fails the build on any mismatch. No Java code of this
project is involved. To test an already built or downloaded JAR without rebuilding:

~~~ bash
mvn -Prelease-check antrun:run@release-check -Dsvanton.jar=/absolute/path/to/Saxon-HE-accuracy-13.1.1-BETA-standalone.jar
~~~

See the [comparison report](docs/en16931-comparison.md#release-check-only-jars-xml-and-xslt) for details
and a negative control.

## Try it: the BETA release

The BETA of this fork is available for testing from Maven Central:

~~~ xml
<dependency>
  <groupId>com.schubert-consulting</groupId>
  <artifactId>Saxon-HE-accuracy</artifactId>
  <version>13.1.1-BETA</version>
</dependency>
~~~

The JAR is a drop-in replacement for `net.sf.saxon:Saxon-HE:13.1`: the Java packages
stay `net.sf.saxon`, so s9api, JAXP and the command line work unchanged. Use it
*instead of* Saxon-HE, never next to it on the same classpath; if another dependency
brings in Saxon-HE, exclude it there. XML Resolver 6.1.0 comes along as a dependency.
The BETA requires Java 25 or newer.

The BETA is for testing, not yet for production: see
[Status](#status-a-proof-of-concept-released-as-beta). Please report results and
problems as [GitHub issues](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/issues).

### What's new in 13.1.1-BETA

This release is based on [Saxon-HE 13.1](https://blog.saxonica.com/announcements/2026/10/saxon-13.1.html) and contains its fixes. The earlier releases are based on 13.0. A comparison of 251,000 results showed no difference caused by the update.

**Please replace earlier versions.** They return these wrong results without an error message:

- Scientific notation in the XML: `@a = 0.1` was false for `1e-1`.
- Integers of more than 64 bits: `@a = 18446744073709551619` was true for `3`.
- Divisions that never end: `5 div 15 = 1 div 3` was false. This error is only in 13.0.3-BETA.
- Large positions: `subsequence($items, 2, 2147483647)` returned nothing instead of all items from the second one. Very large integers in `remove()`, `insert-before()`, `format-integer()` and other functions also gave wrong results.
- Durations: a third of an hour was 19 minutes and 59.99… seconds instead of 20 minutes.
- Times: `distinct-values()` and `xsl:for-each-group` treated equal times as different if one was calculated and its seconds were 10, 20, 30, 40 or 50.

Stock Saxon-HE 13.1 has the last three errors as well.

Also fixed:

- `NaN` in the XML no longer stops the transformation. An invoice with the price `NaN` now fails rule BR-27 of the official EN16931 validator. On stock Saxon-HE 13.1 the validator reports no error.
- `math:sqrt()` and other functions with `xs:double` arguments work in `version="1.0"` stylesheets.
- `avg()` of durations no longer ends in a Java exception when the average never ends, for example 50 seconds ÷ 3.
- Dates before about 4713 BC, very long durations, time zones that are more than 24 hours apart, and digits of other scripts in `format-integer()` and `format-date()` give correct results.
- In Java, `getLocalDateTime()` and `getOffsetDateTime()` no longer return the wrong day.
- Literals with huge exponents, extreme positions in `round-half-to-even()` and `substring()`, and decimal overflow no longer end in a Java exception. Some of these errors are also in stock Saxon-HE 13.1; see the [errors reported to Saxonica](docs/changes-to-saxon.md#errors-reported-to-saxonica).

New for testers:

- `mvn verify` runs [45 regression tests](#regression-tests-stock-saxon-fails-svanton-passes) that stock Saxon-HE 13.1 fails and Svanton passes.
- [All changes by topic](docs/changes-to-saxon.md) lists every difference from Saxon-HE with its sources, including the [fixed defects](docs/changes-to-saxon.md#defects-fixed-in-1311-beta).
- [What is 0.1 + 0.2?](docs/binary-numbers.md) explains binary numbers in XSLT and names other XSLT 3.0 processors.

### What's new in 13.0.3-BETA

- Every nonterminating decimal division keeps at least 34 significant digits, the precision of IEEE 754 decimal128. Before, a quotient starting with zeros after the decimal point, such as `2 div 3000000`, kept only 28.
- The examples [L01 to L04](#ieee-754-decimal-levels) show which IEEE 754 decimal level (decimal32, decimal64, decimal128) a division reaches, on stock Saxon-HE 13.0 and on this release. They are plain XPath 3.0 and run on any validator.

### Without Maven: the standalone JAR

Starting Svanton with XML Resolver 6.1.0 bundled and Java 25 or newer:

~~~ bash
java -jar Saxon-HE-accuracy-13.1.1-BETA-standalone.jar -s:input.xml -xsl:stylesheet.xsl -o:output.xml
~~~

It is in the ZIP of each [GitHub release](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/releases),
next to the plain JAR on Maven Central with the classifier `standalone`, and in repository directory `target/` after `mvn package`.
Use it on the command line.

#### Try the bundled EU e-invoice validator

From the repository root, run:

~~~ bash
sh validate-invoice-example.sh
~~~

If the standalone JAR or example files are missing, the script asks you to run
`mvn clean install` from the repository root, then try again. It prints the JAR used,
the full report path and `PASS: 0 failed assertions.` for this valid invoice.
The report is written to `target/invoice-validation.svrl.xml`.

The same script works from the extracted release ZIP's directory, where the report is
written alongside the JAR. Running the example needs a POSIX shell and Java 25 or newer;
the XML and XSLT files are bundled, and no download is needed.

To see a validation failure, use the bundled invoice whose VAT taxable amount is one euro too low:

~~~ bash
sh validate-invoice-example.sh invalid
~~~

This prints `FAIL: 1 failed assertion.` followed by `BR-S-08` and its explanation.
The report is written to `target/invalid-invoice-validation.svrl.xml`. This failure is expected:
Svanton correctly rejects the invoice that stock Saxon-HE 13.1 incorrectly accepts using the
same EU validator XSLT.

For a direct Java invocation from the repository root:

~~~ bash
java -jar target/Saxon-HE-accuracy-13.1.1-BETA-standalone.jar -s:target/examples/en16931/invoice-2017-ubl.xml -xsl:target/examples/en16931/EN16931-UBL-validation.xslt -o:target/invoice-validation.svrl.xml
~~~

The direct Java command writes XML without printing a summary. A successful command or script
exit means the transformations completed; invoice validation failures are recorded in the report
and printed by the script. These examples check the EN16931 UBL business rules, not XML Schema
or country-specific rules.

The bundled stylesheet is unchanged from the official
[EN16931 validator 1.3.16](https://github.com/ConnectingEurope/eInvoicing-EN16931/tree/a519ba02a59e2775436428f57ee96899feb1da8c)
and is supplied with its EUPL 1.2 license in `examples/en16931/LICENSE.txt`.
Its SHA-256 is `39f9d282867f1a49e7708d9e29a53da89643e1ee56f10cec1ebcf1277595fcbd`,
also pinned by this project's release check.

## Background

The CEN Technical Committee 434 for EU e-invoicing discussed for weeks how different software could produce identical
invoices, because the calculated amounts often varied. Spreadsheets with many scenarios were exchanged, and the tendency
was toward a simple workaround: a tolerance that accepts the variations.

In the end, only three points mattered:

1. Do not calculate with rounded values. For example, do not add up gross line amounts, even where the law allows it, as in the Netherlands.
2. Agree on a single rounding. There are more than a dozen. German VAT requires rounding half away from zero ("kaufmännisches Runden"), which differs from the default in XPath.
3. Use decimal instead of binary floating-point. It has been part of IEEE 754 since 2008.

These points are recommendations in the EN16931 amendments. They are not mandatory, because the members feared that the
industry would not accept the standard, as its software is "too weak".

## Decimal-based floating-point

Decimal floating-point was invented for the commercial sector. It was missing in the first edition of
[IEEE 754](https://ieeexplore.ieee.org/document/8766229) in 1985 and was added in 2008.
Today the major platforms provide it, for example [Java](https://docs.oracle.com/en/java/javase/11/docs/api/java.base/java/math/BigDecimal.html), [.NET](https://docs.microsoft.com/en-us/dotnet/api/system.decimal?view=net-5.0) and [Intel](https://software.intel.com/content/www/us/en/develop/articles/intel-decimal-floating-point-math-library.html).

### Invoice Example: the order of operations matters

An invoice line with a price per base quantity (EN16931 BT-146 per BT-149):

~~~ Java
quantity = 1000000000.0
priceAmount = 1.0
baseQuantity = 3
~~~

| Line amount | Saxon-HE 13.1 | Svanton |
| --- | --- | --- |
| `$quantity * ($priceAmount div $baseQuantity)`, dividing first | `333333333.333333333` | `333333333.3333333333333333333333333` |
| `$quantity * $priceAmount div $baseQuantity`, multiplying first | `333333333.333333333333333333` | `333333333.3333333333333333333333333333333333` |

Mathematically both are the same, but 1 ÷ 3 has no finite decimal result, so every
division like this has to round: stock Saxon after 18 decimal places, this fork after
34. Dividing first rounds the small value 0.333… and multiplies its rounding error by
one billion: only 9 (stock) or 25 (fork) decimal places stay correct. Multiplying first
and dividing last keeps all 18 or 34. The smallest example is
`(1.0 div 3) * 3 = 0.999999999999999999`, while `3 * 1.0 div 3 = 1`. Decimal arithmetic
makes the rounding error far smaller and predictable, but no finite precision removes it,
so the order still matters. In the energy and pharma sectors, prices with 6 to 9 decimal
places go along with high quantities, so such errors quickly reach cent level.

#### Principles for accurate invoice calculations

1. **Multiply first, divide last.** Enlarge the value (quantity × price) before a
   division that has to round (÷ base quantity, ÷ 1.19 from a gross to a net price,
   ÷ exchange rate). Dividing by 100 for a percentage never rounds in decimal.
2. **Round once, at the end.** Round each amount only when it is stated on the invoice,
   for example the line net amount to 2 decimal places, and never calculate further with
   rounded intermediate values, as the EN16931 amendments recommend.
3. **Round commercially.** Round halves away from zero, as German VAT law requires:
   −0.665 becomes −0.67, not −0.66.
4. **Calculate in decimal, not in binary.** Avoid `xs:double` and `xs:float`: binary
   floating-point cannot even store 0.1 exactly. This fork calculates XML input and
   `number()` in decimal; on other XSLT processors, cast XML input with `xs:decimal(.)`
   instead of `number(.)`.

## For further information on decimal-based floating-point

* [http://speleotrove.com/decimal/decifaq.html](http://speleotrove.com/decimal/decifaq.html)
* [https://github.com/svanteschubert/DecimalFloatingPointExample](https://github.com/svanteschubert/DecimalFloatingPointExample)
* [https://dzone.com/articles/never-use-float-and-double-for-monetary-calculation](https://dzone.com/articles/never-use-float-and-double-for-monetary-calculation)
* [https://blogs.oracle.com/corejavatechtips/the-need-for-bigdecimal](https://blogs.oracle.com/corejavatechtips/the-need-for-bigdecimal)

## Reports to Saxonica and the QT4 Community Group

* [https://saxonica.plan.io/issues/4823](https://saxonica.plan.io/issues/4823)
* [https://saxonica.plan.io/issues/5195](https://saxonica.plan.io/issues/5195)
* [https://saxonica.plan.io/issues/6408](https://saxonica.plan.io/issues/6408), which led to the
  rounding modes of `fn:round` in XPath 4.0 ([qt4cg/qtspecs#1187](https://github.com/qt4cg/qtspecs/issues/1187))
* [Ten errors found with Svanton](docs/changes-to-saxon.md#errors-reported-to-saxonica) in December 2026
* [qt4cg/qtspecs#2935](https://github.com/qt4cg/qtspecs/issues/2935): proposal for opt-in commercial
  arithmetic in XPath, XQuery and XSLT 4.0, which led to the [decimal arithmetic mode](#will-this-become-standard)

## Acknowledgement

> [!NOTE]
> 🇪🇺 Many thanks to [StandICT.eu](https://www.standict.eu/), whose fellowship supported this Saxon fork:
> fellowship project 02-300 of Open Call #2, from 15 May to 15 November 2021.
> StandICT.eu 2023 is funded by the European Union under Grant Agreement no. 951972.
