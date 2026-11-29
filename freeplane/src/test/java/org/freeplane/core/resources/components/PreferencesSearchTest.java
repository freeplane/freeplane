package org.freeplane.core.resources.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assume.assumeFalse;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;

import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.IUserInputListenerFactory;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.features.commandsearch.CommandSearchAction;
import org.freeplane.features.commandsearch.CommandSearchDialog;
import org.freeplane.features.commandsearch.PreferencesItem;
import org.freeplane.features.commandsearch.SearchItem;
import org.freeplane.features.icon.IconController;
import org.freeplane.features.map.MapController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.ui.IMapViewManager;
import org.freeplane.features.ui.ViewController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

public class PreferencesSearchTest {
    private static final String CLOSE_AFTER_EXECUTE = "cmdsearch_close_after_execute";
    private static final String WHOLE_WORDS = "cmdsearch_whole_words";
    private static final String MENUS_SCOPE = "cmdsearch_scope_MENUS";
    private static final String PREFERENCES_SCOPE = "cmdsearch_scope_PREFERENCES";
    private static final String ICONS_SCOPE = "cmdsearch_scope_ICONS";
    private static final String WINDOW_CONFIGURATION = "cmdsearch_window_configuration";
    private static final String WHOLE_WORDS_LABEL = "Search whole words only";
    private static final String SEARCH_PREFERENCES = "search preferences";

    private final Map<String, String> userProperties = new HashMap<>();
    private Controller previousController;
    private LookAndFeel previousLookAndFeel;
    private JFrame frame;
    private JDialog preferences;
    private BooleanProperty displaySearch;
    private BooleanProperty closeAfterExecute;
    private CommandSearchAction searchAction;
    private int itemLimit = 100;

    @Before
    public void openPreferences() throws Exception {
        assumeFalse("Preferences Search requires a display", GraphicsEnvironment.isHeadless());
        Properties labels = new Properties();
        try (InputStream english = getClass().getResourceAsStream("/translations/Resources_en.properties")) {
            labels.load(english);
        }
        labels.setProperty("OptionPanel.display_search", "Display search results");
        onEdt(() -> {
            previousLookAndFeel = UIManager.getLookAndFeel();
            previousController = Controller.getCurrentController();
            assertThat(FlatLightLaf.setup()).isTrue();
            ResourceController resources = createResources(labels);
            Controller controller = mock(Controller.class);
            when(controller.getResourceController()).thenReturn(resources);
            Controller.setCurrentController(controller);

            OptionPanelBuilder builder = new OptionPanelBuilder();
            builder.addTab("general");
            builder.addTab("cmdsearch");
            displaySearch = addBoolean(builder, "general", "display_search");
            closeAfterExecute = addBoolean(builder, "cmdsearch", CLOSE_AFTER_EXECUTE);
            builder.addBooleanProperty("cmdsearch", WHOLE_WORDS, IndexedTree.AS_CHILD);

            frame = new JFrame();
            frame.setSize(640, 480);
            installCommandSearch(controller, builder);
            frame.setVisible(true);

            preferences = new JDialog(frame, true);
            preferences.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            OptionPanel panel = new OptionPanel(preferences, (properties, removals) ->
                    PreferencesDialogLauncher.applyPreferenceChanges(resources, properties, removals));
            panel.buildPanel(builder.getRoot());
            panel.setProperties();
            preferences.pack();
            SwingUtilities.invokeLater(() -> preferences.setVisible(true));
        });
    }

    @After
    public void closeWindows() throws Exception {
        if (frame != null) {
            onEdt(frame::dispose);
        }
        if (previousLookAndFeel != null) {
            onEdt(() -> {
                Controller.setCurrentController(previousController);
                try {
                    UIManager.setLookAndFeel(previousLookAndFeel);
                } catch (UnsupportedLookAndFeelException failure) {
                    throw new AssertionError(failure);
                }
            });
        }
    }

    @Test
    public void searchPreferencesButtonKeepsItsPreferredSize() throws Exception {
        onEdt(() -> {
            JButton button = button(preferences, SEARCH_PREFERENCES);

            preferences.setSize(preferences.getWidth() + 200, preferences.getHeight());
            preferences.validate();

            assertThat(button.getSize()).isEqualTo(button.getPreferredSize());
            assertThat(button.getWidth()).isLessThan(preferences.getContentPane().getWidth());
        });
    }

