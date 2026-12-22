<?xml version="1.0" encoding="UTF-8"?>
<!--
  Regression test for any XSLT 3.0 processor that supports xsl:evaluate. It calculates every
  example of accuracy-examples.xml, compares the result with the correct value (<fork>), prints
  PASS or FAIL for each, and ends with an error (Saxon: exit code 2) if any result is wrong.

    java -jar <engine>.jar -s:accuracy-examples.xml -xsl:accuracy-regression.xsl

  Stock Saxon-HE fails, Svanton passes. StockSaxonRegressionIT (mvn verify) checks both.
-->
<xsl:stylesheet version="3.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:xs="http://www.w3.org/2001/XMLSchema" exclude-result-prefixes="xs"
                expand-text="yes">
  <xsl:import href="accuracy-examples.xsl"/>
  <xsl:output method="text"/>

  <xsl:template match="/">
    <xsl:variable name="calculated">
      <xsl:apply-templates select="examples"/>
    </xsl:variable>
    <xsl:variable name="examples" select="examples/example"/>
    <xsl:variable name="wrong" as="xs:string*">
      <xsl:for-each select="$examples">
        <xsl:variable name="actual" select="string($calculated/results/result[@id = current()/@id]/@actual)"/>
        <xsl:variable name="correct" select="$actual eq string(fork)"/>
        <xsl:message>{if ($correct) then 'PASS' else 'FAIL'} {@id}  {xpath}  =  {$actual}{
          if ($correct) then '' else '   (correct: ' || fork || ')'}</xsl:message>
        <xsl:if test="not($correct)">
          <xsl:sequence select="string(@id)"/>
        </xsl:if>
      </xsl:for-each>
    </xsl:variable>
    <xsl:if test="exists($wrong)">
      <xsl:message terminate="yes">REGRESSION TEST FAILED: {count($wrong)} of {count($examples)} calculations are wrong.</xsl:message>
    </xsl:if>
    <xsl:message>REGRESSION TEST PASSED: all {count($examples)} calculations are correct.</xsl:message>
  </xsl:template>
</xsl:stylesheet>
