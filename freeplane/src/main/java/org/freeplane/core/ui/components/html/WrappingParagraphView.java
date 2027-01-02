package org.freeplane.core.ui.components.html;

import javax.swing.SizeRequirements;
import javax.swing.text.Element;
import javax.swing.text.View;
import javax.swing.text.html.InlineView;
import javax.swing.text.html.ParagraphView;

class WrappingParagraphView extends ParagraphView {
    private final int wrappingWidth;

    WrappingParagraphView(Element element, int wrappingWidth) {
        super(element);
        this.wrappingWidth = wrappingWidth;
    }

    @Override
    protected SizeRequirements calculateMinorAxisRequirements(int axis, SizeRequirements requirements) {
        if (axis != X_AXIS)
            return super.calculateMinorAxisRequirements(axis, requirements);
        if (requirements == null)
            requirements = new SizeRequirements();
        int minimum = 0;
        for (int i = 0; i < layoutPool.getViewCount(); i++) {
            View child = layoutPool.getView(i);
            if (!(child instanceof InlineView))
                minimum = Math.max(minimum, (int) Math.ceil(child.getMinimumSpan(X_AXIS)));
        }
        int preferred = (int) layoutPool.getPreferredSpan(X_AXIS);
        requirements.minimum = minimum;
        requirements.preferred = Math.max(minimum, Math.min(preferred, rowWidth()));
        requirements.maximum = Integer.MAX_VALUE;
        requirements.alignment = 0.5f;
        return requirements;
    }

    private int rowWidth() {
        return wrappingWidth == Integer.MAX_VALUE ? wrappingWidth
                : Math.max(1, wrappingWidth - getLeftInset() - getRightInset());
    }

    @Override
    protected void layout(int width, int height) {
        super.layout(Math.min(width, rowWidth()), height);
    }
}
