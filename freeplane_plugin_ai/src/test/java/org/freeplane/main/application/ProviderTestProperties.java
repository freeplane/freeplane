package org.freeplane.main.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.plugin.ai.model.AIModelListPreferenceMigration;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.junit.rules.TemporaryFolder;

public class ProviderTestProperties extends TemporaryFolder {
    public ApplicationResourceController resources;
    public AIProviderConfiguration configuration;
    public ModeController mode;
    public Path directory;
    private Controller previous;
    private ApplicationPropertyStore store;

    @Override
    protected void before() throws Throwable {
        super.before();
        previous = Controller.getCurrentController();
        open(getRoot().toPath());
    }

    @Override
    protected void after() {
        Controller.setCurrentController(previous);
        super.after();
    }

    public void open(Path root) throws IOException {
        directory = root;
        Properties defaults = new Properties();
        try (InputStream input = getClass().getResourceAsStream("/org/freeplane/plugin/ai/defaults.properties")) {
            defaults.load(input);
        }
        defaults.setProperty(ResourceBundles.RESOURCE_LANGUAGE, "en");
        defaults.setProperty("display_scale", "110");
        store = new ApplicationPropertyStore(defaults, root.resolve("auto.properties").toFile(),
            root.resolve("secrets.properties").toFile());
        java.net.URL iconFont = Path.of("../freeplane/src/editor/resources/fonts/icons.ttf").toUri().toURL();
        resources = new ApplicationResourceController(store) {
            @Override public java.net.URL getResource(String path) {
                return "/fonts/icons.ttf".equals(path) ? iconFont : super.getResource(path);
            }

            @Override public javax.swing.Icon getIcon(String key) {
                return null;
            }

            @Override public javax.swing.Icon getImageIcon(String key) {
                return null;
            }

            @Override public String getFreeplaneUserDirectory() {
                return root.toString();
            }
        };
        Controller controller = mock(Controller.class);
        mode = mock(ModeController.class);
        when(controller.getResourceController()).thenReturn(resources);
        when(controller.getModeController()).thenReturn(mode);
        Controller.setCurrentController(controller);
        resources.persistPropertyInSecretsFile("ai_mcp_token");
        configuration = new AIProviderConfiguration(resources);
    }

    public void migrate() {
        AIModelListPreferenceMigration.migrate(resources);
        configuration.migrate();
    }

    public void save() {
        store.saveProperties("test");
    }

    public void restart() throws IOException {
        open(directory);
        migrate();
    }

    public Properties read(String file) throws IOException {
        Properties data = new Properties();
        try (InputStream input = Files.newInputStream(directory.resolve(file))) {
            data.load(input);
        }
        return data;
    }

    public UUID add(String provider, String name, String address, String key, String models) {
        UUID id = UUID.randomUUID();
        configuration.register(id);
        String prefix = AIProviderConfiguration.prefix(id);
        resources.setProperty(prefix + "provider", provider);
        resources.setProperty(prefix + "name", name);
        resources.setProperty(prefix + "service_address", address);
        resources.setProperty(prefix + "models", models);
        if (key != null)
            resources.setProperty(prefix + "key", key);
        String list = resources.getProperty(AIProviderConfiguration.IDS, "");
        resources.setProperty(AIProviderConfiguration.IDS, list.isEmpty() ? id.toString() : list + "," + id);
        return id;
    }

    public void delete(UUID id) {
        String list = resources.getProperty(AIProviderConfiguration.IDS);
        resources.setProperty(AIProviderConfiguration.IDS, AIProviderConfiguration.ids(list).stream()
            .filter(other -> !other.equals(id)).map(UUID::toString).collect(java.util.stream.Collectors.joining(",")));
        for (String suffix : java.util.List.of("provider", "name", "service_address", "models", "models_address", "key"))
            resources.removeUserProperty(AIProviderConfiguration.prefix(id) + suffix);
    }
}
