package org.freeplane.features.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import javax.swing.DefaultComboBoxModel;

import org.freeplane.features.filter.condition.ASelectableCondition;
import org.junit.Test;

public class FilterControllerNamedConditionsTest {
    private final DefaultComboBoxModel<ASelectableCondition> conditions = new DefaultComboBoxModel<>();

    @Test
    public void skipsUnnamedConditions() {
        addCondition(null);
        final ASelectableCondition second = addCondition("second");
        addCondition(null);
        final ASelectableCondition first = addCondition("first");

        assertThat(filterController().getNamedConditions().values()).containsExactly(second, first);
    }

    @Test
    public void returnsFirstOfEqualNames() {
        final ASelectableCondition first = addCondition("name");
        addCondition("name");

        assertThat(filterController().getNamedConditions().values()).containsExactly(first);
    }

    private ASelectableCondition addCondition(String name) {
        final ASelectableCondition condition = mock(ASelectableCondition.class, CALLS_REAL_METHODS);
        condition.setUserName(name);
        conditions.addElement(condition);
        return condition;
    }

    private FilterController filterController() {
        final FilterController filterController = mock(FilterController.class, CALLS_REAL_METHODS);
        doReturn(conditions).when(filterController).getFilterConditions();
        return filterController;
    }
}
