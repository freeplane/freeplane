package org.freeplane.features.styles.mindmapmode.stylespane;

import java.util.function.ToDoubleFunction;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.ui.components.UITools;

class StyleRowMetrics {
    final UIScaler scaler;
    final int rowInset;
    final int edgeWidth;
    final int padding;
    final int menuSize;
    final int assignAndRemoveIconSize;
    final int gap;
    final int rowVerticalPadding;
    private final ToDoubleFunction<Quantity<LengthUnit>> toPixels;

    StyleRowMetrics() {
        this(UITools.DEFAULT_SCALER, Quantity::toBaseUnits);
    }

    StyleRowMetrics(UIScaler scaler) {
        this(scaler, width -> width.unit == LengthUnit.px ? width.value
                : scaler.scale((float) width.in(LengthUnit.pt).value));
    }

    private StyleRowMetrics(UIScaler scaler, ToDoubleFunction<Quantity<LengthUnit>> toPixels) {
        this.scaler = scaler;
        this.toPixels = toPixels;
        rowInset = scaler.scale(8);
        edgeWidth = scaler.scale(20);
        padding = scaler.scale(4);
        menuSize = scaler.scale(18);
        assignAndRemoveIconSize = scaler.scale(17);
        gap = scaler.scale(6);
        rowVerticalPadding = scaler.scale(12);
    }

    float pixels(Quantity<LengthUnit> width) {
        return (float) toPixels.applyAsDouble(width);
    }
}
