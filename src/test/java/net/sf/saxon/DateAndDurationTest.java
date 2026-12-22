package net.sf.saxon;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import java.util.stream.Stream;
import javax.xml.transform.stream.StreamSource;
import net.sf.saxon.s9api.ItemType;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XPathCompiler;
import net.sf.saxon.s9api.XPathSelector;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XsltTransformer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.Timeout;

/**
 * Calculations with dates, times and durations, and formatting them, must give a correct result or
 * an XPath error, but never a malformed value, a Java exception or a silently wrong result.
 *
 * All cases except those marked "unchanged" fail in 13.0.3-BETA and in stock Saxon-HE 13.1.
 */
@Timeout(60)
class DateAndDurationTest {

    private static final Processor PROCESSOR = new Processor(false);

    private static String eval(String expression) throws SaxonApiException {
        return PROCESSOR.newXPathCompiler().evaluateSingle(expression, null).getStringValue();
    }

    /** @param cases pairs of an expression and its expected string value */
    private static Stream<DynamicTest> check(String... cases) {
        return Stream.iterate(0, i -> i < cases.length, i -> i + 2).map(i ->
                DynamicTest.dynamicTest(cases[i], () -> Assertions.assertEquals(cases[i + 1], eval(cases[i]))));
    }

    /** @param expressions expressions that must raise the error with the given code */
    private static Stream<DynamicTest> checkError(String code, String... expressions) {
        return Stream.of(expressions).map(expression -> DynamicTest.dynamicTest(code + ": " + expression, () -> {
            SaxonApiException e = Assertions.assertThrows(SaxonApiException.class, () -> eval(expression));
            Assertions.assertEquals(code, e.getErrorCode() == null ? e.toString() : e.getErrorCode().getLocalName());
        }));
    }

    @TestFactory
    @DisplayName("Divisions of durations are exact, or as precise as divisions of decimals")
    Stream<DynamicTest> division() {
        return check(
                "xs:dayTimeDuration('PT1H') div 3", "PT20M",
                "minutes-from-duration(xs:dayTimeDuration('PT1H') div 3)", "20",
                "xs:dayTimeDuration('P3D') div 3 = xs:dayTimeDuration('P1D')", "true",
                "xs:dayTimeDuration('PT3S') div xs:double('3')", "PT1S",
                "xs:dayTimeDuration('PT1S') div 3", "PT0.3333333333333333333333333333333333S",
                "xs:dayTimeDuration('P1DT2H30M10.5S') div 1.5", "PT17H40M7S", // unchanged
                "xs:dayTimeDuration('P1D') div xs:double('INF')", "PT0S", // unchanged
                "xs:yearMonthDuration('P7M') div 14", "P1M",
                "xs:yearMonthDuration('-P15M') div 6", "-P2M", // -2.5 is rounded up, as in F&O 3.1, 8.4.4
                "xs:yearMonthDuration('P2Y11M') div 1.5", "P1Y11M", // unchanged
                "xs:yearMonthDuration('P1Y') div xs:double('INF')", "P0M", // unchanged
                "xs:dayTimeDuration('PT20M') div xs:dayTimeDuration('PT1H') = 1 div 3", "true",
                "xs:yearMonthDuration('P4M') div xs:yearMonthDuration('P1Y') = 1 div 3", "true");
    }

    @TestFactory
    @DisplayName("avg() of durations, and decimals multiplied by durations")
    Stream<DynamicTest> averageAndProduct() {
        return check(
                "avg((xs:dayTimeDuration('PT10S'), xs:dayTimeDuration('PT20S'), xs:dayTimeDuration('PT20S')))",
                "PT16.6666666666666666666666666666666667S",
                "avg((xs:dayTimeDuration('PT1H'), xs:dayTimeDuration('PT2H')))", "PT1H30M", // unchanged
                "0.12345678901234567891 * xs:dayTimeDuration('PT1S')", "PT0.12345678901234567891S",
                "12345678901234567890 * xs:dayTimeDuration('PT1S')", "P142889802097622DT7H31M30S");
    }

