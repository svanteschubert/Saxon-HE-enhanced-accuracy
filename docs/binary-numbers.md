# What is 0.1 + 0.2?

The well-known joke about JavaScript is correct: `0.1 + 0.2` gives `0.30000000000000004`.
It is not a bug of JavaScript. Its [Number type](https://tc39.es/ecma262/#sec-ecmascript-language-types-number-type) is binary
floating-point (IEEE 754 `double`), and binary numbers cannot store 0.1, just as decimal numbers cannot store 1/3:

| Written | Stored in binary |
| --- | --- |
| 0.1 | 0.1000000000000000055511151231257827… |
| 0.2 | 0.2000000000000000111022302462515654… |
| 0.1 + 0.2 | 0.3000000000000000444089209850062616… |
| 0.3 | 0.2999999999999999888977697537484345… |

## Does the joke work for XSLT?

Yes, with a twist: in XSLT the answer depends on **where the numbers come from**.

| Processor | `0.1 + 0.2` typed into the code | 0.1 and 0.2 read from XML | From XML: equal to 0.3? |
| --- | --- | --- | --- |
| JavaScript (Node.js 26) | 0.30000000000000004 | – | – |
| Saxon-HE 13.1, `version="1.0"` | 0.30000000000000004 | 0.30000000000000004 | false |
| Saxon-HE 13.1, `version="3.0"` | **0.3** | 0.30000000000000004 | false |
| libxslt 1.1.35 (`xsltproc`), XSLT 1.0 | 0.3 | 0.3 | **false** |
| Svanton, `version="1.0"` and `"3.0"` | **0.3** | **0.3** | **true** |

* Since XSLT 2.0, a number typed as `0.1` is an exact `xs:decimal`. So a quick test in the code looks fine.
* An invoice amount comes from XML. Without a schema it has no type, and the specification
  [prescribes](https://www.w3.org/TR/xpath-31/#id-arithmetic) binary `xs:double` for it. That is the case that matters.
* libxslt hides the problem: it prints 0.3 but still compares the binary values.

Try it with any XSLT processor:

~~~ bash
xsltproc src/test/resources/examples/point-one-plus-point-two.xsl src/test/resources/examples/point-one-plus-point-two.xml
~~~

### This is no joke for invoices

The official EU validator on stock Saxon-HE 13.1 accepts an invoice whose VAT taxable amount is 1.00 EUR too low,
because `196.37 + 1` is 197.37000000000000455 in binary. See the
[README](../README.md#the-official-eu-validator-accepts-an-incorrect-vat-taxable-amount).

### Without Svanton

Cast every XML value yourself: `xs:decimal(@a) + xs:decimal(@b)` is 0.3 on every conforming processor. One
forgotten cast is enough to be binary again, and `round()` still takes −2.5 to −2.

## Which XSLT 3.0 processors exist besides Saxon?

Few. On 22 December 2026, Altova offered the only finished alternative that this search found:

| Processor | Vendor, licence | XSLT 3.0 support |
| --- | --- | --- |
| [Saxon](https://www.saxonica.com/html/products/latest.html) (SaxonJ 13.1, SaxonCS 13.1, SaxonC 13.1.1, SaxonJS 2.7) | Saxonica; HE is open source, PE and EE are commercial | The reference for most users |
| [RaptorXML Server](https://www.altova.com/manual/RaptorXML/raptorxmlserver/xsxqengine_xslt30.html) and [XMLSpy](https://www.altova.com/manual/XMLSpy/spyenterprise/xsxqengine_xslt30.html) 2027 | Altova, commercial | Yes, without streaming. [Division](https://www.altova.com/manual/XMLSpy/spyenterprise/fx.html) keeps 19 decimal places and cuts off the rest. |
| [Apache Xalan-J, XSLT 3.0 branch](https://xalan.apache.org/xalan-j/xsl3/release/beta1/RELEASE-NOTES.txt) | Apache Software Foundation, open source | Beta 1 of 30 June 2026. Its [status report](https://xalan.apache.org/xalan-j/xsl3/xalanj_xslt3.0_implementation_status.pdf) says it may not be complete; no streaming. |
| [Xee](https://github.com/Paligo/xee) | Paligo, open source (Rust) | Incomplete, in development |
| [xrust](https://github.com/ballsteve/xrust) | Open source (Rust) | Incomplete, in development |
| [weft-xml](https://docs.rs/crate/weft-xml) | Open source (Rust) | Partial; version 0.3.0 of 4 December 2026 |

The website of another processor, Exselt, could not be reached. xsltproc/libxslt and the web browsers support only XSLT 1.0.

A processor that follows the specification has to calculate XML values in binary, so the joke applies to every one of
them. Apart from the engines in the first table, this has not been tested here. To test a processor yourself, run
[accuracy-regression.xsl](../src/test/resources/examples/accuracy-regression.xsl) on
[accuracy-examples.xml](../src/test/resources/examples/accuracy-examples.xml). It prints `PASS` or `FAIL` for each of the 45
calculations and needs `xsl:evaluate`, which Xalan-J switches off by default.
