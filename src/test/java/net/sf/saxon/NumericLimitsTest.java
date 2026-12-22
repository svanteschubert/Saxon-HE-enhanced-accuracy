package net.sf.saxon;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.stream.Stream;
import javax.xml.transform.stream.StreamSource;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XPathCompiler;
import net.sf.saxon.s9api.XPathSelector;
import net.sf.saxon.s9api.XdmItem;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XsltTransformer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.Timeout;

/**
 * Unusual numbers must give a correct result or an XPath error, but never a Java exception, an
 * endless calculation or a silently wrong result: NaN and infinity, huge exponents, integers of
 * more than 32 or 64 bits, extreme rounding positions, and xs:double arguments in XPath 1.0 mode.
 *
 * All cases except those marked "unchanged" failed in 13.0.3-BETA.
 */
@Timeout(60)
public class NumericLimitsTest {

    /** 2^64 + 3: its lowest 64 bits are those of 3 */
    private static final String BIG_THREE = "18446744073709551619";

    private static final String DOC = "<v nan='NaN' inf='INF' three='3' big='" + BIG_THREE
            + "' tenth='1e-1' price='1.005e0' zero='0' four='4' huge='1e400'/>";

    private static Processor processor;
    private static XdmNode document;

    @BeforeAll
    static void setUp() throws SaxonApiException {
        processor = new Processor(false);
        document = processor.newDocumentBuilder().build(new StreamSource(new StringReader(DOC)));
    }

    private static String eval(String expression, boolean xpath10) throws SaxonApiException {
        XPathCompiler compiler = processor.newXPathCompiler();
        compiler.setBackwardsCompatible(xpath10);
        compiler.declareNamespace("math", "http://www.w3.org/2005/xpath-functions/math");
        try {
            XPathSelector selector = compiler.compile(expression).load();
            selector.setContextItem(document.children().iterator().next());
            StringBuilder result = new StringBuilder();
            for (XdmItem item : selector.evaluate()) {
                String value = item.getStringValue();
                // A number with a billion digits does not fit into a failure message
                Assertions.assertTrue(value.length() < 1000, () -> value.length() + " characters: " + expression);
                result.append(result.isEmpty() ? "" : " ").append(value);
            }
            return result.toString();
        } catch (OutOfMemoryError e) {
            // JUnit would abort the whole test run without naming the expression
            return Assertions.fail("Out of memory: " + expression);
        }
    }

    /** @param cases pairs of an expression and its expected string value */
    private static Stream<DynamicTest> check(boolean xpath10, String... cases) {
        return Stream.iterate(0, i -> i < cases.length, i -> i + 2).map(i ->
                DynamicTest.dynamicTest(cases[i],
                        () -> Assertions.assertEquals(cases[i + 1], eval(cases[i], xpath10))));
    }

    private static void assertError(String code, String expression) {
        SaxonApiException error = Assertions.assertThrows(SaxonApiException.class,
                () -> eval(expression, false), expression);
        Assertions.assertEquals(code, error.getErrorCode().getLocalName(), expression);
    }

    /** F&amp;O 3.1, section 4.3: every comparison with NaN is false, only "not equal" is true. */
    @TestFactory
    @DisplayName("NaN from XML: only != is true")
    Stream<DynamicTest> nanComparison() {
        return check(false,
                "@nan = 5.0", "false",
                "@nan != 5.0", "true",
                "@nan < 5.0", "false",
                "@nan >= 0", "false",     // stock Saxon 13.1: true
                "0 <= @nan", "false",     // stock Saxon 13.1: true
                "@nan > 1", "false",      // stock Saxon 13.1: true
                "@nan > xs:double('1')", "false",
                "(@nan, @three) = 3", "true",
                "@inf > 5", "true",       // unchanged
                "@inf = 5.0", "false");  // unchanged
    }

    @TestFactory
    @DisplayName("Integers of more than 64 bits are not truncated")
    Stream<DynamicTest> bigIntegerComparison() {
        return check(false,
                "@three = " + BIG_THREE, "false",
                "@three < " + BIG_THREE, "true",
                "@big = 3", "false",      // unchanged
                "@big = " + BIG_THREE, "true"); // unchanged
    }

    @TestFactory
    @DisplayName("Scientific notation in XML equals the same decimal number")
    Stream<DynamicTest> scientificNotationComparison() {
        return check(false,
                "@tenth = 0.1", "true",
                "@tenth > 0.1", "false",
                "@price = 1.005", "true",
                "@price = 1.005e0", "true",
                "@huge = 1e400", "true",
                "@zero = xs:double('-0')", "true"); // stock Saxon 13.1: false
    }