    @TestFactory
    @DisplayName("Equal dates, times and durations are one value for distinct-values()")
    Stream<DynamicTest> distinctValues() {
        return check(
                "count(distinct-values((xs:time('10:20:30'), xs:time('10:20:29') + xs:dayTimeDuration('PT1S'))))", "1",
                "count(distinct-values((xs:dateTime('2026-12-22T10:20:30Z'), "
                        + "xs:dateTime('2026-12-22T10:20:29Z') + xs:dayTimeDuration('PT1S'))))", "1",
                "count(distinct-values((xs:dayTimeDuration('PT1S'), xs:dayTimeDuration('PT0.5S') * 2)))", "1",
                "count(distinct-values((xs:time('10:20:30'), xs:time('10:20:31'))))", "2"); // unchanged
    }

    @Test
    @DisplayName("Equal times form one group")
    void grouping() throws SaxonApiException {
        String stylesheet = """
                <xsl:stylesheet version="3.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                                xmlns:xs="http://www.w3.org/2001/XMLSchema">
                  <xsl:output method="text"/>
                  <xsl:template match="/">
                    <xsl:for-each-group select="//call"
                        group-by="if (@end) then xs:time(@end) else xs:time(@start) + xs:dayTimeDuration(@length)">
                      <xsl:value-of select="current-grouping-key(), count(current-group()), ''"/>
                    </xsl:for-each-group>
                  </xsl:template>
                </xsl:stylesheet>
                """;
        XsltTransformer transformer = PROCESSOR.newXsltCompiler()
                .compile(new StreamSource(new StringReader(stylesheet))).load();
        transformer.setSource(new StreamSource(new StringReader("""
                <v><call start="10:00:05" length="PT15S"/><call end="10:00:20"/></v>""")));
        StringWriter result = new StringWriter();
        transformer.setDestination(PROCESSOR.newSerializer(result));
        transformer.transform();
        Assertions.assertEquals("10:00:20 2 ", result.toString());
    }

    @TestFactory
    @DisplayName("Dates before Julian day 0, in November of the year -4713, and in distant years")
    Stream<DynamicTest> distantDates() {
        return check(
                "xs:dateTime('-4999-01-01T12:00:00Z') + xs:dayTimeDuration('PT1H')", "-4999-01-01T13:00:00Z",
                "xs:dateTime('-4713-01-01T00:00:00Z') - xs:dayTimeDuration('PT1S')", "-4714-12-31T23:59:59Z",
                "xs:dateTime('-4999-01-01T00:00:00Z') - xs:dayTimeDuration('PT0.25S')", "-5000-12-31T23:59:59.75Z",
                "xs:time('00:00:01Z') - xs:dayTimeDuration('P9999999DT2S')", "23:59:59Z",
                "xs:date('-26768-07-19') - xs:date('-26821-06-10')", "P19398D",
                "xs:date('9805448-03-24') + xs:dayTimeDuration('P1D')", "9805448-03-25",
                "xs:date('2000-12-31') + xs:yearMonthDuration('P2147483647M')", "178958971-07-31",
                "format-date(xs:date('-26768-07-19'), '[F1] [d1]')", "1 201",
                "format-date(xs:date('1000000000-02-01'), '[W]')", "5",
                "format-dateTime(xs:dateTime('1000000001-01-01T12:00:00Z'), '[H]', 'en', (), 'Europe/Berlin')", "13");
    }

