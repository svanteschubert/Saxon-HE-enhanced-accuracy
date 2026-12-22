package net.sf.saxon;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.sf.saxon.AccuracyExamples.Example;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests that the latest stock Saxon-HE fails and this fork passes: mvn verify.
 *
 * Every calculation runs on both engines, each in its own JVM: the unchanged Saxon-HE JAR from
 * Maven Central (pom.xml: stock.saxon.version) and the standalone JAR of this build. A test passes
 * only if this fork is right and stock Saxon is wrong. If a new Saxon release corrects a case, its
 * test fails and says so: this fork may then no longer be needed for it.
 */
class StockSaxonRegressionIT {

    private static final Path ROOT = Path.of(System.getProperty("saxon.base.dir"));
    private static final Path OUTPUT = Path.of(System.getProperty("regression.output"));
    private static final Path EXAMPLES = ROOT.resolve(AccuracyExamples.EXAMPLES);
    private static final Path RESOURCES = EXAMPLES.getParent();
    private static final String STOCK_NAME = "Saxon-HE " + System.getProperty("stock.saxon.version");

    /** The result of one transformation: exit code, console output and result file. */
    private record Run(int exit, String log, Path result) {
        String text() throws Exception {
            assertEquals(0, exit, log);
            return Files.readString(result);
        }
    }

    /** All transformations of one engine. */
    private record Engine(Run examples, Run regression, Run invoice, Run joke) { }

    private static List<Example> examples;
    private static Engine stock;
    private static Engine svanton;

    @BeforeAll
    static void runBothEngines() throws Exception {
        Files.createDirectories(OUTPUT);
        examples = AccuracyExamples.load(EXAMPLES);
        String stockJars;
        try (Stream<Path> jars = Files.list(Path.of(System.getProperty("regression.stock.dir")))) {
            stockJars = String.join(File.pathSeparator, jars.map(Path::toString).sorted().toList());
        }
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Run>> stockRuns = start(pool, "stock", stockJars);
            List<Future<Run>> svantonRuns = start(pool, "svanton", System.getProperty("regression.fork.jar"));
            stock = finish(stockRuns);
            svanton = finish(svantonRuns);
        } finally {
            pool.shutdownNow();
        }
    }

    private static List<Future<Run>> start(ExecutorService pool, String engine, String classpath) {
        Path invoices = ROOT.resolve("src/test/resources/en16931");
        return List.of(
                pool.submit(() -> transform(engine + "-examples", classpath, EXAMPLES,
                        ROOT.resolve(AccuracyExamples.STYLESHEET))),
                pool.submit(() -> transform(engine + "-regression", classpath, EXAMPLES,
                        RESOURCES.resolve("accuracy-regression.xsl"))),
                pool.submit(() -> transform(engine + "-invoice", classpath,
                        invoices.resolve("variants/vat-basis-1-too-low-ubl.xml"),
                        ROOT.resolve("src/assembly/examples/en16931/EN16931-UBL-validation.xslt"))),
                pool.submit(() -> transform(engine + "-joke", classpath,
                        RESOURCES.resolve("point-one-plus-point-two.xml"),
                        RESOURCES.resolve("point-one-plus-point-two.xsl"))));
    }

    private static Engine finish(List<Future<Run>> runs) throws Exception {
        return new Engine(runs.get(0).get(), runs.get(1).get(), runs.get(2).get(), runs.get(3).get());
    }

    private static Run transform(String name, String classpath, Path source, Path stylesheet) throws Exception {
        Path result = OUTPUT.resolve(name + ".out");
        Path log = OUTPUT.resolve(name + ".log");
        Files.deleteIfExists(result);
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", classpath,
                "net.sf.saxon.Transform", "-s:" + source, "-xsl:" + stylesheet, "-o:" + result));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(2, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            throw new IllegalStateException("Timeout: " + String.join(" ", command));
        }
        return new Run(process.exitValue(), Files.readString(log), result);
    }

    @TestFactory
    Stream<DynamicTest> stockSaxonIsWrongAndSvantonIsRight() throws Exception {
        assertEquals(0, stock.examples().exit(), stock.examples().log());
        assertEquals(0, svanton.examples().exit(), svanton.examples().log());
        Map<String, String> stockResults = AccuracyExamples.results(stock.examples().result());
        Map<String, String> svantonResults = AccuracyExamples.results(svanton.examples().result());
        return examples.stream().filter(example -> !example.cause().equals("same")).map(example -> {
            String correct = example.fork();
            String actual = stockResults.get(example.id());
            return DynamicTest.dynamicTest(example.id() + "  " + example.xpath() + "  =  " + correct
                    + "   (" + STOCK_NAME + ": " + actual + ")", () -> {
                assertEquals(correct, svantonResults.get(example.id()), "Svanton must be right");
                assertNotEquals(correct, actual, STOCK_NAME + " now gives the correct result for "
                        + example.id() + ": is this fork still needed for it?");
                assertEquals(example.stock(), actual, STOCK_NAME + " is wrong in a new way: update <stock>");
            });
        });
    }

    @Test
    void sameRegressionStylesheetFailsOnStockSaxonAndPassesOnSvanton() {
        long different = examples.stream().filter(example -> !example.cause().equals("same")).count();
        assertNotEquals(0, stock.regression().exit(), stock.regression().log());
        assertTrue(stock.regression().log().contains("REGRESSION TEST FAILED: " + different + " of "
                + examples.size()), stock.regression().log());
        assertEquals(0, svanton.regression().exit(), svanton.regression().log());
        assertTrue(svanton.regression().log().contains("REGRESSION TEST PASSED"), svanton.regression().log());
    }

    /** The official EU validator: the VAT taxable amount (BT-116) of the invoice is 1.00 EUR too low. */
    @Test
    void stockSaxonAcceptsAnIncorrectInvoiceAndSvantonRejectsIt() throws Exception {
        assertFalse(stock.invoice().text().contains("<svrl:failed-assert"),
                STOCK_NAME + " now rejects the incorrect invoice");
        String report = svanton.invoice().text();
        assertTrue(report.contains("<svrl:fired-rule"), "The validator must have run");
        assertTrue(report.contains("id=\"BR-S-08\""), "Svanton must report BR-S-08");
    }

    /** "What is 0.1 + 0.2?" in version="1.0", where even the literals are binary on stock Saxon. */
    @Test
    void stockSaxonTellsTheJavaScriptJokeAndSvantonDoesNot() throws Exception {
        assertEquals("literals: 0.30000000000000004, equal to 0.3: false\n"
                + "from XML: 0.30000000000000004, equal to 0.3: false\n", stock.joke().text());
        assertEquals("literals: 0.3, equal to 0.3: true\n"
                + "from XML: 0.3, equal to 0.3: true\n", svanton.joke().text());
    }
}
