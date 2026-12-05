package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.menuItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.ui.ViewController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class StylesPanelStyleUpdateTest {
    private static final String UPDATE_MAP = "Update style « Target »";
    private static final String UPDATE_MAP_AND_TEMPLATE = "Update style « Target » in map and template";
    private static final String COPY_TO_TEMPLATE = "Copy style « Target » to template";
    private static final String CLEAR_LOCAL = "This removes the local formatting from the selected node.";
    private static final String CHOOSE_TEMPLATE = "If no associated template can be found, choose one.";

    private StylePreviewTestFixture fixture;
    private MapStyle mapStyle;
    private IStyle target;
    private List<String> confirmations;
    private int answer;

    @Before
    public void setUp() throws Exception {
        fixture = new StylePreviewTestFixture();
        final ViewController view = mock(ViewController.class);
        when(Controller.getCurrentController().getViewController()).thenReturn(view);
        target = fixture.addStyle("Target");
        fixture.selected.setText("Selected node");
        mapStyle = fixture.mode.getExtension(MapStyle.class);
        confirmations = new ArrayList<>();
        answer = JOptionPane.YES_OPTION;
        final Properties english = new Properties();
        try (InputStream strings = getClass().getResourceAsStream("/translations/Resources_en.properties")) {
            assertThat(strings).isNotNull();
            english.load(strings);
        }
        final ResourceBundles bundles = (ResourceBundles) ResourceController.getResourceController().getResources();
        when(bundles.getResourceString(startsWith("styles_panel."))).thenAnswer(call -> english.getProperty(call.getArgument(0)));
    }

    @After
    public void closeFixture() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            if (fixture != null)
                fixture.close();
        }
    }

    @Test
    public void statesSourceAndDestinationForEachUpdateCommand() throws Exception {
        withConfirmations(panel -> {
            final JMenuItem update = menuItem(panel, target, UPDATE_MAP);
            final JMenuItem updateBoth = menuItem(panel, target, UPDATE_MAP_AND_TEMPLATE);
            final JMenuItem copy = menuItem(panel, target, COPY_TO_TEMPLATE);
            assertThat(update.getToolTipText()).isEqualTo("Update style « Target » from the selected node's local formatting.");
            assertThat(updateBoth.getToolTipText()).isEqualTo(
                "Update style « Target » from the selected node's local formatting, also in the associated template.");
            assertThat(copy.getToolTipText()).isEqualTo("Copy style « Target » from this map to the associated template.");

            update.doClick(0);
            updateBoth.doClick(0);
            copy.doClick(0);

            assertThat(confirmations).containsExactly(
                "Update style « Target » in this map from the local formatting of node « Selected node »?",
                "Update style « Target » in this map and its associated template from the local formatting of node « Selected node »? "
                    + CHOOSE_TEMPLATE + " Canceling that chooser skips the template update, not the map update.",
                "Copy style « Target » from this map to its associated template? "
                    + CHOOSE_TEMPLATE + " Canceling that chooser skips the copy.");
            verify(mapStyle).redefineStyle(fixture.selected, target, false);
            verify(mapStyle).redefineStyle(fixture.selected, target, true);
            verify(mapStyle).copyStyleToAssociatedTemplate(fixture.map, target);

            clearInvocations(mapStyle);
            answer = JOptionPane.NO_OPTION;
            update.doClick(0);
            updateBoth.doClick(0);
            copy.doClick(0);
            verify(mapStyle, never()).redefineStyle(fixture.selected, target, false);
            verify(mapStyle, never()).redefineStyle(fixture.selected, target, true);
            verify(mapStyle, never()).copyStyleToAssociatedTemplate(fixture.map, target);
        });
    }

    @Test
    public void describesClearingLocalFormattingOnlyWhenUpdatingFirstStyle() throws Exception {
        final IStyle other = fixture.addStyle("Other");
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, target, false);
        answer = JOptionPane.NO_OPTION;
        withConfirmations(panel -> {
            menuItem(panel, target, UPDATE_MAP).doClick(0);
            menuItem(panel, target, UPDATE_MAP_AND_TEMPLATE).doClick(0);
            menuItem(panel, target, COPY_TO_TEMPLATE).doClick(0);
            menuItem(panel, other, "Update style « Other »").doClick(0);
            menuItem(panel, other, "Update style « Other » in map and template").doClick(0);

            assertThat(confirmations.subList(0, 2)).allSatisfy(message -> assertThat(message).endsWith(CLEAR_LOCAL));
            assertThat(confirmations.subList(2, 5)).allSatisfy(message -> assertThat(message).doesNotContain(CLEAR_LOCAL));
        });
    }

    @Test
    public void describesTemplateChooserBeforeTemplateWrite() throws Exception {
        answer = JOptionPane.NO_OPTION;
        withConfirmations(panel -> {
            menuItem(panel, target, UPDATE_MAP_AND_TEMPLATE).doClick(0);
            menuItem(panel, target, COPY_TO_TEMPLATE).doClick(0);

            assertThat(confirmations.get(0)).contains(CHOOSE_TEMPLATE)
                .endsWith("Canceling that chooser skips the template update, not the map update.");
            assertThat(confirmations.get(1)).contains(CHOOSE_TEMPLATE)
                .endsWith("Canceling that chooser skips the copy.");
        });
    }

    private void withConfirmations(Consumer<StylesPanel> check) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (MockedStatic<JOptionPane> dialogs = mockStatic(JOptionPane.class)) {
                dialogs.when(() -> JOptionPane.showConfirmDialog(any(), any(), eq("Update style"),
                    eq(JOptionPane.YES_NO_OPTION), eq(JOptionPane.QUESTION_MESSAGE))).thenAnswer(call -> {
                        confirmations.add(call.getArgument(1));
                        return answer;
                    });
                check.accept(new StylesPanel(fixture.mode));
            }
        });
    }
}