    @TestFactory
    @DisplayName("Literals with a huge exponent are INF or zero")
    Stream<DynamicTest> hugeExponents() {
        return check(false,
                "1e999999999", "INF",
                "1 + 1e2147483648", "INF",
                "@three * 1e-999999999", "0",
                "distinct-values((@three, 1e999999999))", "3 INF",
                "format-number(1e999999999, '0.00')", "Infinity",
                "string-length(string(1e400))", "401", // unchanged: still a decimal
                "1.5e3 instance of xs:decimal", "true"); // unchanged
    }

    /** F&amp;O 3.1, section 4.2: overflow of xs:decimal is an error, underflow gives 0. */
    @Test
    @DisplayName("Decimal overflow is error FOAR0002, underflow is zero")
    void decimalOverflow() throws SaxonApiException {
        assertError("FOAR0002", "1 + fold-left(1 to 40, 10.0, function($x, $y) {$x * $x})");
        assertError("FODT0002", "fold-left(1 to 6000, xs:dayTimeDuration('PT1S'), function($x, $y) {$x * 1e400})");
        Assertions.assertEquals("1", eval("1 + fold-left(1 to 40, 0.1, function($x, $y) {$x * $x})", false));
        // Many decimal places are no underflow: 1.0000000001 to the power of 2^17
        Assertions.assertEquals("1.00001310728", eval(
                "substring(string(fold-left(1 to 17, 1.0000000001, function($x, $y) {$x * $x})), 1, 13)", false));
    }

    @TestFactory
    @DisplayName("Extreme rounding positions")
    Stream<DynamicTest> rounding() {
        return check(false,
                "round-half-to-even(1, -400)", "0",
                "round-half-to-even(5e0, -2147483648)", "0",
                "round-half-to-even(xs:double('-5'), -2147483648)", "-0",
                "round-half-to-even(123456789012345678901234567890, -20)", "123456789000000000000000000000",
                "round-half-to-even(25, -1)", "20", // unchanged
                "round-half-to-even(5, -1)", "0",   // unchanged
                "round-half-to-even(6, -1)", "10",  // unchanged
                "round-half-to-even(0.6, 0)", "1",  // unchanged
                "round(5, -1)", "10");              // unchanged
    }

    @TestFactory
    @DisplayName("substring() with positions that round to 0 or exceed 32 bits")
    Stream<DynamicTest> substring() {
        return check(false,
                "substring('hello', 0.1)", "hello", // stock Saxon 13.1: Java exception
                "substring('hello', 2, xs:double('INF'))", "ello", // stock Saxon 13.1: Java exception
                "substring('hello', 4, 4294967295)", "lo", // stock Saxon 13.1: Java exception
                "substring('hello', 2, 9223372036854775807)", "ello",
                "substring('hello', -4294967294, 3)", "",
                "substring('hello', xs:double('-INF'), xs:double('INF'))", "", // unchanged
                "substring('hello', 1.5, 2.6)", "ell", // unchanged: example of the specification
                "substring('hello', 0, 3)", "he",      // unchanged: example of the specification
                "substring('hello', -3, 5)", "h",     // unchanged
                "substring('hello', 2)", "ello");      // unchanged
    }

    /** The largest int is a natural way to write "all remaining items". */
    @TestFactory
    @DisplayName("Positions and lengths beyond 32 or 64 bits are not truncated")
    Stream<DynamicTest> positions() {
        return check(false,
                "subsequence((1, 2, 3), 2, 2147483647)", "2 3",
                "subsequence((1, 2, 3), 2e0, 2147483647)", "2 3",
                "subsequence((1, 2, 3), 1, 2147483647)", "1 2 3", // unchanged
                "subsequence((1, 2, 3), " + BIG_THREE + ")", "",
                "subsequence((1, 2, 3), -4294967294, 9223372036854775807)", "1 2 3",
                "subsequence((1, 2, 3), xs:double('NaN'))", "",
                "subsequence(subsequence((1, 2, 3, 4), 3), 1, 2147483646)", "3 4",
                "(1, 2, 3)[position() = 2 to 2147483648]", "2 3",
                "(1, 2, 3)[position() < " + BIG_THREE + "]", "1 2 3",
                "(1, 2, 3)[position() > 9223372036854775807]", "",
                "(1, 2, 3)[position() != 4294967297]", "1 2 3",
                "(1, 2, 3)[" + BIG_THREE + "]", "", // unchanged
                "remove((1, 2, 3), 4294967297)", "1 2 3",
                "remove((1, 2, 3), -4294967295)", "1 2 3",
                "remove((1, 2, 3), 2)", "1 3", // unchanged
                "insert-before((1, 2, 3), 4294967297, 9)", "1 2 3 9",
                "insert-before((1, 2, 3), " + BIG_THREE + ", 9)", "1 2 3 9",
                "insert-before((1, 2, 3), -4294967294, 9)", "9 1 2 3",
                "insert-before((1, 2, 3), 0, 9)", "9 1 2 3"); // unchanged
    }