    @Test
    public void searchPreferencesTitleMatchesButtonText() throws Exception {
        onEdt(() -> assertThat(openSearch().getTitle()).isEqualTo(SEARCH_PREFERENCES));
    }

    @Test
    public void searchFromPreferencesShowsOnlyPreferences() throws Exception {
        onEdt(() -> {
            userProperties.put(PREFERENCES_SCOPE, "false");
            userProperties.put(MENUS_SCOPE, "true");
            userProperties.put(ICONS_SCOPE, "true");

            CommandSearchDialog search = openSearch();
            input(search).setText("after execute");

            assertThat(results(search)).hasSize(1).allMatch(PreferencesItem.class::isInstance);
            assertThat(components(search, JCheckBox.class)).extracting(JCheckBox::getText)
                    .containsExactly(WHOLE_WORDS_LABEL);
            assertThat(openSearch()).isSameAs(search);
        });
    }

    @Test
    public void enterShowsPreferenceInSameDialogWithPendingEdits() throws Exception {
        onEdt(() -> {
            ((JCheckBox) displaySearch.getValueComponent()).doClick();
            CommandSearchDialog search = openSearch();
            input(search).setText("after execute");
            Border originalBorder = closeAfterExecute.getLabelComponent().getBorder();

            press(input(search), KeyEvent.VK_ENTER);

            assertThat(search.isDisplayable()).isFalse();
            assertThat(preferences.isShowing()).isTrue();
            assertThat(Arrays.stream(frame.getOwnedWindows()).filter(Window::isShowing))
                    .containsExactly(preferences);
            assertThat(tabs().getSelectedIndex()).isEqualTo(1);
            assertThat(closeAfterExecute.getLabelComponent().getBorder()).isNotSameAs(originalBorder);
            assertThat(displaySearch.getBooleanValue()).isTrue();
            assertThat(userProperties).doesNotContainKey("display_search");
        });
    }

    @Test
    public void doubleClickShowsPreferenceInSameDialog() throws Exception {
        onEdt(() -> {
            CommandSearchDialog search = openSearch();
            input(search).setText("after execute");
            Border originalBorder = closeAfterExecute.getLabelComponent().getBorder();
            JList<?> results = resultList(search);
            Rectangle cell = results.getCellBounds(0, 0);

            results.dispatchEvent(new MouseEvent(results, MouseEvent.MOUSE_CLICKED, 0, 0,
                    cell.x + 1, cell.y + 1, 2, false, MouseEvent.BUTTON1));

            assertThat(search.isDisplayable()).isFalse();
            assertThat(preferences.isShowing()).isTrue();
            assertThat(tabs().getSelectedIndex()).isEqualTo(1);
            assertThat(closeAfterExecute.getLabelComponent().getBorder()).isNotSameAs(originalBorder);
        });
    }

    @Test
    public void enterWithoutSelectedPreferenceDoesNotNavigate() throws Exception {
        onEdt(() -> {
            itemLimit = 1;
            CommandSearchDialog search = openSearch();
            input(search).setText("after execute");
            assertThat(results(search)).hasSize(1);
            input(search).setText("");
            assertThat(results(search)).isEmpty();

            press(input(search), KeyEvent.VK_ENTER);

            assertThat(search.isShowing()).isTrue();
            assertThat(tabs().getSelectedIndex()).isZero();
            input(search).setText("search");
            assertThat(results(search)).hasSize(2);
            resultList(search).setSelectedIndex(1);
            assertThat(results(search).get(1).getDisplayedText()).contains("Item limit is reached");

            press(input(search), KeyEvent.VK_ENTER);

            assertThat(search.isShowing()).isTrue();
            assertThat(tabs().getSelectedIndex()).isZero();
        });
    }

    @Test
    public void dismissingSearchReturnsWithoutNavigating() throws Exception {
        onEdt(() -> {
            CommandSearchDialog search = openSearch();
            input(search).setText("after execute");

            press(input(search), KeyEvent.VK_ESCAPE);

            assertThat(search.isDisplayable()).isFalse();
            assertThat(preferences.isShowing()).isTrue();
            assertThat(tabs().getSelectedIndex()).isZero();

            CommandSearchDialog reopened = openSearch();
            input(reopened).setText("after execute");

            reopened.dispatchEvent(new WindowEvent(reopened, WindowEvent.WINDOW_CLOSING));

            assertThat(reopened.isDisplayable()).isFalse();
            assertThat(preferences.isShowing()).isTrue();
            assertThat(tabs().getSelectedIndex()).isZero();
        });
    }

