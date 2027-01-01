package org.freeplane.features.map.mindmapmode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.ComboProperty;
import org.freeplane.core.resources.components.IPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.filter.FilterController;

class ProtectionFilterPropertyCreator implements IPropertyControlCreator {
    private static final String NO_FILTER = "";

    @Override
    public IPropertyControl createControl() {
        return createControl(FilterController.getCurrentFilterController().getNamedConditions().keySet(),
            ResourceController.getResourceController().getProperty(getPropertyName()),
            TextUtils.getText("protection_filter_none"));
    }

    ComboProperty createControl(Collection<String> filterNames, String selectedFilterName, String noFilterText) {
        final List<String> values = new ArrayList<>();
        values.add(NO_FILTER);
        values.addAll(filterNames);
        if (! values.contains(selectedFilterName)) {
            values.add(selectedFilterName);
        }
        final List<String> displayedItems = new ArrayList<>(values);
        displayedItems.set(0, noFilterText);
        return new ComboProperty(getPropertyName(), values, displayedItems);
    }

    @Override
    public String getPropertyName() {
        return NodeRemovalWarning.PROTECTION_FILTER_PROPERTY;
    }
}
