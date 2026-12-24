package org.freeplane.core.ui.components.html;

import java.util.function.ToIntFunction;

import javax.swing.SizeRequirements;
import javax.swing.text.Element;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import javax.swing.text.html.ImageView;
import javax.swing.text.html.InlineView;
import javax.swing.text.html.ParagraphView;

import com.lightdev.app.shtm.SHTMLEditorKit;

@SuppressWarnings("serial")
public class SynchronousScaledEditorKit extends ScaledEditorKit {
    private static final ScaledEditorKit kit = new SynchronousScaledEditorKit(createViewFactory(0));
    private final ViewFactory factory;

    private SynchronousScaledEditorKit(ViewFactory factory) {
        this.factory = factory;
    }

    public static ScaledEditorKit createForTooltip(int availableWidth) {
        return new SynchronousScaledEditorKit(paragraphFactory(element -> TooltipHtml.wrappingWidth(element, availableWidth)));
    }

    public static ScaledEditorKit create() {
        return kit;
    }

    @Override
    public ViewFactory getViewFactory() {
        return factory;
    }

    static ViewFactory createViewFactory(int wrappingWidth) {
        return paragraphFactory(element -> wrappingWidth);
    }

    private static ViewFactory paragraphFactory(ToIntFunction<Element> widthForParagraph) {
        return new SHTMLEditorKit.SHTMLFactory() {
            @Override
            public View create(Element elem) {
                View view = super.create(elem);
                if (view instanceof InlineView && !"br".equals(elem.getName()))
                    return breakableText(elem);
                if (view instanceof ParagraphView && !isInTableCell(elem)) {
                    int width = widthForParagraph.applyAsInt(elem);
                    return width > 0 ? new WrappingParagraphView(elem, width) : defaultParagraph(elem);
                }
                if (view instanceof ImageView)
                    ((ImageView) view).setLoadsSynchronously(true);
                return view;
            }
        };
    }

    private static boolean isInTableCell(Element elem) {
        Element parent = elem.getParentElement();
        return parent != null && ("td".equals(parent.getName()) || "th".equals(parent.getName()));
    }

    private static ParagraphView defaultParagraph(Element elem) {
        return new ParagraphView(elem) {
            @Override
            protected SizeRequirements calculateMinorAxisRequirements(int axis, SizeRequirements r) {
                if (r == null)
                    r = new SizeRequirements();
                r.minimum = (int) layoutPool.getMinimumSpan(axis);
                r.preferred = Math.max(r.minimum, (int) layoutPool.getPreferredSpan(axis));
                r.maximum = Integer.MAX_VALUE;
                r.alignment = 0.5f;
                return r;
            }
        };
    }

    private static InlineView breakableText(Element elem) {
        return new InlineView(elem) {
            @Override
            public View breakView(int axis, int p0, float pos, float len) {
                View fragment = super.breakView(axis, p0, pos, len);
                if (this != fragment || axis != View.X_AXIS)
                    return fragment;
                checkPainter();
                int p1 = getGlyphPainter().getBoundedPosition(this, p0, pos, len);
                if (p0 == getStartOffset() && p1 == getEndOffset())
                    return this;
                return createFragment(p0, p1);
            }
        };
    }
}
