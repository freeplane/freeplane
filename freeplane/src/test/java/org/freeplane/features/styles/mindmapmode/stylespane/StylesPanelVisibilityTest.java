package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.followSelection;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.freeplane.features.map.MapChangeEvent;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelVisibilityTest {
    private static final String LONG_DETAILS = "<html><body><span style='color:#0000ff;font-weight:bold'>"
            + String.join(" ", Collections.nCopies(14, "Wrapped details")) + "</span></body></html>";

    private StylePreviewTestFixture fixture;
    private LogicalStyleController styles;
    private TextController text;
    private StylesPanel uut;
    private JPanel toolPanel;
    private JTabbedPane tabs;
    private JList<StyleListItem> list;
    private JViewport viewport;
    private int invalidations;

    @Before
    public void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            fixture = new StylePreviewTestFixture();
            styles = spy(fixture.logicalStyles);
            when(fixture.mode.getExtension(LogicalStyleController.class)).thenReturn(styles);
            text = mock(TextController.class);
            when(fixture.mode.getExtension(TextController.class)).thenReturn(text);
            when(text.getTransformedObjectNoFormattingNoThrow(any(), any(), any()))
                .thenAnswer(call -> call.getArgument(2));

            uut = new StylesPanel(fixture.mode);
            list = StylesPanelTestSupport.listInPanel(uut);
            viewport = (JViewport) list.getParent();
            viewport.getParent().setSize(320, 420);
            list.addPropertyChangeListener("cellRenderer", event -> invalidations++);
            tabs = new JTabbedPane();
            tabs.addTab("Other", new JPanel());
            tabs.addTab("Styles", uut);
            toolPanel = new JPanel();
            toolPanel.add(tabs);
            toolPanel.addNotify();
            assertThat(uut.isShowing()).isFalse();
        });
    }

    @After
    public void tearDown() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (toolPanel != null)
                    toolPanel.removeNotify();
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            if (fixture != null)
                fixture.close();
        }
    }

    @Test
    public void loadsStylesOnlyWhenTheTabFirstShows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle first = fixture.addStyle("First");
            IStyle last = fixture.addStyle("Last");
            select(first);
            list.setSize(250, 400);
            select(last);
            list.setSize(310, 400);

            verify(fixture.mapStyles, never()).getNodeStyles();
            assertThat(invalidations).isZero();
            showStyles();
            assertThat(list.getSelectedValue().style).isEqualTo(last);
            assertThat(invalidations).isOne();

            tabs.setSelectedIndex(0);
            showStyles();
            verify(fixture.mapStyles).getNodeStyles();
            assertThat(invalidations).isOne();
        });
    }

    @Test
    public void refreshesExpandedDetailsOnceWhenTheToolPanelReopens() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle preview = addDetails("Short");
            IStyle last = fixture.addStyle("Last");
            showStyles();
            expand(preview);
            int oldHeight = cell(preview).height;
            int index = rowFor(list, preview);
            MouseEvent hover = new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0,
                40, cell(preview).y + 10, 0, 0, 0, false, MouseEvent.NOBUTTON);
            toolPanel.setVisible(false);
            assertThat(uut.isVisible()).isTrue();
            assertThat(uut.isShowing()).isFalse();
            clearInvocations(styles, text);
            invalidations = 0;

            select(preview);
            list.setSize(280, 400);
            DetailModel.getDetail(fixture.definition(preview)).setText(LONG_DETAILS);
            uut.nodeChanged(null);
            list.setSize(210, 400);
            select(last);

            assertThat(list.getToolTipText(hover)).isNull();
            assertThat(renderer(list, index).getPreferredSize()).isEqualTo(new Dimension());
            verify(text, never()).getTransformedObjectNoFormattingNoThrow(any(), any(), any());
            verify(styles, never()).getAssignmentSources(any());
            assertThat(invalidations).isZero();

            toolPanel.setVisible(true);
            assertThat(invalidations).isOne();
            assertThat(list.getSelectedValue().style).isEqualTo(last);
            NodeModel selected = fixture.selection.getSelected();
            verify(styles).getAssignmentSources(selected);
            Rectangle bounds = cell(preview);
            BufferedImage row = paintRow(renderer(list, index), bounds);
            assertThat(row.getWidth()).isEqualTo(210);
            assertThat(row.getHeight()).isGreaterThan(oldHeight);
            int[] details = row.getRGB(0, oldHeight, row.getWidth(), row.getHeight() - oldHeight, null, 0, row.getWidth());
            assertThat(Arrays.stream(details).anyMatch(pixel -> pixel == Color.BLUE.getRGB())).isTrue();
        });
    }

    @Test
    public void remeasuresOnlyForTheLastHiddenWidth() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle preview = addDetails(LONG_DETAILS);
            showStyles();
            expand(preview);
            int height = cell(preview).height;
            tabs.setSelectedIndex(0);
            clearInvocations(fixture.mapStyles, styles);
            invalidations = 0;

            list.setSize(260, 400);
            list.setSize(170, 400);
            MapModel otherMap = new MapModel(null, null, fixture.mode.getMapController());
            uut.mapChanged(new MapChangeEvent(this, otherMap, MapStyle.MAP_LAYOUT, null, null));
            assertThat(invalidations).isZero();

            showStyles();
            assertThat(cell(preview).height).isGreaterThan(height);
            assertThat(invalidations).isOne();
            verify(fixture.mapStyles, never()).getNodeStyles();
            verify(styles, never()).getAssignmentSources(any());
        });
    }

    @Test
    public void doesNotReplayQueuedChangesAfterSwitchingTabs() throws Exception {
        IStyle preview = addDetails("Surviving style");
        IStyle removed = fixture.addStyle("Removed");
        DetailModel.createDetailText(fixture.definition(removed)).setText("Removed style");
        SwingUtilities.invokeAndWait(() -> {
            when(Controller.getCurrentController().getResourceController()
                .getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(false);
            showStyles();
            expand(preview);
            expand(removed);
            clearInvocations(fixture.mapStyles, styles);
            invalidations = 0;

            uut.onDeselect(fixture.selected);
            stylesChanged();
            tabs.setSelectedIndex(0);
            IStyle added = fixture.addStyle("Added");
            when(fixture.mapStyles.getNodeStyles()).thenReturn(Arrays.asList(preview, added));
            stylesChanged();
            showStyles();
            assertThat(cell(preview).height).isGreaterThan(cell(added).height);
            assertThat(list.getModel().getSize()).isEqualTo(3);
        });
        SwingUtilities.invokeAndWait(() -> {
            verify(fixture.mapStyles).getNodeStyles();
            verify(styles).getAssignmentSources(fixture.selected);
            assertThat(invalidations).isOne();
            when(fixture.mapStyles.getNodeStyles()).thenReturn(Arrays.asList(preview, removed));
            stylesChanged();
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(cell(removed).height).isLessThan(cell(preview).height);
        });
    }

    @Test
    public void clearsClosedMapRowsBeforeTheTabReturns() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle preview = addDetails("Closed");
            IStyle current = fixture.addStyle("Current");
            select(current);
            showStyles();
            expand(preview);
            assertThat(list.getSelectedValue().style).isEqualTo(current);
            Component component = renderer(list, rowFor(list, preview));
            assertThat(component.getAccessibleContext().getAccessibleName()).isNotEmpty();
            uut.onDeselect(fixture.selected);
            tabs.setSelectedIndex(0);
            invalidations = 0;
            when(Controller.getCurrentController().getMap()).thenReturn(null);
            uut.afterMapChange(fixture.map, null);

            assertThat(list.getModel().getSize()).isZero();
            assertThat(list.getSelectedIndex()).isEqualTo(-1);
            assertThat(component.getAccessibleContext().getAccessibleName()).isNull();
            assertThat(component.getPreferredSize()).isEqualTo(new Dimension());
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(invalidations).isZero();
            showStyles();
            assertThat(list.getModel().getSize()).isZero();
            assertThat(list.getSelectedIndex()).isEqualTo(-1);
        });
    }

    @Test
    public void showsOnlyTheLastMapOpenedWhileHidden() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle preview = addDetails("Details");
            showStyles();
            int collapsed = cell(preview).height;
            expand(preview);
            tabs.setSelectedIndex(0);
            Controller controller = Controller.getCurrentController();
            MapModel intermediate = new MapModel(null, null, fixture.mode.getMapController());
            MapStyleModel intermediateStyles = mock(MapStyleModel.class);
            intermediate.addExtension(MapStyleModel.class, intermediateStyles);
            clearInvocations(fixture.mapStyles);

            when(controller.getMap()).thenReturn(intermediate);
            uut.afterMapChange(fixture.map, intermediate);
            assertThat(list.getModel().getSize()).isZero();
            verify(intermediateStyles, never()).getStyleMap();
            IStyle current = fixture.addStyle("Latest");
            when(controller.getMap()).thenReturn(fixture.map);
            uut.afterMapChange(intermediate, fixture.map);
            select(current);
            verify(fixture.mapStyles, never()).getNodeStyles();

            showStyles();
            verify(fixture.mapStyles).getNodeStyles();
            assertThat(list.getModel().getSize()).isEqualTo(3);
            assertThat(cell(preview).height).isEqualTo(collapsed);
            assertThat(list.getSelectedValue().style).isEqualTo(current);
            assertThat(renderer(list, list.getSelectedIndex()).getAccessibleContext().getAccessibleName())
                .isEqualTo("Latest — styles_panel.current_style_explicit");

            NodeModel staleSelection = new NodeModel(intermediate);
            LogicalStyleModel.createExtension(staleSelection).setStyle(current);
            when(fixture.selection.getSelected()).thenReturn(staleSelection);
            uut.onSelect(staleSelection);
            verify(styles, never()).getAssignmentSources(staleSelection);
            assertThat(list.getSelectedIndex()).isEqualTo(-1);
        });
    }

    @Test
    public void followsTheLastSelectionAfterLayout() throws Exception {
        IStyle first = fixture.addStyle("First");
        IStyle last = addDistantStyle();
        SwingUtilities.invokeAndWait(() -> {
            viewport.setSize(300, 90);
            showStyles();
            viewport.setViewSize(list.getPreferredSize());
            followSelection(uut).doClick(0);
            viewport.setViewPosition(new Point(0, 100));
            select(first);
            toolPanel.setVisible(false);
            select(last);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewPosition().y).isEqualTo(100);
            viewport.setSize(300, 0);
            assertThat(viewport.getViewPosition().y).as("after shrinking the hidden viewport").isEqualTo(100);
            toolPanel.setVisible(true);
            assertThat(viewport.getViewPosition().y).as("immediately after showing").isEqualTo(100);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewPosition().y).isEqualTo(100);
            assertThat(list.getSelectedValue().style).isEqualTo(last);
            viewport.setSize(300, 90);
            viewport.doLayout();
        });
        SwingUtilities.invokeAndWait(() -> {
            assertThat(viewport.getViewRect().contains(cell(last))).isTrue();
            viewport.setViewPosition(new Point());
            viewport.setSize(300, 100);
        });
        SwingUtilities.invokeAndWait(() -> assertThat(viewport.getViewPosition().y).isZero());
    }

    @Test
    public void keepsManualScrollingWhenTheSelectionReturnsToTheSameNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle first = fixture.addStyle("First");
            IStyle last = addDistantStyle();
            LogicalStyleModel.createExtension(fixture.selected).setStyle(first);
            viewport.setSize(300, 90);
            showStyles();
            followSelection(uut).doClick(0);
            viewport.setViewPosition(new Point(0, 100));
            tabs.setSelectedIndex(0);
            select(last);
            when(fixture.selection.getSelected()).thenReturn(fixture.selected);
            uut.onSelect(fixture.selected);
            showStyles();
        });
        SwingUtilities.invokeAndWait(() -> assertThat(viewport.getViewPosition().y).isEqualTo(100));
    }

    @Test
    public void keepsManualScrollingWhenHiddenSelectionChangesAreNotFollowed() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IStyle first = fixture.addStyle("First");
            IStyle last = addDistantStyle();
            select(first);
            viewport.setSize(300, 90);
            showStyles();
            viewport.setViewPosition(new Point(0, 100));
            uut.nodeChanged(null);
            toolPanel.setVisible(false);
            select(last);
            viewport.setSize(250, 90);
            toolPanel.setVisible(true);
            assertThat(list.getSelectedValue().style).isEqualTo(last);
        });
        SwingUtilities.invokeAndWait(() -> assertThat(viewport.getViewPosition().y).isEqualTo(100));
    }

    private void showStyles() {
        tabs.setSelectedComponent(uut);
        assertThat(uut.isShowing()).isTrue();
    }

    private void stylesChanged() {
        uut.mapChanged(new MapChangeEvent(this, fixture.map, MapStyle.MAP_STYLES, null, null));
    }

    private void select(IStyle style) {
        NodeModel node = new NodeModel(fixture.map);
        node.setParent(fixture.root);
        LogicalStyleModel.createExtension(node).setStyle(style);
        when(fixture.selection.getSelected()).thenReturn(node);
        uut.onSelect(node);
    }

    private IStyle addDetails(String details) {
        IStyle style = fixture.addStyle("Preview");
        DetailModel.createDetailText(fixture.definition(style)).setText(details);
        return style;
    }

    private IStyle addDistantStyle() {
        for (int i = 0; i < 30; i++)
            fixture.addStyle("Style " + i);
        return fixture.addStyle("Last");
    }

    private Rectangle cell(IStyle style) {
        int index = rowFor(list, style);
        return list.getCellBounds(index, index);
    }

    private void expand(IStyle style) {
        Rectangle bounds = cell(style);
        BufferedImage row = paintRow(renderer(list, rowFor(list, style)), bounds);
        StyleRowMetrics metrics = new StyleRowMetrics();
        int x = metrics.rowInset + metrics.edgeWidth + metrics.scaler.scale(6);
        int y = bounds.height / 2;
        assertThat(row.getRGB(x, y)).isEqualTo(list.getForeground().getRGB());
        list.dispatchEvent(new MouseEvent(list, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
            x, bounds.y + y, 0, 0, 1, false, MouseEvent.BUTTON1));
        assertThat(cell(style).height).isGreaterThan(bounds.height);
    }
}
