package com.project.docxtext;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;

import static org.assertj.core.api.Assertions.assertThat;

class OmmlToTextTest {

    private static String convert(String body) throws Exception {
        String xml = "<m:oMath xmlns:m=\"http://schemas.openxmlformats.org/officeDocument/2006/math\">"
                + body + "</m:oMath>";
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        return OmmlToText.convert(doc.getDocumentElement());
    }

    private static String r(String text) {
        return "<m:r><m:t>" + text + "</m:t></m:r>";
    }

    @Test
    void powerKeepsExponentThatPlainTextLoses() throws Exception {
        // (x−2)²+6: при простом извлечении текста получается «x-22+6».
        String body = "<m:sSup><m:e><m:d><m:e>" + r("x-2") + "</m:e></m:d></m:e><m:sup>" + r("2") + "</m:sup></m:sSup>"
                + r("+6");
        assertThat(convert(body)).isEqualTo("(x-2)^2+6");
    }

    @Test
    void fractionWrapsComplexPartsInParentheses() throws Exception {
        String body = "<m:f><m:num>" + r("b-a") + "</m:num><m:den>" + r("10") + "</m:den></m:f>";
        assertThat(convert(body)).isEqualTo("(b-a)/10");
    }

    @Test
    void piecewiseFunctionBecomesRowsWithoutAlignmentMarks() throws Exception {
        String body = r("y=") + "<m:d><m:dPr><m:begChr m:val=\"{\"/><m:endChr m:val=\"\"/></m:dPr><m:e><m:eqArr>"
                + "<m:e>" + r("x&amp; при x&lt;1") + "</m:e>"
                + "<m:e>" + r("1&amp; при x≥1") + "</m:e>"
                + "</m:eqArr></m:e></m:d>";
        assertThat(convert(body)).isEqualTo("y={x при x<1; 1 при x≥1");
    }

    @Test
    void radicalAndSumAndFunction() throws Exception {
        assertThat(convert("<m:rad><m:deg/><m:e>" + r("x+1") + "</m:e></m:rad>")).isEqualTo("√(x+1)");
        assertThat(convert("<m:nary><m:naryPr><m:chr m:val=\"∑\"/></m:naryPr><m:sub>" + r("n=0")
                + "</m:sub><m:sup>" + r("∞") + "</m:sup><m:e>" + r("a") + "</m:e></m:nary>"))
                .isEqualTo("∑_(n=0)^∞ a");
        assertThat(convert("<m:func><m:fName>" + r("sin") + "</m:fName><m:e>" + r("x") + "</m:e></m:func>"))
                .isEqualTo("sin(x)");
    }

    @Test
    void propertiesDoNotLeakIntoText() throws Exception {
        String body = "<m:f><m:fPr><m:ctrlPr/></m:fPr><m:num>" + r("1") + "</m:num><m:den>" + r("2") + "</m:den></m:f>";
        assertThat(convert(body)).isEqualTo("1/2");
    }
}
