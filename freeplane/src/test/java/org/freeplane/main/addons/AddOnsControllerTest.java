package org.freeplane.main.addons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.Locale;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.main.addons.AddOnProperties.AddOnType;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

public class AddOnsControllerTest {
    @Rule
    public TemporaryFolder userDirectory = new TemporaryFolder();

    private Locale defaultLocale;

    @Before
    public void useTurkishLocale() {
        defaultLocale = Locale.getDefault();
        Locale.setDefault(new Locale("tr"));
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    public void savesScriptAddOnToFileFoundOnNextStartInTurkishLocale() throws Exception {
        ResourceController resourceController = mock(ResourceController.class);
        when(resourceController.getProperty(anyString(), any())).thenReturn("");
        when(resourceController.getFreeplaneUserDirectory()).thenReturn(userDirectory.getRoot().getPath());
        AddOnProperties addOn = mock(AddOnProperties.class);
        when(addOn.getName()).thenReturn("example");
        when(addOn.getAddOnType()).thenReturn(AddOnType.SCRIPT);
        when(addOn.toXmlString()).thenReturn("<addon/>");

        try (MockedStatic<ResourceController> resources = mockStatic(ResourceController.class)) {
            resources.when(ResourceController::getResourceController).thenReturn(resourceController);
            AddOnsController.getController().save(addOn);
        }

        assertThat(new File(userDirectory.getRoot(), "addons").list()).containsExactly("example.script.xml");
    }
}
