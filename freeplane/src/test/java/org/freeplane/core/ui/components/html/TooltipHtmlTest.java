package org.freeplane.core.ui.components.html;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;

import javax.swing.text.html.HTMLDocument;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.junit.Test;

public class TooltipHtmlTest {
    @Test
    public void writesTheLargestZoomedWidthWithoutFixingTheDivSize() {
        Quantity<LengthUnit> larger = new Quantity<>(2, LengthUnit.cm);
        Quantity<LengthUnit> smaller = new Quantity<>(1, LengthUnit.px);
        int expected = (int) (1.5 * larger.toBaseUnits() + 0.5);

        String div = TooltipHtml.openDiv("color:red;", 1.5f, smaller, larger);
        assertThat(div).isEqualTo("<div style=\"color:red;\" data-wrap-width=\"" + expected + "\">");
        assertThat(TooltipHtml.openDiv("color:red;", 1.5f, larger, null, smaller)).isEqualTo(div);
        assertThat(TooltipHtml.openDiv("", 1.5f, smaller)).contains("data-wrap-width=\"2\"");
    }

    @Test
    public void omitsMissingWidths() {
        assertThat(TooltipHtml.openDiv("", 1, null, new Quantity<>(0, LengthUnit.px)))
                .doesNotContain("width");
    }

    @Test
    public void limitsParagraphsToTheNearestWidthAndTheViewport() throws Exception {
        ScaledEditorKit kit = SynchronousScaledEditorKit.createForTooltip(400);
        HTMLDocument doc = (HTMLDocument) kit.createDefaultDocument();
        String html = "<html><body><div data-wrap-width='200'>outer"
                + "<div data-wrap-width='120'><p>inner</p></div></div><p>sibling</p>"
                + "<div data-wrap-width='bad'>invalid</div><div data-wrap-width='0'>zero</div>"
                + "<div data-wrap-width='-1'>negative</div><div data-wrap-width='9999999999'>overflow</div></body></html>";
        kit.read(new StringReader(html), doc, 0);
        String text = doc.getText(0, doc.getLength());

        assertThat(TooltipHtml.wrappingWidth(doc.getParagraphElement(text.indexOf("outer")), 400)).isEqualTo(200);
        assertThat(TooltipHtml.wrappingWidth(doc.getParagraphElement(text.indexOf("inner")), 400)).isEqualTo(120);
        assertThat(TooltipHtml.wrappingWidth(doc.getParagraphElement(text.indexOf("inner")), 100)).isEqualTo(100);
        for (String word : new String[] {"sibling", "invalid", "zero", "negative", "overflow"}) {
            assertThat(text).contains(word);
            assertThat(TooltipHtml.wrappingWidth(doc.getParagraphElement(text.indexOf(word)), 400)).as(word).isEqualTo(400);
        }
    }
}
