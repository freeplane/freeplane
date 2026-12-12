package org.freeplane.plugin.ai.model;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.rules.ExternalResource;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ProviderTestAccounts extends ExternalResource {
    private static final String MIGRATION_ID = "c1ff3d77-2b12-4361-956f-c61c5326917d";
    private Controller previous;

    public static UUID accountId(String provider) {
        return UUID.nameUUIDFromBytes((MIGRATION_ID + ":" + provider).getBytes(StandardCharsets.UTF_8));
    }

    public static AIModelCatalog localCatalog(AIProviderConfiguration configuration) {
        OpenRouterModelMetadataCatalog metadata = mock(OpenRouterModelMetadataCatalog.class);
        when(metadata.find("google/same")).thenReturn(OpenAIModelItem.create("google/same",
            java.util.List.of("tools"), java.util.List.of("text"), null, null));
        return new AIModelCatalog(configuration, new AIModelCatalogState(), new OpenAICompatibleModelDiscovery(), metadata);
    }

    @Override
    protected void before() {
        previous = Controller.getCurrentController();
        ResourceController resources = mock(ResourceController.class);
        when(resources.getProperty("ai_provider_migration_id")).thenReturn(MIGRATION_ID);
        Controller controller = mock(Controller.class);
        when(controller.getResourceController()).thenReturn(resources);
        Controller.setCurrentController(controller);
    }

    @Override
    protected void after() {
        Controller.setCurrentController(previous);
    }
}
