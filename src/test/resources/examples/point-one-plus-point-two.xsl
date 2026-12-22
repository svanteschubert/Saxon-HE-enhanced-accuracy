<?xml version="1.0" encoding="UTF-8"?>
<!--
  "What is 0.1 + 0.2?" for every XSLT processor, from XSLT 1.0 on. Input: point-one-plus-point-two.xml

  In version="1.0" even the literals are binary xs:double, exactly as in JavaScript.
  With version="3.0" the literals are xs:decimal, but the numbers from the XML stay binary.
-->
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
  <xsl:output method="text"/>
  <xsl:template match="/v">
    <xsl:text>literals: </xsl:text>
    <xsl:value-of select="0.1 + 0.2"/>
    <xsl:text>, equal to 0.3: </xsl:text>
    <xsl:value-of select="0.1 + 0.2 = 0.3"/>
    <xsl:text>&#10;from XML: </xsl:text>
    <xsl:value-of select="@a + @b"/>
    <xsl:text>, equal to 0.3: </xsl:text>
    <xsl:value-of select="@a + @b = 0.3"/>
    <xsl:text>&#10;</xsl:text>
  </xsl:template>
</xsl:stylesheet>
