package org.freeplane.core.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.Test;

public class TextUtilsTest {

    @Test
    public void formatsJapaneseForbiddenNetworkConnectAction() throws IOException {
        String key = "plugins/ScriptEditor.FORBIDDEN_ACTION";
        Properties labels = new Properties();
        try (InputStream japanese = getClass().getResourceAsStream("/translations/Resources_ja.properties")) {
            assertThat(japanese).isNotNull();
            labels.load(japanese);
        }
        assertThat(labels.getProperty(key)).isNotNull();

        ResourceBundles bundles = mock(ResourceBundles.class);
        when(bundles.getResourceString(key)).thenReturn(labels.getProperty(key));
        ResourceController resources = mock(ResourceController.class);
        when(resources.getResources()).thenReturn(bundles);
        Controller controller = mock(Controller.class);
        when(controller.getResourceController()).thenReturn(resources);

        Controller previousController = Controller.getCurrentController();
        try {
            Controller.setCurrentController(controller);
            String message = TextUtils.format(key, 1, 1, "example.com");
            assertThat(message).contains("\u7981\u6B62\u3055\u308C\u3066\u3044\u307E\u3059",
                    "Network", "Connect", "example.com");
        }
        finally {
            Controller.setCurrentController(previousController);
        }
    }
}
