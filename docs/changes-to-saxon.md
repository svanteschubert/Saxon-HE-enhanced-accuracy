# All changes to Saxon-HE, by topic

This is the complete list of what Svanton changes in Saxon-HE, why, and which rule of the
specification it deviates from. State: **13.1.1-BETA, based on Saxon-HE 13.1**, reviewed on
22 December 2026 against the original sources of Saxon-HE 13.1.

* 45 of Saxon's Java files are modified and [one](../src/main/java/net/sf/saxon/functions/RoundHalfAwayFromZero.java) is new.
  See them all with `git diff saxon-upstream accuracy-feature -- src/main/java`.
* Every topic lists the examples (`B01`, `R03`, …) of the [README tables](../README.md#simple-calculations) that test it.
  `mvn verify` runs them on this fork and on the latest stock Saxon-HE.

| # | Topic | Stock Saxon-HE | Svanton | Since |
| --- | --- | --- | --- | --- |
| [1](#1-numbers-from-xml) | Numbers from XML (`@a + @b`) | binary `xs:double` | `xs:decimal` | 13.0.1-BETA |
| [2](#2-sum-avg-min-max) | `sum()`, `avg()`, `min()`, `max()` over XML values | binary | decimal | 13.0.1-BETA |
| [3](#3-comparing-xml-values-with-numbers) | Comparing XML values with numbers | binary | decimal | 13.0.1-BETA |
| [4](#4-literals-with-an-exponent) | Literals with an exponent (`1.5e3`) | binary | decimal | 13.0.1-BETA |
| [5](#5-number-and-xpath-10-mode) | `number()` and `version="1.0"` stylesheets | binary | decimal | 13.0.1-BETA |
| [6](#6-round) | `round(-2.5)` | −2 | −3 | 12.4 fork; with precision argument since 13.0.1-BETA |
| [7](#7-format-number) | `format-number(0.285, '0.00')` | 0.28 | 0.29 | 13.0.2-BETA |
| [8](#8-division) | Division that never ends (`1 div 3`) | 18 decimal places | at least 34 places and 34 significant digits | 13.0.1 / 13.0.3-BETA |
| [9](#9-build-and-packaging) | Build and packaging | `net.sf.saxon:Saxon-HE`, Java 17 | `com.schubert-consulting:Saxon-HE-accuracy`, Java 25 | 13.0.1-BETA |

Topics 1 to 7 deliberately deviate from the W3C specifications. Topic 8 does not: the specification
leaves the precision of a decimal division to the implementation.

## Decimal instead of binary numbers

### 1. Numbers from XML

Without a schema, every value read from XML is untyped. XPath converts it to binary `xs:double` before
calculating; this fork converts it to `xs:decimal`.

* **Rule changed:** [XPath 3.1, 3.5 Arithmetic Expressions](https://www.w3.org/TR/xpath-31/#id-arithmetic): an
  `xs:untypedAtomic` operand is cast to `xs:double`.
* **New behaviour:** `0.1`, `-5`, `1.5E3` become `xs:decimal`. `NaN`, `INF`, exponents above 400 and invalid text
  still follow the `xs:double` rules, including their errors.
* **Code:** `convertUntypedToNumeric()` and `isDecimalLexical()` in [NumericValue](../src/main/java/net/sf/saxon/value/NumericValue.java);
  used by [ArithmeticExpression](../src/main/java/net/sf/saxon/expr/ArithmeticExpression.java),
  [UntypedSequenceConverter](../src/main/java/net/sf/saxon/expr/UntypedSequenceConverter.java) and, for `xs:numeric`
  arguments such as `round(@price, 2)`, [UnionCoercionPlan](../src/main/java/net/sf/saxon/type/coercion/UnionCoercionPlan.java).
* **Tests:** B01–B04, B07–B16, B20.

### 2. sum(), avg(), min(), max()

* **Rule changed:** Functions and Operators 3.1, [14.4.5 fn:sum](https://www.w3.org/TR/xpath-functions-31/#func-sum),
  [14.4.2 fn:avg](https://www.w3.org/TR/xpath-functions-31/#func-avg),
  [14.4.4 fn:min](https://www.w3.org/TR/xpath-functions-31/#func-min) and
  [14.4.3 fn:max](https://www.w3.org/TR/xpath-functions-31/#func-max): untyped items are cast to `xs:double`.
* **New behaviour:** the same conversion as in topic 1.
* **Code:** [Sum](../src/main/java/net/sf/saxon/functions/Sum.java), [Average](../src/main/java/net/sf/saxon/functions/Average.java),
  [Minimax](../src/main/java/net/sf/saxon/functions/Minimax.java).
* **Tests:** B05, B06, B21.

### 3. Comparing XML values with numbers

* **Rule changed:** [XPath 3.1, 3.7.2 General Comparisons](https://www.w3.org/TR/xpath-31/#id-general-comparisons): an untyped
  value compared with a number is cast to `xs:double`.
* **New behaviour:** compared with a decimal or integer, the XML value is compared as `xs:decimal`. This reuses the
  comparison that Saxon already contains for XPath 4.0. Compared with an `xs:double` or `xs:float`, only `NaN` and −0
  differ: `NaN > 1` is false and `0 = -0` is true, as the specification requires; stock Saxon returns the opposite.
* **Code:** [UntypedNumericComparer](../src/main/java/net/sf/saxon/expr/sort/UntypedNumericComparer.java).
* **Tests:** B22. **Fixed in 13.1.1-BETA:** [wrong and failing comparisons](#defects-fixed-in-1311-beta).

### 4. Literals with an exponent

* **Rule changed:** [XPath 3.1, 3.1.1 Literals](https://www.w3.org/TR/xpath-31/#id-literals): `1.5e3` is an `xs:double`.
  Literals without exponent, such as `0.1`, are `xs:decimal` on every conforming processor.
* **New behaviour:** `1.5e3` is an `xs:decimal`. With an exponent above 400 it stays an `xs:double`, usually `INF` or 0.
* **Code:** `parseNumber()` in [NumericValue](../src/main/java/net/sf/saxon/value/NumericValue.java).
* **Tests:** B17, B18. **Fixed in 13.1.1-BETA:** [huge exponents](#defects-fixed-in-1311-beta).

### 5. number() and XPath 1.0 mode

* **Rule changed:** [F&O 3.1, 4.5.1 fn:number](https://www.w3.org/TR/xpath-functions-31/#func-number): the result is an
  `xs:double`. XPath 1.0 mode, which `version="1.0"` stylesheets use, calculates and compares with `number()`.
* **New behaviour:** a decimal or integer is returned unchanged, a boolean becomes the integer 1 or 0, and a string or XML
  value in decimal notation becomes an `xs:decimal`. Invalid text still gives `NaN`. Where a function expects an
  `xs:double`, such as `math:sqrt()`, XPath 1.0 mode still passes one.
* **Code:** `toNumeric()` in [Number_1](../src/main/java/net/sf/saxon/functions/Number_1.java),
  [ArithmeticExpression10](../src/main/java/net/sf/saxon/expr/compat/ArithmeticExpression10.java),
  [GeneralComparison10](../src/main/java/net/sf/saxon/expr/compat/GeneralComparison10.java),
  [TypeChecker10](../src/main/java/net/sf/saxon/expr/compat/TypeChecker10.java), result type in
  [XPath20FunctionSet](../src/main/java/net/sf/saxon/functions/registry/XPath20FunctionSet.java).
* **Fixed in 13.1.1-BETA:** [`xs:double` arguments](#defects-fixed-in-1311-beta).
* **Tests:** B19 and [point-one-plus-point-two.xsl](../src/test/resources/examples/point-one-plus-point-two.xsl).

## Commercial rounding

### 6. round()

* **Rule changed:** [F&O 3.1, 4.4.4 fn:round](https://www.w3.org/TR/xpath-functions-31/#func-round): a tie goes toward positive
  infinity, so `round(-2.5)` is −2.
* **New behaviour:** a tie goes away from zero: −3. This applies to `round($v)` and `round($v, $precision)`.
* **Two functions added:** `round-half-away-from-zero()` does the same under an explicit name;
  `round-half-to-positive-infinity()` is the original W3C rule. Other processors do not have them.
* **In the standard's future:** the [F&O 4.0 draft](https://qt4cg.org/specifications/xpath-functions-40/Overview.html#func-round) has a
  third argument, `round($v, 2, 'half-away-from-zero')`. Its default stays the rule of 3.1.
* **`xs:double` values** are rounded by their shortest decimal form: `round(xs:double('1.005'), 2)` is 1.01, although
  the binary value lies slightly below 1.005 and the specification gives 1.
* **Code:** [RoundHalfAwayFromZero](../src/main/java/net/sf/saxon/functions/RoundHalfAwayFromZero.java) (new),
  `roundHalfAwayFromZero()` in [NumericValue](../src/main/java/net/sf/saxon/value/NumericValue.java), registered in
  [XPath20FunctionSet](../src/main/java/net/sf/saxon/functions/registry/XPath20FunctionSet.java) and
  [XPath30FunctionSet](../src/main/java/net/sf/saxon/functions/registry/XPath30FunctionSet.java).
* **Tests:** R01–R08.

### 7. format-number()

* **Rule changed:** [F&O 3.1, 4.7.5 Formatting the number](https://www.w3.org/TR/xpath-functions-31/#formatting-the-number): the
  number is rounded with `round-half-to-even()`.
* **New behaviour:** a tie goes away from zero. For the original rule, call `round-half-to-even()` first.
* **Code:** `formatDecimal()` in [FormatNumber](../src/main/java/net/sf/saxon/functions/FormatNumber.java).
* **Tests:** R09, R10.

## Precision

### 8. Division

* **Rule:** [F&O 3.1, 4.2 Arithmetic operators](https://www.w3.org/TR/xpath-functions-31/#op.numeric) leaves precision and rounding of
  a decimal division to the implementation. This change therefore stays within the specification.
* **Stock Saxon** keeps 18 decimal places and rounds a tie down (`HALF_DOWN`).
* **New behaviour:** a quotient that ends is exact. One that never ends keeps at least 34 decimal places and at least
  34 significant digits, the precision of IEEE 754 decimal128, and is rounded with `HALF_UP`. The number of digits depends
  only on the value of the quotient, so equal quotients are equal: `5 div 15 = 1 div 3`. On stock Saxon,
  `1.25 div 3 = 5 div 12` is false.
* **Durations:** the same precision applies to a duration divided by a number or by another duration, and to `avg()` of
  durations. So 20 minutes ÷ 1 hour equals `1 div 3`. Stock Saxon keeps 20 decimal places.
* **Not the decimal128 format:** sums, differences and products are exact and may have more than 34 digits.
* **Code:** `internalDecimalDivide()` in [Calculator](../src/main/java/net/sf/saxon/expr/Calculator.java), `DIVIDE_PRECISION` in
  [BigDecimalValue](../src/main/java/net/sf/saxon/value/BigDecimalValue.java).
* **Tests:** P01–P03, L01–L04.
* **Discussed with Saxonica:** [#4823 Decimal Precision](https://saxonica.plan.io/issues/4823) (closed without change) and
  [#6408 HALF_DOWN instead of HALF_UP](https://saxonica.plan.io/issues/6408) (works as designed; led to the rounding modes of XPath 4.0).

## Everything else

### 9. Build and packaging

| Change | Reason |
| --- | --- |
| Maven coordinates `com.schubert-consulting:Saxon-HE-accuracy` | `net.sf.saxon` belongs to Saxonica. The Java packages stay `net.sf.saxon`, so the JAR replaces Saxon-HE. |
| Own [pom.xml](../pom.xml) | Saxonica's published POM cannot build Saxon. |
| `-standalone` JAR and release ZIP | `java -jar` works without further JARs; XML Resolver is included. |
| Java 25 or newer | Stock Saxon 13 runs on Java 17. Svanton's code has no such need: it also compiles for Java 17 (`-Djava.version=17`); only the tests need Java 21. |
| No signature of Saxonica in the JAR | The classes are changed, so the signature would be invalid. |

`DoubleValue` (an unused import) and `Int64Value` (a comment) are changed as well, without any effect.

## What did not change

Binary numbers remain where a stylesheet asks for them or where a function is defined on them:

* `xs:double(…)`, `xs:float(…)`, and calculations or comparisons with such values
* `NaN` and `INF`, which have no decimal equivalent
* `parse-json()` and `json-doc()`: JSON numbers are still `xs:double`, so `parse-json('0.1') + parse-json('0.2')` is
  0.30000000000000004. For JSON invoices, use `json-to-xml()`, whose values are XML values, or cast to `xs:decimal`.
* `math:sqrt()` and the other `math:` functions
* `<xsl:sort data-type="number">`: numbers that differ only after about 16 digits count as equal

## Side effects to know before switching

| Expression | Stock Saxon-HE | Svanton | What to do |
| --- | --- | --- | --- |
| `@a div 0`, `@a mod 0`, `1 div 0` in `version="1.0"` | `INF`, `NaN`, `INF` | error `FOAR0001` | Test the divisor first, for example the price base quantity. |
| `number('1') instance of xs:double` | true | false | Ask for `xs:numeric`. |
| `number(@a) treat as xs:double` | works | error `XPDY0050` | Write `xs:double(@a)`. |
| `number('-0')` | −0 | 0 | Decimals have no negative zero. |
| `@a >= 0`, where `@a` is `NaN` | true | false | Nothing: stock Saxon is wrong. A rule that such a value passed unnoticed now fails. |
| Multiplying an XML value 365 times | 17 digits | 1,826 digits, exact | Round intermediate results in long loops. |

Passing a decimal to a function parameter of type `xs:double` still works; XPath converts it.

## Defects fixed in 13.1.1-BETA

A systematic search with more than 300,000 expressions and 5,712 stylesheets on 22 December 2026 found these errors.
**13.0.3-BETA and earlier releases still contain them.**

Wrong results without an error message:

| Expression | 13.0.3-BETA | 13.1.1-BETA | Stock 13.1 | Cause |
| --- | --- | --- | --- | --- |
| `@a = 0.1`, `@a` is `1e-1` | false | true | true | Topic 3 compared scientific notation in XML as binary number. |
| `@a = 18446744073709551619`, `@a` is `3` | true | false | false | Integers of more than 64 bits were truncated before comparing. |
| `5 div 15 = 1 div 3` | false | true | true | Topic 8: the number of digits depended on the operands. Only in 13.0.3-BETA. |

Wrong results with large integer arguments, which were truncated to 32 or 64 bits. **Stock Saxon-HE 13.1 returns the same
wrong results as 13.0.3-BETA:**

| Expression | 13.0.3-BETA and stock 13.1 | 13.1.1-BETA |
| --- | --- | --- |
| `count(subsequence((1, 2, 3), 2, 2147483647))` | 2147483647 | 2 |
| `sum(subsequence((1, 2, 3), 2, 2147483647))` | 0 | 5 |
| `(1, 2, 3)[position() < 18446744073709551616]` | empty | 1 2 3 |
| `remove((1, 2, 3), 4294967297)` | 2 3 | 1 2 3 |
| `insert-before((1, 2, 3), 4294967297, 9)` | 9 1 2 3 | 1 2 3 9 |
| `format-integer(18446744073709551619, '1')` | 3 | 18446744073709551619 |
| `codepoints-to-string(18446744073709551681)` | A | error `FOCH0001` |
| `function-available('abs', 4294967297)`, also `function-lookup()` and `regex-group()` | true | false |
| `match="a[4294967297]"` | matches the first `a` | matches nothing |
| `<xsl:number value="9223372036854775807" start-at="5"/>` | -9223372036854775805 | 9223372036854775811 |

2147483647 is the largest 32-bit integer and a natural way to write "all remaining items". The other numbers are rare.

Wrong results and Java exceptions with dates, times and durations. **Stock Saxon-HE 13.1 has the same errors as
13.0.3-BETA:**

| Expression | 13.0.3-BETA and stock 13.1 | 13.1.1-BETA |
| --- | --- | --- |
| `xs:dayTimeDuration('PT1H') div 3` | PT19M59.999999999999999988S | PT20M |
| `days-from-duration(xs:dayTimeDuration('P3D') div 3)` | 0 | 1 |
| `avg()` of 10, 20 and 20 seconds, or any average without a finite decimal value | exception | PT16.6666666666666666666666666666666667S |
| `count(distinct-values((xs:time('10:20:30'), xs:time('10:20:29') + xs:dayTimeDuration('PT1S'))))` | 2 | 1 |
| `0.12345678901234567891 * xs:dayTimeDuration('PT1S')` | PT0.12345678901234568S | PT0.12345678901234567891S |
| `adjust-dateTime-to-timezone(xs:dateTime('2024-01-01T23:30:00-11:00'), xs:dayTimeDuration('PT14H'))` | 2024-01-02T**24**:30:00+14:00 | 2024-01-03T00:30:00+14:00 |
| `xs:dateTime('-4999-01-01T12:00:00Z') + xs:dayTimeDuration('PT1H')`, and others before November of the year −4713 | -4999-01-02T**//**:00:00Z | -4999-01-01T13:00:00Z |
| `xs:date('-26768-07-19') - xs:date('-26821-06-10')`, and others before the year −12000 | P19397D | P19398D |
| `xs:date('9805448-03-24') + xs:dayTimeDuration('P1D')`, and others beyond 5.8 million years | -1953773-03-06 | 9805448-03-25 |
| `xs:yearMonthDuration('P2147483647M') + xs:yearMonthDuration('P1M')` | -P178956970Y8M | error `FODT0002` |
| `string(xs:duration('P99999999999999999999D'))` | exception | P99999999999999999999D |
| `format-integer(15, '&#x1D7D8;')`, `format-dateTime(…, '[Z&#x7C0;&#x7C0;]')` and 53 more families of digits | digits 0 to 9 or invalid characters | digits of the picture |
| `format-time(xs:time('23:59:59+14:00'), '[Zt]')` | exception | +14:00 |
| `format-date(xs:date('2024-05-03'), '[Dw,9]')` | padded with the invalid character U+FFFF | padded with spaces |
| `format-date(xs:date('1000000000-02-01'), '[W]')` | exception | 5 |
| `getLocalDateTime()` and `getOffsetDateTime()` of [XdmAtomicValue](../src/main/java/net/sf/saxon/s9api/XdmAtomicValue.java) for `2024-01-01T00:30:00+01:00` | 2023-12-**31**T00:30 | 2024-01-01T00:30 |

The first four concern ordinary dates and durations. Equal times counted as different in `distinct-values()`,
`xsl:for-each-group`, `xsl:key` and maps if one of them was calculated and its seconds were 10, 20, 30, 40 or 50. The same
happened to `xs:dateTime` and to durations such as `PT0.5S` × 2 and `PT1S`. Saxon-HE 12.10 does not have this error.

Java exceptions, or no more memory:

| Expression | 13.0.3-BETA | 13.1.1-BETA | Stock 13.1 |
| --- | --- | --- | --- |
| `@a = 5.0`, `@a` is `NaN` | exception | false | false |
| `@a >= 0`, `@a` is `NaN` | exception | false | **true**, although every comparison with `NaN` is false ([F&O 3.1, 4.3](https://www.w3.org/TR/xpath-functions-31/#comp.numeric)) |
| `math:sqrt(4)` and other functions with `xs:double` arguments in `version="1.0"` | exception | 2 | 2 |
| `1e999999999` and other literals with an exponent above 400 | exception or no more memory | `INF` or 0 | `INF` or 0 |
| `substring('hello', 0.1)`, `substring('hello', 2, xs:double('INF'))` | exception | `hello`, `ello` | exception |
| `round-half-to-even(1, -400)` | exception | 0 | exception |
| `fold-left(1 to 40, 10.0, function($x, $y) {$x * $x})` | exception | error `FOAR0002` | exception |

* **Effect on invoices:** an invoice with the price `NaN` stopped the official EN16931 validator on 13.0.3-BETA. Now the
  validator reports rule BR-27 (the price must not be negative). On stock Saxon 13.1 it reports no error.
* **Overflow:** the exponent of a decimal product or quotient is limited to one million. Beyond it, the result is error
  `FOAR0002` or, if it is too small, 0, as [F&O 3.1, 4.2](https://www.w3.org/TR/xpath-functions-31/#op.numeric) requires.
* **Also in stock Saxon:** see the [errors reported to Saxonica](#errors-reported-to-saxonica).
* **Not limited:** the number of digits. A calculation that creates numbers with hundreds of millions of digits still needs
  more memory than available, as in stock Saxon.
* **Code:** [UntypedNumericComparer](../src/main/java/net/sf/saxon/expr/sort/UntypedNumericComparer.java),
  [TypeChecker10](../src/main/java/net/sf/saxon/expr/compat/TypeChecker10.java),
  [NumericValue](../src/main/java/net/sf/saxon/value/NumericValue.java),
  [BigDecimalValue](../src/main/java/net/sf/saxon/value/BigDecimalValue.java),
  [BigIntegerValue](../src/main/java/net/sf/saxon/value/BigIntegerValue.java),
  [Round](../src/main/java/net/sf/saxon/functions/Round.java),
  [Substring](../src/main/java/net/sf/saxon/functions/Substring.java),
  [Calculator](../src/main/java/net/sf/saxon/expr/Calculator.java),
  [DayTimeDurationValue](../src/main/java/net/sf/saxon/value/DayTimeDurationValue.java).
* **Code for large integer arguments:** [Subsequence_2](../src/main/java/net/sf/saxon/functions/Subsequence_2.java),
  [Subsequence_3](../src/main/java/net/sf/saxon/functions/Subsequence_3.java),
  [Remove](../src/main/java/net/sf/saxon/functions/Remove.java),
  [InsertBefore](../src/main/java/net/sf/saxon/functions/InsertBefore.java),
  [CodepointsToString](../src/main/java/net/sf/saxon/functions/CodepointsToString.java),
  [FormatInteger](../src/main/java/net/sf/saxon/functions/FormatInteger.java),
  [FunctionAvailable](../src/main/java/net/sf/saxon/functions/FunctionAvailable.java),
  [FunctionLookup](../src/main/java/net/sf/saxon/functions/hof/FunctionLookup.java),
  [RegexGroup](../src/main/java/net/sf/saxon/functions/RegexGroup.java),
  [FilterExpression](../src/main/java/net/sf/saxon/expr/FilterExpression.java),
  [AbstractNumberer](../src/main/java/net/sf/saxon/expr/number/AbstractNumberer.java),
  [NumberSequenceFormatter](../src/main/java/net/sf/saxon/expr/NumberSequenceFormatter.java). The same correction in
  [FilterExpressionAM](../src/main/java/net/sf/saxon/expr/FilterExpressionAM.java) and
  [AxisGetExpression](../src/main/java/net/sf/saxon/expr/AxisGetExpression.java) concerns XPath 4.0 only and is not tested,
  because XPath 4.0 needs a commercial Saxon edition.
* **Code for dates, times and durations:** [DateValue](../src/main/java/net/sf/saxon/value/DateValue.java),
  [DateTimeValue](../src/main/java/net/sf/saxon/value/DateTimeValue.java),
  [DurationValue](../src/main/java/net/sf/saxon/value/DurationValue.java),
  [DayTimeDurationValue](../src/main/java/net/sf/saxon/value/DayTimeDurationValue.java),
  [YearMonthDurationValue](../src/main/java/net/sf/saxon/value/YearMonthDurationValue.java),
  [Calculator](../src/main/java/net/sf/saxon/expr/Calculator.java),
  [FormatDate](../src/main/java/net/sf/saxon/functions/FormatDate.java),
  [FormatInteger](../src/main/java/net/sf/saxon/functions/FormatInteger.java),
  [Alphanumeric](../src/main/java/net/sf/saxon/expr/number/Alphanumeric.java),
  [NumberFormatter](../src/main/java/net/sf/saxon/expr/number/NumberFormatter.java),
  [NamedTimeZone](../src/main/java/net/sf/saxon/expr/number/NamedTimeZone.java).
* **Tests:** [NumericLimitsTest](../src/test/java/net/sf/saxon/NumericLimitsTest.java),
  [DateAndDurationTest](../src/test/java/net/sf/saxon/DateAndDurationTest.java), T01–T03.

## Errors reported to Saxonica

Unmodified Saxon-HE 12.10, 13.0 and 13.1 have these errors as well. The issues contain examples, causes and possible fixes.

| Issue | Error in stock Saxon | Svanton 13.1.1-BETA |
| --- | --- | --- |
| [#7376](https://saxonica.plan.io/issues/7376) | `NaN` in the XML counts as greater than every number | fixed |
| [#7377](https://saxonica.plan.io/issues/7377) | `subsequence($items, 2, 2147483647)` returns nothing | fixed |
| [#7378](https://saxonica.plan.io/issues/7378) | `substring('hello', 0.1)` throws an exception | fixed |
| [#7379](https://saxonica.plan.io/issues/7379) | `round()` and `round-half-to-even()` with a precision below −18 return wrong numbers | fixed |
| [#7380](https://saxonica.plan.io/issues/7380) | XPath 4.0 (13.1 only): comparisons truncate integers of more than 64 bits | fixed |
| [#7381](https://saxonica.plan.io/issues/7381) | Overflow of `xs:decimal` returns 1 or throws an exception | fixed |
| [#7382](https://saxonica.plan.io/issues/7382) | `remove()`, `insert-before()` and other functions truncate large integers | fixed |
| [#7383](https://saxonica.plan.io/issues/7383) | A date plus or minus a duration is invalid before about 4713 BC | fixed |
| [#7384](https://saxonica.plan.io/issues/7384) | Adding two `xs:yearMonthDuration` values overflows without an error | fixed |
| [#7385](https://saxonica.plan.io/issues/7385) | `format-integer()` ignores the mathematical digits | fixed |

The other errors with [dates, times and durations](#defects-fixed-in-1311-beta) have not been reported yet.

Reported earlier: [#7312](https://saxonica.plan.io/issues/7312) (`substring()` with an infinite length), [#7340](https://saxonica.plan.io/issues/7340) (`NaN` in XPath 4.0 comparisons) and
[#7353](https://saxonica.plan.io/issues/7353) (`-0.00 = 0` is false).

## Tests

| Test | Command | Checks |
| --- | --- | --- |
| [AccuracyExamplesTest](../src/test/java/net/sf/saxon/AccuracyExamplesTest.java) | `mvn test` | all 45 README examples on Svanton |
| [NumericAccuracyTest](../src/test/java/net/sf/saxon/NumericAccuracyTest.java), [AccuracyRegressionTest](../src/test/java/net/sf/saxon/AccuracyRegressionTest.java) | `mvn test` | rounding, types and limits; with and without optimizer, XQuery, JAXP. One example stays disabled: different orders of operations may differ after a division that never ends. |
| [NumericLimitsTest](../src/test/java/net/sf/saxon/NumericLimitsTest.java) | `mvn test` | `NaN`, huge exponents, integers above 32 and 64 bits, extreme positions, `xs:double` arguments in XPath 1.0 mode |
| [DateAndDurationTest](../src/test/java/net/sf/saxon/DateAndDurationTest.java) | `mvn test` | dates, times, durations and digit families; 5,000 random calculations compared with `java.time` |
| [SchematronAccuracyTest](../src/test/java/net/sf/saxon/SchematronAccuracyTest.java) | `mvn test` | VAT midpoints in a small [Schematron](../src/test/resources/schematron/invoice.sch), compiled with SchXslt |
| [StockSaxonRegressionIT](../src/test/java/net/sf/saxon/StockSaxonRegressionIT.java) | `mvn verify` | stock Saxon-HE 13.1 is wrong, Svanton is right |
| [En16931ComparisonIT](../src/test/java/net/sf/saxon/En16931ComparisonIT.java) | `mvn -Pen16931-comparison verify` | the official validator with 16 invoices on Saxon-HE 13.1 and Svanton |
| Release check | `mvn -Prelease-check verify` | the same with JARs only, without Java code of this project |

## History

The first version of 2020 was based on Saxon 10.3, in the repository [svanteschubert/Saxon-HE](https://github.com/svanteschubert/Saxon-HE):
[no doubles in NumericValue](https://github.com/svanteschubert/Saxon-HE/commit/fe8ca45c54622b467eb58fbaeae0d3edbe4461c7),
[BigDecimal with exponents](https://github.com/svanteschubert/Saxon-HE/commit/70d0a1197e298eb17dacf343553a2873352f2db2),
[higher precision of products and quotients](https://github.com/svanteschubert/Saxon-HE/commit/68c538a364e8bfd8aa5598077521ad87fb297e88).
Since 13.0.1-BETA, products are exact instead of limited to 34 digits.

## Sources

* W3C Recommendations: [XPath 3.1](https://www.w3.org/TR/xpath-31/), [Functions and Operators 3.1](https://www.w3.org/TR/xpath-functions-31/)
* Drafts of the QT4 Community Group: [XPath 4.0](https://qt4cg.org/specifications/xquery-40/xpath-40.html), [Functions and Operators 4.0](https://qt4cg.org/specifications/xpath-functions-40/Overview.html)
* Saxon-HE sources: Maven Central, [13.1](https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/13.1/); until 13.0.3-BETA [13.0](https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/13.0/)
* Outcome of the proposal for the standard: [qt4cg/qtspecs#2935](https://github.com/qt4cg/qtspecs/issues/2935), summarised in the [README](../README.md#will-this-become-standard)