    @Test
    public void okAppliesCloseAfterExecuteEditWhileSearchIsOpen() throws Exception {
        onEdt(() -> {
            userProperties.put(CLOSE_AFTER_EXECUTE, "false");
            CommandSearchDialog search = openSearch();
            tabs().setSelectedIndex(1);
            ((JCheckBox) closeAfterExecute.getValueComponent()).doClick();

            preferences.getRootPane().getDefaultButton().doClick();

            assertThat(preferences.isDisplayable()).isFalse();
            assertThat(search.isDisplayable()).isFalse();
        });
        onEdt(() -> assertThat(userProperties).containsEntry(CLOSE_AFTER_EXECUTE, "true"));
    }

    @Test
    public void cancelClosesBothDialogsWithoutApplyingPendingEdits() throws Exception {
        onEdt(() -> {
            ((JCheckBox) displaySearch.getValueComponent()).doClick();
            CommandSearchDialog search = openSearch();

            button(preferences, "Cancel").doClick();

            assertThat(preferences.isDisplayable()).isFalse();
            assertThat(search.isDisplayable()).isFalse();
        });
        onEdt(() -> assertThat(userProperties).doesNotContainKey("display_search"));
    }

    @Test
    public void wholeWordsOnlyAffectsSearchOpenedFromPreferences() throws Exception {
        onEdt(() -> {
            userProperties.put(MENUS_SCOPE, "false");
            userProperties.put(CLOSE_AFTER_EXECUTE, "true");
            CommandSearchDialog search = openSearch();
            input(search).setText("displ");
            assertThat(results(search)).hasSize(1);

            checkBox(search, WHOLE_WORDS_LABEL).doClick();

            assertThat(results(search)).isEmpty();
            press(input(search), KeyEvent.VK_ESCAPE);
            button(preferences, "Cancel").doClick();
        });
        onEdt(() -> {
            assertThat(userProperties).containsEntry(MENUS_SCOPE, "false")
                    .containsEntry(CLOSE_AFTER_EXECUTE, "true")
                    .doesNotContainKeys(PREFERENCES_SCOPE, ICONS_SCOPE, WHOLE_WORDS, WINDOW_CONFIGURATION);
            searchAction.actionPerformed(null);
            CommandSearchDialog regular = ownedSearch(frame);

            input(regular).setText("displ");

            assertThat(results(regular)).hasSize(1);
            assertThat(regular.getTitle()).isEqualTo("Command Search");
            assertThat(checkBox(regular, WHOLE_WORDS_LABEL).isSelected()).isFalse();
            assertThat(checkBox(regular, "Menu items").isSelected()).isFalse();
            assertThat(checkBox(regular, "Preferences").isSelected()).isTrue();
            assertThat(checkBox(regular, "Icons").isSelected()).isTrue();
            assertThat(checkBox(regular, "Close after execute").isSelected()).isTrue();
        });
    }

    private ResourceController createResources(Properties labels) {
        ResourceBundles bundles = mock(ResourceBundles.class);
        when(bundles.getResourceString(anyString())).thenAnswer(call -> {
            String key = call.getArgument(0);
            return labels.getProperty(key, key);
        });
        when(bundles.getResourceString(anyString(), nullable(String.class)))
                .thenAnswer(call -> labels.getProperty(call.getArgument(0), call.getArgument(1)));
        ResourceController resources = mock(ResourceController.class);
        when(resources.getResources()).thenReturn(bundles);
        when(resources.getResource("/fonts/icons.ttf")).thenReturn(getClass().getResource("/fonts/icons.ttf"));
        when(resources.getProperty(anyString())).thenAnswer(call -> userProperties.get(call.getArgument(0)));
        when(resources.getBooleanProperty(anyString()))
                .thenAnswer(call -> Boolean.parseBoolean(userProperties.get(call.getArgument(0))));
        when(resources.getBooleanProperty(anyString(), anyBoolean())).thenAnswer(call -> {
            String key = call.getArgument(0);
            return userProperties.containsKey(key) ? Boolean.parseBoolean(userProperties.get(key)) : call.getArgument(1);
        });
        when(resources.getIntProperty("cmdsearch_item_limit")).thenAnswer(call -> itemLimit);
        when(resources.isPropertySetByUser(anyString())).thenAnswer(call -> userProperties.containsKey(call.getArgument(0)));
        doAnswer(call -> userProperties.put(call.getArgument(0), call.getArgument(1)))
                .when(resources).setProperty(anyString(), anyString());
        doAnswer(call -> userProperties.put(call.getArgument(0), Boolean.toString(call.getArgument(1))))
                .when(resources).setProperty(anyString(), anyBoolean());
        return resources;
    }

