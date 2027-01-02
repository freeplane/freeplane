package org.freeplane.core.ui.components.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Collections;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.View;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class WrappingParagraphViewTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void wrapsTextWithoutShrinkingAnImage() throws Exception {
        String image = image(folder, 512, 64);
        SwingUtilities.invokeAndWait(() -> {
            for (String alignment : new String[] {"left", "center", "right"}) {
                String paragraph = "<p align='" + alignment + "'>" + TEXT;
                JLabel reference = layout(paragraph + "</p>", 180);
                BufferedImage text = paintHtml(reference);
                for (String content : new String[] {
                        paragraph + "</p><p>" + image + "</p>",
                        paragraph + "<br>" + image + "</p>",
                        "<div><div align='" + alignment + "'>" + TEXT + "</div>" + image + "</div>"}) {
                    JLabel label = layout(content, 180);
                    BufferedImage result = paintHtml(label);
                    assertThat(lineStarts(label, TEXT)).isEqualTo(lineStarts(reference, TEXT));
                    assertThat(bounds(result, Color.MAGENTA)).isEqualTo(new Rectangle(0, text.getHeight(), 512, 64));
                    assertThat(result.getRGB(0, 0, 180, text.getHeight(), null, 0, 180))
                            .isEqualTo(text.getRGB(0, 0, 180, text.getHeight(), null, 0, 180));
                    assertThat(bounds(result, Color.BLACK).getMaxX()).isLessThanOrEqualTo(180);
                }
            }
        });
    }

    @Test
    public void breaksLongWordsWithoutWideningTheParagraph() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String word = String.join("", Collections.nCopies(10, "abcdefgh"));
            for (String content : new String[] {TEXT, word}) {
                JLabel label = layout(content, 140);
                assertThat(renderer(label).getMinimumSpan(View.X_AXIS)).isZero();
                assertThat(renderer(label).getPreferredWidth()).isEqualTo(140);
                assertThat(lineStarts(label, content).size()).isGreaterThan(2);
                assertThat(bounds(paintHtml(label), Color.BLACK).getMaxX()).isBetween(80d, 140d);
            }
            assertThat(renderer(layout("short", 140)).getPreferredWidth()).isBetween(1f, 139f);
            String inset = "<p style='margin-left:12px; margin-right:12px'>" + TEXT + "</p>";
            JLabel indented = layout(inset, 140);
            assertThat(renderer(indented).getPreferredWidth()).isEqualTo(140);
            Rectangle text = bounds(paintHtml(indented), Color.BLACK);
            assertThat(text.x).isPositive();
            assertThat(text.getMaxX()).isLessThanOrEqualTo(140d - text.x + 2);
            assertThat(lineStarts(layout(inset + TABLE, 140), TEXT)).isEqualTo(lineStarts(indented, TEXT));
        });
    }

    @Test
    public void keepsTableCellsAndWrapsTheFollowingText() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel text = layout(TEXT, 180);
            JLabel wide = layout(TABLE + TEXT, 180);
            BufferedImage result = paintHtml(wide);
            assertThat(renderer(wide).getMinimumSpan(View.X_AXIS)).isGreaterThan(180);
            assertThat(lineStarts(wide, TEXT)).isEqualTo(lineStarts(text, TEXT));
            Rectangle last = bounds(result, Color.GREEN);
            assertThat(last.x).isGreaterThan(0);
            assertThat(last.getMaxX()).isBetween(result.getWidth() - 6d, (double) result.getWidth());
            assertThat(bounds(result.getSubimage(0, last.y, last.x, last.height), Color.BLACK).width).isPositive();
            String fitting = "<table><tr><td><p>short words</p></td></tr></table>";
            assertThat(renderer(layout(fitting, 180)).getPreferredWidth()).isLessThan(180);
            String table = "<table><tr><td><p>" + TEXT + "</p></td></tr></table>";
            assertThat(renderer(layout(table, 180)).getMinimumSpan(View.X_AXIS))
                    .isPositive().isEqualTo(renderer(defaultLabel(table)).getMinimumSpan(View.X_AXIS));
        });
    }

    @Test
    public void keepsTheDefaultEditorKitIndependentOfNodeWidths() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel original = defaultLabel(TEXT);
            float preferred = renderer(original).getPreferredWidth();
            float minimum = renderer(original).getMinimumSpan(View.X_AXIS);
            JLabel narrow = layout(TEXT, 120);
            View root = renderer(narrow).getView(0);
            JLabel wide = layout(TEXT, 240);
            renderer(narrow).setWrappingWidth(120);
            assertThat(renderer(narrow).getView(0)).isSameAs(root);
            assertThat(lineStarts(narrow, TEXT).size()).isGreaterThan(lineStarts(wide, TEXT).size());
            renderer(narrow).setWrappingWidth(240);
            assertThat(root.getParent()).isNull();
            assertThat(renderer(narrow).getDocument()).isSameAs(root.getDocument());
            assertThat(lineStarts(narrow, TEXT)).isEqualTo(lineStarts(wide, TEXT));
            for (JLabel label : new JLabel[] {original, defaultLabel(TEXT)}) {
                assertThat(renderer(label).getPreferredWidth()).isEqualTo(preferred).isGreaterThan(240);
                assertThat(renderer(label).getMinimumSpan(View.X_AXIS)).isEqualTo(minimum);
            }
        });
    }

    private JLabel defaultLabel(String content) {
        JLabel label = new JLabel();
        label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        label.setForeground(Color.BLACK);
        ScaledHTML.updateRenderer(label, "<html>" + content + "</html>");
        return label;
    }

    private JLabel layout(String content, int width) {
        JLabel label = defaultLabel(content);
        renderer(label).setWrappingWidth(width);
        renderer(label).resetWidth();
        return label;
    }

    private BufferedImage paintHtml(JLabel label) {
        ScaledHTML.Renderer view = renderer(label);
        Rectangle allocation = new Rectangle(view.getWidth(), (int) view.getPreferredSpan(View.Y_AXIS));
        BufferedImage image = new BufferedImage(allocation.width, allocation.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setClip(allocation);
        view.paint(g, allocation);
        g.dispose();
        return image;
    }
}