    /** F&amp;O 3.1, section 4.6.1: beyond the limit of a format token, the token "1" is used. */
    @TestFactory
    @DisplayName("format-integer() writes all digits of integers beyond 64 bits")
    Stream<DynamicTest> formatInteger() {
        return check(false,
                "format-integer(" + BIG_THREE + ", '1')", BIG_THREE,
                "format-integer(-" + BIG_THREE + ", '1')", "-" + BIG_THREE,
                "format-integer(-9223372036854775808, '1')", "-9223372036854775808",
                "format-integer(" + BIG_THREE + ", '#,##0')", "18,446,744,073,709,551,619",
                "format-integer(" + BIG_THREE + ", '0000000000000000000000')", "0018446744073709551619",
                "format-integer(" + BIG_THREE + ", '1;o')", BIG_THREE + "th",
                "format-integer(18446744073709551621, '1;o', 'en')", "18446744073709551621st",
                "format-integer(" + BIG_THREE + ", '\u0661')",
                "\u0661\u0668\u0664\u0664\u0666\u0667\u0664\u0664\u0660\u0667"
                        + "\u0663\u0667\u0660\u0669\u0665\u0665\u0661\u0666\u0661\u0669",
                "format-integer(" + BIG_THREE + ", 'w')", BIG_THREE,
                "format-integer(" + BIG_THREE + ", 'I')", BIG_THREE,
                "format-integer(3, 'w')", "three"); // unchanged
    }

    @Test
    @DisplayName("codepoints-to-string() rejects integers beyond 64 bits")
    void codepoints() throws SaxonApiException {
        assertError("FOCH0001", "codepoints-to-string(18446744073709551681)");
        Assertions.assertEquals("A", eval("codepoints-to-string(65)", false));
    }

    @Test
    @DisplayName("XSLT functions, patterns and xsl:number with integers beyond 32 or 64 bits")
    void xslt() throws SaxonApiException {
        String stylesheet = """
                <xsl:stylesheet version="3.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
                  <xsl:output method="text"/>
                  <xsl:param name="arity" select="4294967297"/>
                  <xsl:template match="/">
                    <xsl:apply-templates select="//a"/>
                    <xsl:analyze-string select="'xy'" regex="(x)(y)">
                      <xsl:matching-substring>
                        <xsl:value-of select="'', regex-group(0), regex-group(2), regex-group(4294967297), ''" separator="|"/>
                      </xsl:matching-substring>
                    </xsl:analyze-string>
                    <xsl:value-of select="function-available('abs', 1), function-available('abs', 4294967297),
                        function-available('abs', $arity)" separator="|"/>
                    <xsl:text>|</xsl:text>
                    <xsl:number value="9223372036854775807" start-at="5"/>
                  </xsl:template>
                  <xsl:template match="a[4294967297]" priority="3">wrong</xsl:template>
                  <xsl:template match="a[18446744073709551618]" priority="2">wrong</xsl:template>
                  <xsl:template match="a[3]" priority="1">third</xsl:template>
                  <xsl:template match="a">a</xsl:template>
                </xsl:stylesheet>
                """;
        XsltTransformer transformer = processor.newXsltCompiler()
                .compile(new StreamSource(new StringReader(stylesheet))).load();
        transformer.setSource(new StreamSource(new StringReader("<v><a/><a/><a/></v>")));
        StringWriter result = new StringWriter();
        transformer.setDestination(processor.newSerializer(result));
        transformer.transform();
        Assertions.assertEquals("aathird|xy|y||true|false|false|9223372036854775811", result.toString());
    }

    @TestFactory
    @DisplayName("XPath 1.0 mode: xs:double arguments")
    Stream<DynamicTest> xpath10() {
        return check(true,
                "math:sqrt(4)", "2",
                "math:sqrt(@four)", "2",
                "math:pow(@four, 2)", "16",
                "math:atan2(0, 1)", "0",
                "math:sqrt('x')", "NaN", // unchanged
                "1 + math:sqrt(4)", "3",
                "@four * 0.1", "0.4"); // unchanged: arithmetic stays decimal
    }
}