    private void installCommandSearch(Controller controller, OptionPanelBuilder builder) {
        ViewController view = mock(ViewController.class);
        when(view.getCurrentRootComponent()).thenReturn(frame);
        when(controller.getViewController()).thenReturn(view);
        when(controller.getMapViewManager()).thenReturn(mock(IMapViewManager.class));
        MModeController mode = mock(MModeController.class);
        when(controller.getModeController()).thenReturn(mode);
        when(controller.getModeController(MModeController.MODENAME)).thenReturn(mode);
        when(mode.getMapController()).thenReturn(mock(MapController.class));
        when(mode.getOptionPanelBuilder()).thenReturn(builder);
        when(mode.getExtension(IconController.class)).thenReturn(mock(IconController.class));
        IUserInputListenerFactory inputFactory = mock(IUserInputListenerFactory.class);
        when(mode.getUserInputListenerFactory()).thenReturn(inputFactory);
        Entry menu = new Entry();
        Entry mainMenu = new Entry();
        mainMenu.setName("main_menu");
        menu.addChild(mainMenu);
        when(inputFactory.getGenericMenuStructure()).thenReturn(menu);
        searchAction = new CommandSearchAction();
        when(mode.getAction(CommandSearchAction.KEY)).thenReturn(searchAction);
    }

    private static BooleanProperty addBoolean(OptionPanelBuilder builder, String tab, String name) {
        BooleanProperty property = new BooleanProperty(name);
        builder.addCreator(tab, new IPropertyControlCreator() {
            @Override
            public IPropertyControl createControl() {
                return property;
            }

            @Override
            public String getPropertyName() {
                return name;
            }
        }, name, IndexedTree.AS_CHILD);
        return property;
    }

    private CommandSearchDialog openSearch() {
        button(preferences, SEARCH_PREFERENCES).doClick();
        return ownedSearch(preferences);
    }

    private static CommandSearchDialog ownedSearch(Window owner) {
        List<Window> searches = Arrays.stream(owner.getOwnedWindows())
                .filter(CommandSearchDialog.class::isInstance).filter(Window::isShowing).collect(Collectors.toList());
        assertThat(searches).hasSize(1);
        return (CommandSearchDialog) searches.get(0);
    }

    private JTabbedPane tabs() {
        return components(preferences, JTabbedPane.class).get(0);
    }

    private static JTextField input(CommandSearchDialog search) {
        return components(search, JTextField.class).get(0);
    }

    private static JList<?> resultList(CommandSearchDialog search) {
        return components(search, JList.class).get(0);
    }

    private static List<SearchItem> results(CommandSearchDialog search) {
        JList<?> list = resultList(search);
        return IntStream.range(0, list.getModel().getSize())
                .mapToObj(index -> (SearchItem) list.getModel().getElementAt(index)).collect(Collectors.toList());
    }

    private static JButton button(Container container, String text) {
        return components(container, JButton.class).stream().filter(button -> text.equals(button.getText()))
                .findFirst().orElseThrow(() -> new AssertionError("Button not found: " + text));
    }

    private static JCheckBox checkBox(Container container, String text) {
        return components(container, JCheckBox.class).stream().filter(box -> text.equals(box.getText()))
                .findFirst().orElseThrow(() -> new AssertionError("Checkbox not found: " + text));
    }

    private static <T extends Component> List<T> components(Container container, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component component : container.getComponents()) {
            if (type.isInstance(component)) {
                result.add(type.cast(component));
            }
            if (component instanceof Container) {
                result.addAll(components((Container) component, type));
            }
        }
        return result;
    }

    private static void press(JTextField input, int key) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(input,
                new KeyEvent(input, KeyEvent.KEY_PRESSED, 0, 0, key, KeyEvent.CHAR_UNDEFINED));
    }

    private static void onEdt(Runnable action) throws Exception {
        try {
            SwingUtilities.invokeAndWait(action);
        } catch (InvocationTargetException failure) {
            throw new AssertionError(failure.getCause());
        }
    }
}
