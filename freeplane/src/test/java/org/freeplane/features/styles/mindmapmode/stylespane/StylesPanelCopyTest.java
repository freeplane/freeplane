package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.menuItem;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Properties;

import javax.swing.ImageIcon;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.attribute.Attribute;
import org.freeplane.features.attribute.AttributeController;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.attribute.mindmapmode.MAttributeController;
import org.freeplane.features.clipboard.ClipboardControllers;
import org.freeplane.features.clipboard.mindmapmode.MClipboardControllers;
import org.freeplane.features.icon.IconController;
import org.freeplane.features.icon.NamedIcon;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.note.NoteController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.note.mindmapmode.MNoteController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.features.text.mindmapmode.MTextController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelCopyTest {
    private static final String COPY_ATTRIBUTES_KEY = "styles_panel.copy_attributes_from_style_node";
    private static final String COPY_ATTRIBUTES = "Copy attributes from style node";
    private static final String COPY_EXTENSIONS = "Appliquer les d\u00e9tails et attributs du style";
    private StyleAssignmentTestFixture fixture;
    private ResourceBundles texts;

    @Before
    public void setUp() throws Exception {
        fixture = new StyleAssignmentTestFixture();
        final ResourceController resources = ResourceController.getResourceController();
        when(resources.getProperty("icons.groups")).thenReturn("user");
        when(resources.getProperty("icons.state")).thenReturn("knotes.svg;note_black_and_transp.svg");
        when(resources.getProperty(anyString(), anyString())).thenAnswer(call -> call.getArgument(1));
        when(resources.getResourceStream(anyString())).thenAnswer(call -> getClass().getResourceAsStream(call.getArgument(0)));
        when(resources.isApplet()).thenReturn(true);
        final ModeController mode = fixture.mode;
        when(mode.getExtension(IconController.class)).thenReturn(mock(IconController.class));
        when(mode.getExtension(ClipboardControllers.class)).thenReturn(mock(MClipboardControllers.class));
        final AttributeController attributes = new MAttributeController(mode);
        when(mode.getExtension(AttributeController.class)).thenReturn(attributes);
        final TextController text = new MTextController(mode);
        when(mode.getExtension(TextController.class)).thenReturn(text);
        final MModeController noteMode = mock(MModeController.class);
        final MapController maps = mode.getMapController();
        when(noteMode.getMapController()).thenReturn(maps);
        final NoteController notes = new MNoteController(noteMode);
        when(mode.getExtension(NoteController.class)).thenReturn(notes);
        final Properties english = new Properties();
        try (InputStream strings = getClass().getResourceAsStream("/translations/Resources_en.properties")) {
            assertThat(strings).isNotNull();
            english.load(strings);
        }
        texts = (ResourceBundles) resources.getResources();
        when(texts.getResourceString(COPY_ATTRIBUTES_KEY)).thenReturn(english.getProperty(COPY_ATTRIBUTES_KEY));
        when(texts.getResourceString("CopyStyleExtensionsAction.text")).thenReturn(COPY_EXTENSIONS);
    }

    @After
    public void closeFixture() throws Exception {
        if (fixture != null) {
            try {
                SwingUtilities.invokeAndWait(() -> {});
            }
            finally {
                fixture.close();
            }
        }
    }

    @Test
    public void appendsAttributesFromTheRowStyleToAllSelectedNodes() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        final NodeModel source = fixture.definition(rowStyle);
        addAttribute(source, "z", 17L);
        addAttribute(source, "a", "value");
        setDetailsAndNote(source, "Style details", "Style note");
        final NodeModel first = fixture.selected;
        final NodeModel second = addNode();
        final NodeModel unselected = addNode();
        final IStyle firstStyle = assignStyle(first, "First style");
        final IStyle secondStyle = assignStyle(second, "Second style");
        addAttribute(first, "Existing", "first");
        addAttribute(second, "Existing", "second");
        setDetailsAndNote(first, "First details", "First note");
        setDetailsAndNote(second, "Second details", "Second note");
        fixture.select(first, second);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JMenuItem copy = menuItem(panel, rowStyle, COPY_ATTRIBUTES);
            verify(texts).getResourceString(COPY_ATTRIBUTES_KEY);
            copy.doClick(0);

            assertThat(attributes(first)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Existing", "first"), tuple("z", 17L), tuple("a", "value"));
            assertThat(attributes(second)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Existing", "second"), tuple("z", 17L), tuple("a", "value"));
            assertDetailsAndNote(first, "First details", "First note");
            assertDetailsAndNote(second, "Second details", "Second note");
            assertThat(attributes(source)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("z", 17L), tuple("a", "value"));
            assertDetailsAndNote(source, "Style details", "Style note");
            assertNoContents(unselected);
            assertStyleAssignmentsAndSelection(first, firstStyle, second, secondStyle);
        });
    }

    @Test
    public void copiesExtensionsWithoutApplyingOrExpandingTheRowStyle() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        final NodeModel source = fixture.definition(rowStyle);
        addAttribute(source, "Style attribute", "Value");
        setDetailsAndNote(source, "<html><body><b>Style details</b></body></html>",
            "<html><body><i>Style note</i></body></html>");
        source.addIcon(icon());
        NodeStyleModel.createNodeStyleModel(source).setColor(Color.BLUE);
        final String sourceDetails = DetailModel.getDetailText(source);
        final String sourceNote = NoteModel.getNoteText(source);
        final NodeModel first = fixture.selected;
        final NodeModel second = addNode();
        final NodeModel unselected = addNode();
        final IStyle firstStyle = assignStyle(first, "First style");
        final IStyle secondStyle = assignStyle(second, "Second style");
        final NamedIcon destinationIcon = icon();
        for (NodeModel node : new NodeModel[] {first, second}) {
            node.setText("Destination");
            node.addIcon(destinationIcon);
            NodeStyleModel.createNodeStyleModel(node).setColor(Color.RED);
            addAttribute(node, "Existing", "Destination value");
            setDetailsAndNote(node, "Old details", "Old note");
        }
        fixture.select(first, second);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JList<StyleListItem> list = styleList(panel);
            final int row = rowFor(list, rowStyle);
            final int minimizedHeight = list.getCellBounds(row, row).height;
            menuItem(panel, rowStyle, COPY_EXTENSIONS).doClick(0);

            for (NodeModel node : new NodeModel[] {first, second}) {
                assertThat(attributes(node)).extracting(Attribute::getName, Attribute::getValue)
                    .containsExactly(tuple("Existing", "Destination value"), tuple("Style attribute", "Value"));
                assertThat(DetailModel.getDetailText(node)).contains("<b>Style details</b>");
                assertThat(NoteModel.getNoteText(node)).contains("<i>Style note</i>");
                assertThat(node.getText()).isEqualTo("Destination");
                assertThat(node.getIcons()).containsExactly(destinationIcon);
                assertThat(NodeStyleModel.getColor(node)).isEqualTo(Color.RED);
            }
            assertThat(attributes(source)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Style attribute", "Value"));
            assertDetailsAndNote(source, sourceDetails, sourceNote);
            assertNoContents(unselected);
            assertStyleAssignmentsAndSelection(first, firstStyle, second, secondStyle);
            assertThat(list.getCellBounds(row, row).height).isEqualTo(minimizedHeight);
        });
    }

    @Test
    public void leavesDestinationDetailsAndNoteWhenAbsentFromTheStyle() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Attributes only");
        addAttribute(fixture.definition(rowStyle), "Style attribute", "Value");
        setDetailsAndNote(fixture.selected, "Existing details", "Existing note");

        SwingUtilities.invokeAndWait(() -> {
            menuItem(fixture.openStylesPanel(), rowStyle, COPY_EXTENSIONS).doClick(0);

            assertThat(attributes(fixture.selected)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Style attribute", "Value"));
            assertDetailsAndNote(fixture.selected, "Existing details", "Existing note");
        });
    }

    @Test
    public void copiesToTheNodesSelectedWhenTheItemIsChosen() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        addAttribute(fixture.definition(rowStyle), "Style attribute", "Value");
        final NodeModel nextSelection = addNode();

        SwingUtilities.invokeAndWait(() -> {
            final JMenuItem copy = menuItem(fixture.openStylesPanel(), rowStyle, COPY_ATTRIBUTES);
            fixture.select(nextSelection);
            copy.doClick(0);

            assertThat(attributes(nextSelection)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Style attribute", "Value"));
            assertNoContents(fixture.selected);
        });
    }

    @Test
    public void disablesCopyItemsWithoutSelectedNodes() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        addAttribute(fixture.definition(rowStyle), "Style attribute", "Value");
        setDetailsAndNote(fixture.definition(rowStyle), "Style details", "Style note");

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JMenuItem attributes = menuItem(panel, rowStyle, COPY_ATTRIBUTES);
            final JMenuItem extensions = menuItem(panel, rowStyle, COPY_EXTENSIONS);
            assertThat(attributes.isEnabled()).isTrue();
            assertThat(extensions.isEnabled()).isTrue();

            fixture.select();
            assertThat(menuItem(panel, rowStyle, COPY_ATTRIBUTES).isEnabled()).isFalse();
            assertThat(menuItem(panel, rowStyle, COPY_EXTENSIONS).isEnabled()).isFalse();
            attributes.doClick(0);
            extensions.doClick(0);

            assertNoContents(fixture.selected);
        });
    }

    @Test
    public void makesNoEditWhenTheRowStyleHasNoCopyableContents() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Empty style");
        addAttribute(fixture.selected, "Existing attribute", "Value");
        setDetailsAndNote(fixture.selected, "Existing details", "Existing note");

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JMenuItem attributes = menuItem(panel, rowStyle, COPY_ATTRIBUTES);
            final JMenuItem extensions = menuItem(panel, rowStyle, COPY_EXTENSIONS);
            assertThat(attributes.isEnabled()).isTrue();
            assertThat(extensions.isEnabled()).isTrue();
            attributes.doClick(0);
            extensions.doClick(0);

            assertThat(attributes(fixture.selected)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Existing attribute", "Value"));
            assertDetailsAndNote(fixture.selected, "Existing details", "Existing note");
            assertThat(fixture.undo.canUndo()).isFalse();
        });
    }

    @Test
    public void doesNotCopyFromTheDefaultStyleWhenTheRowStyleIsMissing() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        addAttribute(fixture.definition(rowStyle), "Style attribute", "Value");
        final NodeModel defaultStyle = fixture.addStyle(MapStyleModel.DEFAULT_STYLE);
        addAttribute(defaultStyle, "Default attribute", "Value");
        setDetailsAndNote(defaultStyle, "Default details", "Default note");

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JMenuItem attributes = menuItem(panel, rowStyle, COPY_ATTRIBUTES);
            final JMenuItem extensions = menuItem(panel, rowStyle, COPY_EXTENSIONS);
            assertThat(attributes.isEnabled()).isTrue();
            assertThat(extensions.isEnabled()).isTrue();

            when(fixture.mapStyles.getStyleNode(rowStyle)).thenReturn(null);
            when(fixture.mapStyles.getStyleNodeSafe(rowStyle)).thenReturn(defaultStyle);
            assertThat(menuItem(panel, rowStyle, COPY_ATTRIBUTES).isEnabled()).isFalse();
            assertThat(menuItem(panel, rowStyle, COPY_EXTENSIONS).isEnabled()).isFalse();
            attributes.doClick(0);
            extensions.doClick(0);

            assertNoContents(fixture.selected);
        });
    }

    @Test
    public void undoRestoresContentsAfterCopyingExtensions() throws Exception {
        final IStyle rowStyle = fixture.addStyle("Row style");
        final NodeModel source = fixture.definition(rowStyle);
        addAttribute(source, "Style attribute", "Value");
        setDetailsAndNote(source, "Style details", "Style note");
        addAttribute(fixture.selected, "Existing attribute", "Old value");
        setDetailsAndNote(fixture.selected, "Old details", "Old note");

        SwingUtilities.invokeAndWait(() -> {
            menuItem(fixture.openStylesPanel(), rowStyle, COPY_EXTENSIONS).doClick(0);
            assertThat(attributes(fixture.selected)).hasSize(2);
            assertDetailsAndNote(fixture.selected, "Style details", "Style note");

            fixture.undo.undo();

            assertThat(attributes(fixture.selected)).extracting(Attribute::getName, Attribute::getValue)
                .containsExactly(tuple("Existing attribute", "Old value"));
            assertDetailsAndNote(fixture.selected, "Old details", "Old note");
        });
    }

    private NodeModel addNode() {
        final NodeModel node = new NodeModel(fixture.map);
        node.setParent(fixture.root);
        return node;
    }

    private IStyle assignStyle(NodeModel node, String name) {
        final IStyle style = fixture.addStyle(name);
        LogicalStyleModel.createExtension(node).setStyle(style);
        addAttribute(fixture.definition(style), name, "Not the row style");
        return style;
    }

    private void assertStyleAssignmentsAndSelection(NodeModel first, IStyle firstStyle, NodeModel second, IStyle secondStyle) {
        assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(firstStyle);
        assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(secondStyle);
        verify(fixture.selection, never()).replaceSelection(any(NodeModel[].class));
        verify(fixture.selection, never()).selectAsTheOnlyOneSelected(any(NodeModel.class));
    }

    private static void setDetailsAndNote(NodeModel node, String details, String note) {
        DetailModel.createDetailText(node).setText(details);
        NoteModel.createNote(node).setText(note);
    }

    private static void addAttribute(NodeModel node, String name, Object value) {
        NodeAttributeTableModel.getModel(node).silentlyAddRowNoUndo(node, new Attribute(name, value));
    }

    private static Iterable<Attribute> attributes(NodeModel node) {
        return NodeAttributeTableModel.getModel(node).getAttributes();
    }

    private static NamedIcon icon() {
        final NamedIcon icon = mock(NamedIcon.class);
        when(icon.getIcon()).thenReturn(new ImageIcon(new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB)));
        return icon;
    }

    private static void assertDetailsAndNote(NodeModel node, String details, String note) {
        assertThat(DetailModel.getDetailText(node)).isEqualTo(details);
        assertThat(NoteModel.getNoteText(node)).isEqualTo(note);
    }

    private static void assertNoContents(NodeModel node) {
        assertThat(attributes(node)).isEmpty();
        assertDetailsAndNote(node, null, null);
    }
}
