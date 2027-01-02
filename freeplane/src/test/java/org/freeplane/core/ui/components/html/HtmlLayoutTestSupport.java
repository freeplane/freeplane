package org.freeplane.core.ui.components.html;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.BadLocationException;
import javax.swing.text.Position;
import javax.swing.text.View;

import org.junit.rules.TemporaryFolder;

public class HtmlLayoutTestSupport {
    public static final String TEXT = "First words on a line followed by several more words to wrap "
            + "and another sentence that fills the following lines.";
    public static final String TABLE = "<table><tr><td>First</td><td bgcolor='#00ff00'>"
            + "LastColumnWithoutAnyBreaksLastColumnWithoutAnyBreaksLastColumnWithoutAnyBreaks</td></tr></table>";

    public static String image(TemporaryFolder folder, int width, int height) throws IOException {
        File file = folder.newFile();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.MAGENTA);
        g.fillRect(0, 0, width, height);
        g.dispose();
        ImageIO.write(image, "png", file);
        return "<img src='" + file.toURI() + "'>";
    }

    public static BufferedImage paint(Component component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setClip(0, 0, image.getWidth(), image.getHeight());
            component.paint(g);
        }
        finally {
            g.dispose();
        }
        return image;
    }

    public static Rectangle bounds(BufferedImage image, Color color) {
        Rectangle bounds = new Rectangle(0, 0, -1, -1);
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if (image.getRGB(x, y) == color.getRGB())
                    bounds.add(x, y);
        if (bounds.width >= 0) {
            bounds.width++;
            bounds.height++;
        }
        return bounds;
    }

    public static ScaledHTML.Renderer renderer(JLabel label) {
        return (ScaledHTML.Renderer) label.getClientProperty(BasicHTML.propertyKey);
    }

    public static List<Integer> lineStarts(JLabel label, String text) {
        ScaledHTML.Renderer view = renderer(label);
        try {
            int start = view.getDocument().getText(0, view.getDocument().getLength()).indexOf(text);
            if (start < 0)
                throw new AssertionError("Missing text: " + text);
            Rectangle allocation = new Rectangle(view.getWidth(), (int) view.getPreferredSpan(View.Y_AXIS));
            List<Integer> starts = new ArrayList<>();
            int previousY = -1;
            for (int i = 0; i < text.length(); i++) {
                int y = view.modelToView(start + i, allocation, Position.Bias.Forward).getBounds().y;
                if (previousY != y)
                    starts.add(i);
                previousY = y;
            }
            return starts;
        }
        catch (BadLocationException e) {
            throw new AssertionError(e);
        }
    }
}
