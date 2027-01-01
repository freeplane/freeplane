package org.freeplane.features.map.mindmapmode;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

import javax.swing.JComboBox;

import org.freeplane.core.resources.components.ComboProperty;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ProtectionFilterPropertyCreatorTest {
    private Controller previousController;

    @Before
    public void setUp() {
        previousController = Controller.getCurrentController();
        Controller.setCurrentController(mock(Controller.class, RETURNS_DEEP_STUBS));
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void listsNoFilterAndNamedFilters() {
        final ComboProperty control = createControl("");

        assertThat(control.getPossibleValues()).containsExactly("", "Birthdays", "Archive");
        assertThat(((JComboBox<?>) control.getValueComponent()).getItemAt(0)).isEqualTo("No filter");
    }

    @Test
    public void keepsMissingFilterSelected() {
        final ComboProperty control = createControl("Renamed");

        control.setValue("Renamed");

        assertThat(control.getValue()).isEqualTo("Renamed");
    }

    private ComboProperty createControl(String selectedFilterName) {
        return new ProtectionFilterPropertyCreator()
            .createControl(asList("Birthdays", "Archive"), selectedFilterName, "No filter");
    }
}