    @Test
    @DisplayName("Random dates and durations agree with java.time")
    void randomDates() throws SaxonApiException {
        int[][] eras = {{1000, 9000}, {-9000, -4000}, {-40_000, -12_001}, {5_900_000, 900_000_000}, {-900_000_000, -5_900_000}};
        QName start = new QName("start");
        QName length = new QName("length");
        XPathCompiler compiler = PROCESSOR.newXPathCompiler();
        compiler.declareVariable(start);
        compiler.declareVariable(length);
        XPathSelector end = compiler.compile("$start + $length").load();
        XPathSelector difference = compiler.compile("($start + $length) - $start = $length").load();
        XPathSelector date = compiler.compile("xs:date($start) + $length").load();
        Random random = new Random(7383);
        for (int[] era : eras) {
            for (int i = 0; i < 1000; i++) {
                LocalDateTime from = LocalDateTime.of(random.nextInt(era[0], era[1]), random.nextInt(1, 13),
                        random.nextInt(1, 29), random.nextInt(24), random.nextInt(60), random.nextInt(60));
                long seconds = random.nextLong(-3_000_000_000L, 3_000_000_000L) / (i % 3 == 0 ? 100_000 : 1);
                XdmAtomicValue startValue = new XdmAtomicValue(lexical(from) + "Z", ItemType.DATE_TIME);
                XdmAtomicValue lengthValue = new XdmAtomicValue(
                        (seconds < 0 ? "-" : "") + "PT" + Math.abs(seconds) + "S", ItemType.DAY_TIME_DURATION);
                for (XPathSelector selector : new XPathSelector[] {end, difference, date}) {
                    selector.setVariable(start, startValue);
                    selector.setVariable(length, lengthValue);
                }
                String message = startValue + " + " + lengthValue;
                Assertions.assertEquals(lexical(from.plusSeconds(seconds)) + "Z",
                        end.evaluateSingle().getStringValue(), message);
                Assertions.assertEquals("true", difference.evaluateSingle().getStringValue(), message);
                Assertions.assertEquals(
                        lexical(from.toLocalDate().atStartOfDay().plusSeconds(seconds)).replaceFirst("T.*", "Z"),
                        date.evaluateSingle().getStringValue(), "xs:date: " + message);
            }
        }
    }

    /** java.time writes a plus sign before years of more than four digits, xs:dateTime does not allow it */
    private static String lexical(LocalDateTime value) {
        return (value.getYear() < 0 ? "-" : "") + String.format("%04d", Math.abs(value.getYear()))
                + value.format(DateTimeFormatter.ofPattern("-MM-dd'T'HH:mm:ss"));
    }

    @TestFactory
    @DisplayName("Overflow is an error")
    Stream<DynamicTest> overflow() {
        return Stream.concat(
                checkError("FODT0002",
                        "xs:yearMonthDuration('P2147483647M') + xs:yearMonthDuration('P1M')",
                        "xs:yearMonthDuration('-P2147483647M') - xs:yearMonthDuration('P1M')",
                        "sum((xs:yearMonthDuration('P2147483647M'), xs:yearMonthDuration('P1M')))",
                        "xs:yearMonthDuration('-P1073741824M') * 2",
                        "xs:yearMonthDuration('P2147483647M') * 2"), // unchanged
                checkError("FODT0001",
                        "xs:date('2147483647-12-31') + xs:dayTimeDuration('P1D')",
                        "xs:date('2147483647-12-31') + xs:yearMonthDuration('P1M')",
                        "xs:dateTime('2147483647-12-31T23:00:00Z') + xs:dayTimeDuration('PT2H')",
                        "xs:date('2000-01-01') + xs:dayTimeDuration('P18446744073709551617D')"));
    }

    @TestFactory
    @DisplayName("Durations of more than 2^63 days")
    Stream<DynamicTest> longDurations() {
        return check(
                "string(xs:duration('-P99999999999999999999D'))", "-P99999999999999999999D",
                "days-from-duration(xs:dayTimeDuration('-P99999999999999999999D'))", "-99999999999999999999");
    }

