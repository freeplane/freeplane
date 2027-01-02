package org.freeplane.core.io.xml;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringWriter;

import org.freeplane.n3.nanoxml.XMLElement;
import org.junit.Test;

public class XMLWriterTest {
    @Test
    public void encodesReservedCharactersBetweenPlainText() throws Exception {
        assertThat(writeAttribute("1 < 2 & 'b' > \"c\"", false))
                .isEqualTo("<node TEXT=\"1 &lt; 2 &amp; &apos;b&apos; &gt; &quot;c&quot;\"/>");
    }

    @Test
    public void encodesControlCharactersInAttributes() throws Exception {
        assertThat(writeAttribute("a\n\tb", false)).isEqualTo("<node TEXT=\"a&#xa;&#x9;b\"/>");
    }

    @Test
    public void keepsLineFeedsInContent() throws Exception {
        XMLElement element = new XMLElement("text");
        element.setContent("a\nb");

        assertThat(write(element, false)).isEqualTo("<text>a\nb</text>");
    }

    @Test
    public void encodesNonAsciiCharactersOnlyInRestrictedCharset() throws Exception {
        assertThat(writeAttribute("a\u00e4\u4e2d", true)).isEqualTo("<node TEXT=\"a&#xe4;&#x4e2d;\"/>");
        assertThat(writeAttribute("a\u00e4\u4e2d", false)).isEqualTo("<node TEXT=\"a\u00e4\u4e2d\"/>");
    }

    private String writeAttribute(String value, boolean restrictedCharset) throws IOException {
        XMLElement element = new XMLElement("node");
        element.setAttribute("TEXT", value);
        return write(element, restrictedCharset);
    }

    private String write(XMLElement element, boolean restrictedCharset) throws IOException {
        StringWriter output = new StringWriter();
        XMLWriter uut = new XMLWriter(output, restrictedCharset);
        uut.write(element);
        uut.flush();
        return output.toString();
    }
}