    @TestFactory
    @DisplayName("Time zones that differ by more than 24 hours, such as American Samoa and Kiribati")
    Stream<DynamicTest> timezones() {
        return check(
                "adjust-dateTime-to-timezone(xs:dateTime('2024-01-01T23:30:00-11:00'), xs:dayTimeDuration('PT14H'))",
                "2024-01-03T00:30:00+14:00",
                "adjust-dateTime-to-timezone(xs:dateTime('2024-01-01T00:10:00+14:00'), xs:dayTimeDuration('-PT11H'))",
                "2023-12-30T23:10:00-11:00",
                "adjust-time-to-timezone(xs:time('23:30:00-11:00'), xs:dayTimeDuration('PT14H'))", "00:30:00+14:00",
                "adjust-dateTime-to-timezone(xs:dateTime('2024-01-01T23:30:00-05:00'), xs:dayTimeDuration('PT1H'))",
                "2024-01-02T05:30:00+01:00"); // unchanged
    }

    @TestFactory
    @DisplayName("format-date() and format-time() with unusual pictures")
    Stream<DynamicTest> pictures() {
        return check(
                "format-time(xs:time('23:59:59+14:00'), '[Zt]')", "+14:00",
                "format-time(xs:time('23:59:59Z'), '[Zt]')", "Z", // unchanged
                "format-date(xs:date('2024-05-03'), '[Dw,9]|')", "three    |",
                "format-date(xs:date('2024-05-03'), '[Ma,3]|')", "e  |",
                "format-date(xs:date('2024-05-03'), '[DI,5]|')", "III  |", // unchanged
                "format-date(xs:date('2024-05-03'), '[D#0,4]|')", "0003|",
                "format-date(xs:date('2024-05-03'), '[Do,3]|')", "003|");
    }

    @Test
    @DisplayName("format-integer(), format-dateTime() and xsl:number know every family of decimal digits")
    void digitFamilies() throws SaxonApiException {
        int families = 0;
        for (int zero = 0; zero <= Character.MAX_CODE_POINT; zero++) {
            if (Character.isDigit(zero) && Character.digit(zero, 10) == 0) {
                families++;
                String digit = Character.toString(zero);
                String name = "U+" + Integer.toHexString(zero);
                Assertions.assertEquals(digits(zero, "1234567890"),
                        eval("format-integer(1234567890, '" + digit + "')"), name);
                Assertions.assertEquals(digits(zero, "0.012"),
                        eval("format-integer(12, '" + digit + "." + digit.repeat(3) + "')"), name);
                Assertions.assertEquals(digits(zero, "2026-05-03 +05:30"),
                        eval("format-dateTime(xs:dateTime('2026-05-03T10:20:30+05:30'), '[Y" + digit + "]-[M" + digit
                                + digit + "]-[D" + digit + ",2] [Z" + digit.repeat(2) + ":" + digit.repeat(2) + "]')"), name);
            }
        }
        Assertions.assertTrue(families > 60, "Java knows " + families + " families");
    }

    private static String digits(int zero, String western) {
        StringBuilder result = new StringBuilder();
        western.chars().forEach(c -> result.appendCodePoint(c >= '0' && c <= '9' ? zero + c - '0' : c));
        return result.toString();
    }

    @Test
    @DisplayName("Conversion to java.time keeps the date")
    void javaTime() throws SaxonApiException {
        XdmAtomicValue newYear = new XdmAtomicValue("2024-01-01T00:30:00+01:00", ItemType.DATE_TIME);
        Assertions.assertEquals(LocalDateTime.of(2024, 1, 1, 0, 30), newYear.getLocalDateTime());
        Assertions.assertEquals(OffsetDateTime.of(2024, 1, 1, 0, 30, 0, 0, ZoneOffset.ofHours(1)), newYear.getOffsetDateTime());
        Assertions.assertEquals(LocalDateTime.of(1969, 12, 31, 0, 0),
                new XdmAtomicValue("1969-12-31T00:00:00", ItemType.DATE_TIME).getLocalDateTime());
    }
}
