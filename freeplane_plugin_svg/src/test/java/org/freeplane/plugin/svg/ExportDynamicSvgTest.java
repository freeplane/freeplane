package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;

import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.export.mindmapmode.ExportController;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.NodeLinks;
import org.freeplane.features.map.FirstGroupNodeFlag;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.map.SummaryNodeFlag;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.features.text.TransformationException;
import org.freeplane.features.url.FreeplaneUriConverter;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.ZoomableLabel;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public class ExportDynamicSvgTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private DynamicSvgTestMap map;
    private final List<String> errors = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    @Before public void setUp() throws Exception { map = new DynamicSvgTestMap(); }
    @After public void tearDown() throws Exception { map.close(); }

    @Test
    public void registersHtmlExportWithoutReplacingExistingExports() throws Exception {
        String replacementFamily = "Test replacement family";
        Map<FileFilter, IExportEngine> engines =
                SvgPluginTestInstallation.installExports(map, Collections.singletonList(replacementFamily));

        assertThat(engines.values()).anyMatch(ExportDynamicSvg.class::isInstance)
                .anyMatch(ExportSvg.class::isInstance).anyMatch(ExportPdf.class::isInstance);
        assertThat(engines.keySet()).anySatisfy(filter -> {
            assertThat(filter.getDescription()).contains("Dynamic SVG (HTML)");
            assertThat(filter.accept(new File("map.html"))).isTrue();
            assertThat(filter.accept(new File("map.svg"))).isFalse();
        });
        assertThat(engines.keySet()).anyMatch(filter -> filter.getDescription().startsWith("existing HTML"));
        verify(map.exports, never()).addBranchExportEngine(any(), any());
        verify(map.mode.getOptionPanelBuilder()).addCreator(
                eq(SvgTextOutputProperty.AFTER), any(), eq(SvgTextOutput.PROPERTY), eq(IndexedTree.AFTER));
        ArgumentCaptor<IPropertyControlCreator> replacement = ArgumentCaptor.forClass(IPropertyControlCreator.class);
        verify(map.mode.getOptionPanelBuilder()).addCreator(
                eq(SvgTextOutputProperty.PATH), replacement.capture(), eq(IndexedTree.AFTER));
        assertThat(replacement.getValue().getPropertyName()).isEqualTo(SvgExportText.REPLACEMENT_FONT);
        SvgReplacementFontProperty control = map.onEdt(() ->
                (SvgReplacementFontProperty) replacement.getValue().createControl());
        assertThat(control.getPossibleValues()).containsExactly("", replacementFamily);
    }

    @Test
    public void registersCodeExplorerExportsWithoutItsOwnPreferencesPanel() throws Exception {
        MModeController codeExplorer = mock(MModeController.class);
        when(codeExplorer.getModeName()).thenReturn("CodeExplorer");
        when(codeExplorer.getController()).thenReturn(map.controller);
        when(codeExplorer.getExtension(ExportController.class)).thenReturn(map.exports);
        when(codeExplorer.getOptionPanelBuilder()).thenReturn(null);

        Map<FileFilter, IExportEngine> engines = map.installExports(new Activator(), codeExplorer);

        assertThat(engines.values()).anyMatch(ExportDynamicSvg.class::isInstance)
                .anyMatch(ExportSvg.class::isInstance).anyMatch(ExportPdf.class::isInstance);
    }

    @Test
    public void exportsUnsavedContentAndCurrentFolding() throws Exception {
        NodeModel branch = map.add(map.model.getRootNode(), "unsaved branch", true);
        NodeModel leaf = map.add(branch, "unsaved leaf", true);
        map.add(leaf, "folded descendant", false);
        NodeModel anonymous = new NodeModel("anonymous node", map.model);
        branch.insert(anonymous);
        assertThat(anonymous.getID()).isNull();
        map.add(map.model.getRootNode(), "outside current root", false);
        map.attach();
        map.narrowRoot(branch);
        map.model.setSaved(false);
        int changes = map.model.getNumberOfChangesSinceLastSave();
        Path output = temporary.getRoot().toPath().resolve("unsaved.html");
        IExportEngine engine = registeredEngine();

        export(engine, output);

        assertThat(errors).isEmpty();
        JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
        assertThat(manifest.get("rootId").getAsString()).isEqualTo(branch.getID());
        assertThat(manifest.toString()).contains("unsaved branch", "unsaved leaf", "folded descendant", "anonymous node", "<svg")
                .doesNotContain("outside current root");
        assertThat(node(manifest, branch).get("parentId").isJsonNull()).isTrue();
        assertThat(node(manifest, leaf).get("collapsed").getAsBoolean()).isTrue();
        assertThat(map.node(leaf).isFolded()).isTrue();
        assertThat(anonymous.getID()).isNull();
        assertThat(map.model.getNumberOfChangesSinceLastSave()).isEqualTo(changes);
        assertThat(map.view.getRoot().getNode()).isSameAs(branch);
    }

    @Test
    public void exportsVisibleDetailsFromHeadlessView() throws Exception {
        NodeModel leaf = map.add(map.model.getRootNode(), "node with details", false);
        map.details(leaf, "stored details");
        ZoomableLabel details = (ZoomableLabel) map.node(leaf).getContent(NodeView.DETAIL_VIEWER_POSITION);
        details.setText("visible details");
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("details.html");
        assertThat(map.view.isDisplayable()).isFalse();

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        String html = read(output);
        JsonObject record = node(DynamicSvgDocumentTest.manifest(html), leaf);
        assertThat(record.get("artwork").getAsString()).contains("node with details", "visible details");
        assertThat(record.get("searchText").getAsString()).isEqualTo("node with details\nvisible details");
        assertThat(html).doesNotContain("stored details");
    }

    @Test
    public void omitsDetailsThatAreNotDisplayed() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel hidden = map.add(root, "first node label", false);
        String hiddenDetails = "HIDDEN_DETAIL_TEXT";
        hidden.addExtension(new DetailModel("plain", hiddenDetails, hiddenDetails, true));
        NodeModel invisible = map.add(root, "second node label", false);
        String invisibleDetails = "INVISIBLE_DETAIL_TEXT";
        map.details(invisible, invisibleDetails);
        map.node(invisible).getContent(NodeView.DETAIL_VIEWER_POSITION).setVisible(false);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("details-not-displayed.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        String html = read(output);
        JsonObject manifest = DynamicSvgDocumentTest.manifest(html);
        for (NodeModel target : Arrays.asList(hidden, invisible)) {
            JsonObject record = node(manifest, target);
            assertThat(record.get("searchText").getAsString()).isEqualTo(target.getText());
            assertThat(record.get("artwork").getAsString()).contains(target.getText());
        }
        assertThat(html).doesNotContain(hiddenDetails, invisibleDetails);
    }

    @Test
    public void exportsNotesWithoutChangingShowNotesInMap() throws Exception {
        NodeModel branch = map.add(map.model.getRootNode(), "folded branch", true);
        NodeModel leaf = map.add(branch, "note owner", false);
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        String note = "<html><body><b>Inline note marker</b></body></html>";
        map.attach();
        map.onEdt(() -> { map.detailsAndNotes(leaf, font, "Details", null, note); return null; });
        IExportEngine engine = registeredEngine();

        Path off = temporary.getRoot().toPath().resolve("notes-off.html");
        export(engine, off);

        JsonObject offLeaf = node(DynamicSvgDocumentTest.manifest(read(off)), leaf);
        assertThat(offLeaf.get("noteHtml").getAsString()).contains("<b>Inline note marker</b>");
        assertThat(offLeaf.get("artwork").getAsString()).contains("Details").doesNotContain("Inline note marker");
        assertThat(map.node(branch).isFolded()).isTrue();
        assertThat(map.view.getNoteFont()).isNull();

        map.onEdt(() -> { map.detailsAndNotes(leaf, font, "Details", font, note); return null; });
        Path on = temporary.getRoot().toPath().resolve("notes-on.html");
        export(engine, on);

        assertThat(errors).isEmpty();
        JsonObject onLeaf = node(DynamicSvgDocumentTest.manifest(read(on)), leaf);
        assertThat(onLeaf.get("noteHtml")).isEqualTo(offLeaf.get("noteHtml"));
        assertThat(onLeaf.get("artwork").getAsString()).contains("Details", "Inline note marker");
        assertThat(map.node(branch).isFolded()).isTrue();
        assertThat(map.view.getNoteFont()).isEqualTo(font);
    }

    @Test
    public void omitsNotesOutsideTheExportScope() throws Exception {
        NodeModel hidden = map.add(map.model.getRootNode(), "hidden parent", false);
        NodeModel included = map.add(hidden, "included child", false);
        NodeModel excluded = map.add(hidden, "excluded child", false);
        hidden.addExtension(new NoteModel("plain", "Private parent note", null));
        excluded.addExtension(new NoteModel("plain", "Private excluded note", null));
        included.addExtension(new NoteModel("plain", "   ", null));
        map.attach();
        map.filter(new Filter(node -> node == included, false, false, false, false, Filter.FilteredElement.NODE, null));
        Path output = temporary.getRoot().toPath().resolve("scoped-notes.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        String html = read(output);
        assertThat(html).doesNotContain("Private parent note", "Private excluded note");
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);
        assertThat(node(payload, hidden).get("contentVisible").getAsBoolean()).isFalse();
        assertThat(node(payload, hidden).get("noteHtml").isJsonNull()).isTrue();
        assertThat(node(payload, included).get("noteHtml").isJsonNull()).isTrue();
        assertThat(node(payload, included).get("noteImageText").isJsonNull()).isTrue();
    }

    @Test
    public void reportsNoteRenderingErrorsWithoutFailingTheExport() throws Exception {
        NodeModel failing = map.add(map.model.getRootNode(), "note owner", false);
        NodeModel sibling = map.add(map.model.getRootNode(), "other node", false);
        NoteModel note = new NoteModel("plain", "example note", null);
        failing.addExtension(note);
        TextController text = map.mode.getExtension(TextController.class);
        TransformationException failure = new TransformationException(new IllegalArgumentException("Invalid note formula"));
        List<Exception> noteFailures = new ArrayList<>();
        ExportDynamicSvg uut = new ExportDynamicSvg((message, cause) -> {
            throw new AssertionError(message, cause);
        }, noteFailures::add);
        when(text.getTransformedObject(eq(failing), eq(note), eq("example note"), any()))
                .thenThrow(failure);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("note-error.html");

        map.onEdt(() -> {
            uut.export(Collections.singletonList(map.model.getRootNode()), output.toFile());
            return null;
        });

        assertThat(noteFailures).containsExactly(failure);
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        assertThat(node(payload, failing).get("noteHtml").getAsString()).contains("Invalid note formula");
        assertThat(node(payload, sibling).get("label").getAsString()).isEqualTo("other node");
    }

    @Test
    public void exportsRoundedZoomBeforeArtworkCapture() throws Exception {
        map.onEdt(() -> { map.view.setZoom(1.496f); return null; });
        Path output = temporary.getRoot().toPath().resolve("zoom.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(DynamicSvgDocumentTest.manifest(read(output)).get("zoomPercent").getAsInt()).isEqualTo(150);
        assertThat(map.onEdt(() -> map.view.getZoom())).isEqualTo(1.496f);
    }

    @Test
    public void exportsMapBackgroundColorWithOpacity() throws Exception {
        map.onEdt(() -> { map.view.setBackground(new Color(0x12, 0x34, 0xab, 0x66)); return null; });
        Path output = temporary.getRoot().toPath().resolve("background.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(DynamicSvgDocumentTest.manifest(read(output)).get("mapBackgroundColor").getAsString())
                .isEqualTo("#1234ab66");
    }

    @Test
    public void exportsTheCurrentNotePanelPosition() throws Exception {
        IExportEngine engine = registeredEngine();
        Path output = temporary.getRoot().toPath().resolve("note-position.html");

        for (String position : Arrays.asList("top", "left", "right", "bottom", null, "unsupported")) {
            when(map.resources.getProperty("note_location")).thenReturn(position);

            export(engine, output);

            assertThat(errors).isEmpty();
            String expected = position == null || "unsupported".equals(position) ? "bottom" : position;
            assertThat(DynamicSvgDocumentTest.manifest(read(output)).get("notePanelPosition").getAsString())
                    .as("export for note_location=%s", position).isEqualTo(expected);
        }
    }

    @Test
    public void exportsPaintedLinkIconBounds() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel withIcon = map.add(root, "linked with icon", false);
        NodeModel withoutIcon = map.add(root, "linked without icon", false);
        NodeModel hidden = map.add(root, "filtered linked ancestor", false);
        NodeModel visibleDescendant = map.add(hidden, "visible descendant", false);
        for (NodeModel linked : Arrays.asList(withIcon, withoutIcon, hidden))
            map.hyperlink(linked, "linked.html");
        map.attach();
        map.filter(new Filter(node -> node != hidden, false, false, false, false, Filter.FilteredElement.NODE, null));
        Rectangle2D painted = map.onEdt(() -> {
            map.linkIcon(hidden);
            return map.linkIcon(withIcon);
        });
        Path output = temporary.getRoot().toPath().resolve("link-icons.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        JsonObject bounds = node(payload, withIcon).getAsJsonObject("linkIconBounds");
        assertThat(painted.isEmpty()).isFalse();
        assertThat(bounds.get("x").getAsDouble()).isCloseTo(painted.getX(), within(0.001));
        assertThat(bounds.get("y").getAsDouble()).isCloseTo(painted.getY(), within(0.001));
        assertThat(bounds.get("width").getAsDouble()).isCloseTo(painted.getWidth(), within(0.001));
        assertThat(bounds.get("height").getAsDouble()).isCloseTo(painted.getHeight(), within(0.001));
        for (NodeModel withoutBounds : Arrays.asList(root, withoutIcon, hidden, visibleDescendant))
            assertThat(node(payload, withoutBounds).get("linkIconBounds").isJsonNull()).as(withoutBounds.getText()).isTrue();
        assertThat(node(payload, withoutIcon).get("linkHref").getAsString()).isEqualTo("linked.html");
        assertThat(node(payload, hidden).get("contentVisible").getAsBoolean()).isFalse();
    }

    @Test
    public void rewritesLinksToOtherLocalMaps() throws Exception {
        Path directory = temporary.getRoot().toPath();
        map.model.setURL(directory.resolve("maps/Source.mm").toUri().toURL());
        Path output = Files.createDirectory(directory.resolve("exports")).resolve("Source.html");
        Path otherMap = directory.resolve("maps/Other #map.mm");
        String absoluteMapUri = otherMap.toUri().toString();
        String suffix = "?value=one%26two#%49D_42";
        String freeplaneLink = new FreeplaneUriConverter().freeplaneUriForFile(absoluteMapUri + suffix);
        String relativeExport = "../maps/Other%20%23map.html";
        Map<String, String> destinations = new LinkedHashMap<>();
        destinations.put("other.mm", "other.html");
        destinations.put("../details/Task%20list.MM?version=1#ID_42", "../details/Task%20list.html?version=1#ID_42");
        destinations.put(absoluteMapUri, relativeExport);
        destinations.put(absoluteMapUri + "#ID_42", relativeExport + "#ID_42");
        destinations.put(otherMap.toUri().getRawPath() + "#ID_42", relativeExport + "#ID_42");
        destinations.put(freeplaneLink, relativeExport + suffix);
        Map<String, NodeModel> linked = addLinkedNodes(destinations.keySet());
        map.attach();

        export(registeredEngine(), output);

        JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
        destinations.forEach((original, expected) -> {
            NodeModel source = linked.get(original);
            assertThat(node(manifest, source).get("linkHref").getAsString()).as(original).isEqualTo(expected);
            assertThat(NodeLinks.getLinkAsString(source)).isEqualTo(original);
        });
    }

    @Test
    public void keepsAbsoluteHtmlLinkWhenRelativePathIsUnavailable() throws Exception {
        String suffix = "?view=compact#ID_42";
        String otherMap = "file://map-server.test/share/Other%20map.mm" + suffix;
        String freeplaneLink = new FreeplaneUriConverter().freeplaneUriForFile(otherMap);
        Map<String, NodeModel> linked = addLinkedNodes(Arrays.asList(otherMap, freeplaneLink));
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("map.html");

        export(registeredEngine(), output);

        JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
        linked.forEach((original, source) ->
                assertThat(node(manifest, source).get("linkHref").getAsString())
                        .as(original).isEqualTo("file://map-server.test/share/Other%20map.html" + suffix));
    }

    @Test
    public void keepsOtherLinkDestinationsUnchanged() throws Exception {
        Path directory = temporary.getRoot().toPath();
        Path sourceMap = directory.resolve("Current map.mm");
        map.model.setURL(sourceMap.toUri().toURL());
        NodeModel target = map.add(map.model.getRootNode(), "same-map target", false);
        String fragment = "#" + target.getID();
        FreeplaneUriConverter freeplane = new FreeplaneUriConverter();
        Map<String, NodeModel> linked = addLinkedNodes(Arrays.asList(
                fragment, "nested/../Current%20map.mm" + fragment, sourceMap.toUri() + fragment,
                freeplane.freeplaneUriForFile(sourceMap.toUri() + fragment),
                "http://example.test/other.mm", "https://example.test/other.mm" + fragment,
                "//example.test/other.mm", "custom://host/other.mm", "custom:other.mm",
                "freeplane:/other.mm", "freeplane:/%20//",
                freeplane.freeplaneUriForFile(directory.resolve("readme.txt").toUri().toString()),
                "notes.mm/readme.txt?download=other.mm#other.mm"));
        map.attach();
        Path output = directory.resolve("exported.html");

        export(registeredEngine(), output);

        JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
        linked.forEach((original, source) ->
                assertThat(node(manifest, source).get("linkHref").getAsString()).as(original).isEqualTo(original));
    }

    private Map<String, NodeModel> addLinkedNodes(Iterable<String> links) {
        Map<String, NodeModel> linked = new LinkedHashMap<>();
        for (String href : links) {
            NodeModel source = map.add(map.model.getRootNode(), "linked node", false);
            map.hyperlink(source, href);
            linked.put(href, source);
        }
        return linked;
    }

    @Test
    public void doesNotSerializeFilteredOutContent() throws Exception {
        NodeModel ancestor = map.add(map.model.getRootNode(), "EXCLUDED_ANCESTOR_TEXT", true);
        NodeModel matching = map.add(ancestor, "included leaf", false);
        NodeModel excluded = map.add(ancestor, "EXCLUDED_LEAF_TEXT", false);
        map.hyperlink(ancestor, "private:EXCLUDED_ANCESTOR_LINK");
        map.details(ancestor, "EXCLUDED_ANCESTOR_DETAIL");
        map.details(excluded, "EXCLUDED_LEAF_DETAIL");
        map.attach();
        map.filter(new Filter(node -> node == matching, false, false, false, false, Filter.FilteredElement.NODE, null));
        Path output = temporary.getRoot().toPath().resolve("filtered.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(read(output)).doesNotContain("EXCLUDED_");
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        JsonObject path = node(payload, ancestor);
        assertThat(path.get("contentVisible").getAsBoolean()).isFalse();
        assertThat(path.get("artwork").getAsString()).isEmpty();
        assertThat(path.get("searchText").getAsString()).isEmpty();
        assertThat(path.get("linkHref").isJsonNull()).isTrue();
        assertThat(payload.getAsJsonArray("nodes")).hasSize(3);
    }

    @Test
    public void exportsResolvedEdgeColorsPerNode() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel branch = map.add(root, "branch", true);
        NodeModel leaf = map.add(branch, "leaf", false);
        map.addFirstGroupNode(root, "");
        map.add(root, "member", false);
        NodeModel summary = map.addSummaryNode(root, "summary");
        EdgeController edges = mock(EdgeController.class);
        when(map.mode.getExtension(EdgeController.class)).thenReturn(edges);
        when(edges.areEdgeColorsAvailable(map.model)).thenReturn(true);
        when(edges.getEdgeColor(map.model, 1)).thenReturn(new Color(0x12, 0x34, 0xab, 0x66));
        map.setEdgeColorRule(branch, EdgeController.Rules.BY_BRANCH);
        map.setEdgeColorRule(leaf, EdgeController.Rules.BY_PARENT);
        map.setEdgeColor(summary, Color.RED);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("edge-colors.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        assertThat(node(payload, branch).get("edgeColor").getAsString()).isEqualTo("#1234ab66");
        assertThat(node(payload, leaf).get("edgeColor").getAsString()).isEqualTo("#1234ab66");
        assertThat(node(payload, summary).get("edgeColor").getAsString()).isEqualTo("#ff0000ff");
    }

    @Test
    public void exportsAllConnectorShapesWithoutWarnings() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel source = map.add(root, "source", false);
        NodeModel target = map.add(root, "target", false);
        NodeModel self = map.add(root, "same endpoint", false);
        ConnectorModel curve = map.connect(source, target, ConnectorShape.CUBIC_CURVE);
        ConnectorModel line = map.connect(target, source, ConnectorShape.LINE);
        ConnectorModel selfLine = map.connect(source, source, ConnectorShape.LINE);
        ConnectorModel linearPath = map.connect(target, self, ConnectorShape.LINEAR_PATH);
        ConnectorModel edge = map.connect(source, self, ConnectorShape.EDGE_LIKE);
        ConnectorModel selfEdge = map.connect(self, self, ConnectorShape.EDGE_LIKE);
        map.setEdgeColor(self, new Color(100, 150, 200, 102));
        when(map.links.getWidth(line)).thenReturn(5);
        when(map.links.getDashArray(line)).thenReturn(new int[]{3, 7});
        when(map.links.getOpacity(line)).thenReturn(123);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("all-connectors.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        JsonArray links = DynamicSvgDocumentTest.manifest(read(output)).getAsJsonArray("links");
        assertThat(links).hasSize(6);
        JsonObject curveGeometry = link(links, curve, ConnectorShape.CUBIC_CURVE).getAsJsonObject("geometry");
        assertThat(curveGeometry.keySet()).contains("sourceControl", "targetControl");
        JsonObject lineLink = link(links, line, ConnectorShape.LINE);
        JsonObject lineGeometry = lineLink.getAsJsonObject("geometry");
        assertThat(lineGeometry.keySet()).doesNotContain("sourceControl", "targetControl", "sourceBend", "targetBend");
        assertThat(lineGeometry.get("strokeWidth").getAsDouble()).isEqualTo(5);
        assertThat(lineGeometry.getAsJsonArray("strokeDash").asList().stream().map(JsonElement::getAsFloat))
                .containsExactly(3 * UITools.FONT_SCALE_FACTOR, 7 * UITools.FONT_SCALE_FACTOR);
        assertThat(lineLink.getAsJsonObject("resolved").get("alpha").getAsInt()).isEqualTo(123);
        JsonObject selfLineGeometry = link(links, selfLine, ConnectorShape.LINE).getAsJsonObject("geometry");
        assertThat(selfLineGeometry.get("targetAnchor")).isNotEqualTo(selfLineGeometry.get("sourceAnchor"));
        assertThat(selfLineGeometry.getAsJsonArray("arrowPolygons")).hasSize(2);
        JsonObject linearGeometry = link(links, linearPath, ConnectorShape.LINEAR_PATH).getAsJsonObject("geometry");
        assertThat(linearGeometry.keySet()).contains("sourceBend", "targetBend").doesNotContain("sourceControl", "targetControl");
        JsonObject edgeLink = link(links, edge, ConnectorShape.EDGE_LIKE);
        assertThat(edgeLink.get("geometry").isJsonNull()).isTrue();
        assertThat(edgeLink.getAsJsonObject("resolved").get("color").getAsString()).isEqualTo("#46698c");
        assertThat(edgeLink.getAsJsonObject("resolved").get("alpha").getAsInt()).isEqualTo(102);
        JsonObject selfEdgeLink = link(links, selfEdge, ConnectorShape.CUBIC_CURVE);
        assertThat(selfEdgeLink.getAsJsonObject("geometry").keySet()).contains("sourceControl", "targetControl");
        assertThat(selfEdgeLink.getAsJsonObject("resolved").get("color").getAsString()).isEqualTo("#0000ff");
        assertThat(selfEdgeLink.getAsJsonObject("resolved").get("alpha").getAsInt()).isEqualTo(200);
        for (ConnectorModel connector : Arrays.asList(curve, line, selfLine, linearPath, edge, selfEdge)) {
            assertThat(connector.getStartInclination()).isEqualTo(new Point(60, 20));
            assertThat(connector.getEndInclination()).isEqualTo(new Point(60, -20));
        }
        assertThat(selfEdge.getShape()).contains(ConnectorShape.EDGE_LIKE);
        assertThat(selfLine.getShape()).contains(ConnectorShape.LINE);
    }

    private static JsonObject link(JsonArray links, ConnectorModel connector, ConnectorShape shape) {
        JsonObject link = links.asList().stream().map(JsonElement::getAsJsonObject)
                .filter(record -> record.get("sourceId").getAsString().equals(connector.getSource().getID())
                        && record.get("targetId").getAsString().equals(connector.getTarget().getID()))
                .findFirst().orElseThrow(AssertionError::new);
        assertThat(link.getAsJsonObject("resolved").get("shape").getAsString()).isEqualTo(shape.name());
        return link;
    }

    @Test
    public void keepsLevel1BracketsWhenOmittingASummaryOfSummaryGroups() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel firstStart = map.addFirstGroupNode(root, "");
        NodeModel leftStart = map.addFirstGroupNode(root, "");
        NodeModel firstMember = map.add(root, "first member", true);
        map.add(firstMember, "folded descendant", false);
        NodeModel firstSummary = map.addSummaryNode(root, "first label");
        firstSummary.addExtension(FirstGroupNodeFlag.FIRST_GROUP);
        NodeModel leftMember = map.add(root, "left member", false);
        NodeModel secondStart = map.addFirstGroupNode(root, "");
        NodeModel secondMember = map.add(root, "second member", false);
        NodeModel secondSummary = map.addSummaryNode(root, "second label");
        NodeModel higherSummary = map.addSummaryNode(root, "higher-level label");
        NodeModel leftSummary = map.addSummaryNode(root, "left label");
        for (NodeModel left : new NodeModel[]{leftStart, leftMember, leftSummary})
            left.setSide(Side.TOP_OR_LEFT);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("summaries.html");

        export(registeredEngine(), output, () -> {
            assertThat(output).isRegularFile();
            assertThat(map.view.getRoot().getNode()).isSameAs(root);
            assertThat(map.node(firstMember).isFolded()).isTrue();
            verify(map.display).setWaitingCursor(false);
        });

        assertThat(errors).isEmpty();
        assertThat(warnings).containsExactly("Dynamic SVG (HTML) was exported without summary brackets at these nodes: " + higherSummary.getID());
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        JsonArray summaries = payload.getAsJsonArray("summaries");
        assertThat(summaries).hasSize(3);
        assertSummaryMembers(summaries, firstSummary, firstStart, firstMember);
        assertSummaryMembers(summaries, secondSummary, secondStart, secondMember);
        assertSummaryMembers(summaries, leftSummary, leftStart, leftMember);
        JsonObject label = node(payload, higherSummary.getChildAt(0));
        assertThat(label.get("parentId").getAsString()).isEqualTo(higherSummary.getID());
        assertThat(label.get("label").getAsString()).isEqualTo("higher-level label");
        assertThat(read(output)).doesNotContain("was exported without summary brackets");
    }

    @Test
    public void omitsBracketsWithMissingStartMarkers() throws Exception {
        NodeModel root = map.model.getRootNode();
        map.add(root, "first malformed member", false);
        NodeModel first = map.addSummaryNode(root, "first malformed label");
        map.add(root, "second malformed member", false);
        NodeModel second = map.addSummaryNode(root, "second malformed label");
        NodeModel excludedMember = map.add(root, "EXCLUDED_MEMBER", false);
        NodeModel excluded = map.addSummaryNode(root, "EXCLUDED_SUMMARY");
        NodeModel start = map.addFirstGroupNode(root, "");
        NodeModel member = map.add(root, "valid member", false);
        NodeModel valid = map.addSummaryNode(root, "valid label");
        map.attach();
        map.filter(new Filter(candidate -> candidate != excludedMember && candidate != excluded.getChildAt(0),
                false, false, false, false, Filter.FilteredElement.NODE, null));
        Path output = temporary.getRoot().toPath().resolve("missing-starts.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(warnings).containsExactly("Dynamic SVG (HTML) was exported without summary brackets at these nodes: "
                + first.getID() + ", " + second.getID());
        String html = read(output);
        assertThat(html).contains("first malformed member", "second malformed member", "first malformed label", "second malformed label")
                .doesNotContain("EXCLUDED_", excluded.getID(), excludedMember.getID());
        JsonArray summaries = DynamicSvgDocumentTest.manifest(html).getAsJsonArray("summaries");
        assertThat(summaries).hasSize(1);
        assertSummaryMembers(summaries, valid, start, member);
    }

    @Test
    public void keepsContentOnTheFirstGroupNode() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel start = map.addFirstGroupNode(root, "visible group start");
        NodeModel member = map.add(root, "following member", false);
        NodeModel summary = map.addSummaryNode(root, "label");
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("visible-start.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        assertSummaryMembers(payload.getAsJsonArray("summaries"), summary, start, start, member);
        assertThat(node(payload, start).get("label").getAsString()).isEqualTo("visible group start");
    }

    @Test
    public void exportsFoldedEmptySummaryHelpersWithoutArtwork() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel start = map.addFirstGroupNode(root, "");
        start.setFolded(true);
        NodeModel member = map.add(root, "member", false);
        NodeModel marker = map.addSummaryNode(root, "summary label");
        marker.setFolded(true);
        NodeModel label = marker.getChildAt(0);
        NodeModel retainedChild = map.addFirstGroupNode(marker, "");
        retainedChild.setFolded(true);
        NodeModel unusedStart = map.addFirstGroupNode(label, "");
        unusedStart.setFolded(true);
        NodeModel otherBranch = map.add(root, "other branch", false);
        NodeModel textMarker = map.addSummaryNode(otherBranch, "child of marker with text");
        textMarker.setUserObject("marker with text");
        textMarker.setFolded(true);
        map.attach();
        Path output = temporary.getRoot().toPath().resolve("folded-helpers.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        for (NodeModel helper : Arrays.asList(start, marker, retainedChild)) {
            JsonObject record = node(payload, helper);
            assertThat(record.get("contentVisible").getAsBoolean()).as("visible content of %s", helper.getID()).isFalse();
            assertThat(record.get("summaryHelper").getAsBoolean()).isTrue();
            assertThat(record.get("alwaysUnfolded").getAsBoolean()).isTrue();
            assertThat(record.get("collapsed").getAsBoolean()).isFalse();
            assertThat(record.get("artwork").getAsString()).isEmpty();
            assertThat(record.get("label").getAsString()).isEmpty();
            assertThat(record.get("searchText").getAsString()).isEmpty();
            assertThat(record.get("width").getAsInt()).isZero();
            assertThat(record.get("height").getAsInt()).isZero();
            assertThat(record.get("linkHref").isJsonNull()).isTrue();
            assertThat(helper.isFolded()).isTrue();
            assertThat(map.node(helper).isFolded()).isTrue();
        }
        JsonArray summaries = payload.getAsJsonArray("summaries");
        assertSummaryMembers(summaries, marker, start, member);
        assertThat(summaries.asList()).singleElement().satisfies(summary -> {
            assertThat(summary.getAsJsonObject().getAsJsonArray("summaryChildIds").asList())
                    .map(JsonElement::getAsString).containsExactly(label.getID(), retainedChild.getID());
        });
        assertThat(payload.getAsJsonArray("nodes").asList()).map(record -> record.getAsJsonObject().get("id").getAsString())
                .doesNotContain(unusedStart.getID());
        assertThat(node(payload, label).get("parentId").getAsString()).isEqualTo(marker.getID());
        assertThat(node(payload, label).get("searchText").getAsString()).isEqualTo("summary label");
        JsonObject textRecord = node(payload, textMarker);
        assertThat(textRecord.get("summaryHelper").getAsBoolean()).isFalse();
        assertThat(textRecord.get("collapsed").getAsBoolean()).isTrue();
        assertThat(textRecord.get("alwaysUnfolded").getAsBoolean()).isFalse();
        assertThat(textRecord.get("artwork").getAsString()).contains("marker with text");
        assertThat(textRecord.get("searchText").getAsString()).isEqualTo("marker with text");
    }

    @Test
    public void exportsOutlineViewWithoutSummaryBracketsOrWarning() throws Exception {
        NodeModel root = map.model.getRootNode();
        map.addFirstGroupNode(root, "");
        NodeModel supported = map.add(root, "supported group member", true);
        NodeModel descendant = map.add(supported, "folded descendant", false);
        map.addSummaryNode(root, "supported label");
        map.add(root, "malformed group member", false);
        map.addSummaryNode(root, "malformed label");
        map.attach();
        map.useOutlineView();
        Path output = temporary.getRoot().toPath().resolve("outline.html");

        export(registeredEngine(), output);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        String html = read(output);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);
        assertThat(payload.getAsJsonArray("summaries")).isEmpty();
        assertThat(html).contains("supported label", "malformed label", "supported group member", "malformed group member");
        assertThat(node(payload, supported).get("collapsed").getAsBoolean()).isTrue();
        assertThat(node(payload, descendant).get("parentId").getAsString()).isEqualTo(supported.getID());
        assertThat(map.view.getLayoutType()).isEqualTo(MapViewLayout.OUTLINE);
        assertThat(map.node(supported).isFolded()).isTrue();
    }

    @Test
    public void retainsFilteredSummaryContentAndInScopeConnectors() throws Exception {
        NodeModel root = map.add(map.model.getRootNode(), "current root", false);
        NodeModel outsideSummary = map.add(map.model.getRootNode(), "", false);
        outsideSummary.addExtension(SummaryNodeFlag.SUMMARY);
        map.add(outsideSummary, "EXCLUDED unsupported summary", false);
        NodeModel start = map.add(root, "", false);
        start.addExtension(FirstGroupNodeFlag.FIRST_GROUP);
        NodeModel member = map.add(root, "included member", false);
        NodeModel omitted = map.add(root, "omitted member", false);
        NodeModel summary = map.add(root, "", false);
        summary.addExtension(SummaryNodeFlag.SUMMARY);
        NodeModel label = map.add(summary, "included summary", false);
        map.connect(member, label);
        ConnectorModel excludedConnector = map.connect(omitted, member);
        ConnectorModel outsideConnector = map.connect(member, outsideSummary);
        when(map.links.getShape(excludedConnector)).thenReturn(ConnectorShape.LINE);
        when(map.links.getShape(outsideConnector)).thenReturn(ConnectorShape.EDGE_LIKE);
        map.attach();
        map.narrowRoot(root);
        IExportEngine engine = registeredEngine();
        for (Filter.FilteredElement element : Filter.FilteredElement.values()) {
            map.filter(new Filter(node -> node == member || node == label, false, false, false, false, element, null));
            Path output = temporary.getRoot().toPath().resolve("summary-" + element + ".html");
            errors.clear();

            export(engine, output);

            assertThat(errors).isEmpty();
            assertThat(warnings).isEmpty();
            JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
            JsonArray summaries = payload.getAsJsonArray("summaries");
            assertThat(summaries).hasSize(1);
            if (element == Filter.FilteredElement.CONNECTOR)
                assertSummaryMembers(summaries, summary, start, member, omitted);
            else
                assertSummaryMembers(summaries, summary, start, member);
            assertThat(payload.getAsJsonArray("links")).hasSize(1);
            assertThat(read(output)).doesNotContain("EXCLUDED unsupported summary", outsideSummary.getID());
            if (element != Filter.FilteredElement.CONNECTOR) assertThat(read(output)).doesNotContain("omitted member");
        }
        map.filter(new Filter(node -> node == label, false, false, false, false, Filter.FilteredElement.NODE, null));
        Path output = temporary.getRoot().toPath().resolve("summary-without-members.html");
        errors.clear();

        export(engine, output);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        JsonObject payload = DynamicSvgDocumentTest.manifest(read(output));
        assertThat(payload.getAsJsonArray("summaries")).isEmpty();
        assertThat(payload.getAsJsonArray("links")).isEmpty();
        assertThat(read(output)).contains("included summary").doesNotContain("included member", "omitted member", start.getID());

        map.filter(new Filter(candidate -> candidate == member, false, false, false, false, Filter.FilteredElement.NODE, null));
        Path noLabels = temporary.getRoot().toPath().resolve("summary-without-labels.html");
        export(engine, noLabels);

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        assertThat(DynamicSvgDocumentTest.manifest(read(noLabels)).getAsJsonArray("summaries")).isEmpty();
        assertThat(read(noLabels)).contains("included member").doesNotContain("included summary", label.getID());
    }

    @Test
    public void leavesDestinationUnchangedWhenCaptureFails() throws Exception {
        NodeModel parent = map.add(map.model.getRootNode(), "parent", true);
        map.add(parent, "leaf", false);
        map.attach();
        map.icon(parent, new Icon() {
            public int getIconWidth() { return 16; }
            public int getIconHeight() { return 16; }
            public void paintIcon(Component component, Graphics graphics, int x, int y) { throw new IllegalStateException("native painter failed"); }
        });
        Path output = temporary.newFile("preserved.html").toPath();
        Files.write(output, new byte[]{4, 5, 6});

        export(registeredEngine(), output);
        map.flush();

        assertThat(errors).singleElement().asString().contains("native painter failed");
        assertThat(Files.readAllBytes(output)).containsExactly(4, 5, 6);
        assertThat(map.node(parent).isFolded()).isTrue();
        assertThat(temporary.getRoot().list()).containsExactly("preserved.html");
        verify(map.display).setWaitingCursor(false);
    }

    @Test
    public void reportsWriteFailureWithoutReportingSuccess() throws Exception {
        NodeModel root = map.model.getRootNode();
        map.add(root, "member without a start marker", false);
        map.addSummaryNode(root, "label without a bracket");
        map.attach();
        Path output = temporary.newFile("preserved.html").toPath();
        Files.write(output, new byte[]{7, 8, 9});
        IExportEngine engine = registeredEngine();
        for (String failedOperation : new String[]{"write", "move"}) {
            errors.clear();
            map.onEdt(() -> {
                try (MockedStatic<UITools> dialogs = dialogs(); MockedStatic<Files> files = mockStatic(Files.class, call -> {
                    if (call.getMethod().getName().equals(failedOperation)) {
                        if (failedOperation.equals("move"))
                            throw new AtomicMoveNotSupportedException("temporary", "destination", "test filesystem");
                        throw new IOException("test filesystem write failed");
                    }
                    return call.callRealMethod();
                })) {
                    engine.export(Collections.singletonList(map.model.getRootNode()), output.toFile());
                }
                return null;
            });

            assertThat(errors).singleElement().asString().contains("test filesystem");
            assertThat(warnings).isEmpty();
            assertThat(Files.readAllBytes(output)).containsExactly(7, 8, 9);
            assertThat(temporary.getRoot().list()).containsExactly("preserved.html");
        }
        verify(map.display, times(2)).setWaitingCursor(false);
    }

    @Test
    public void sharesPathsForLogicalFontsWithoutExportingExcludedContent() throws Exception {
        map.model.getRootNode().setUserObject("aaa");
        NodeModel included = map.add(map.model.getRootNode(), "aaa", false);
        NodeModel excluded = map.add(map.model.getRootNode(), "EXCLUDED_Z", false);
        map.attach();
        map.filter(new Filter(node -> node != excluded, false, false, false, false, Filter.FilteredElement.NODE, null));
        IExportEngine engine = registeredEngine();
        Path output = temporary.getRoot().toPath().resolve("fonts.html");
        for (SvgTextOutput mode : Arrays.asList(SvgTextOutput.EMBED_FONTS, SvgTextOutput.CONVERT_TEXT_TO_SHAPES)) {
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(mode.name());
            map.onEdt(() -> {
                try (MockedStatic<UITools> dialogs = dialogs();
                        MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery()) {
                    engine.export(Collections.singletonList(map.model.getRootNode()), output.toFile());
                }
                return null;
            });
            assertThat(errors).as("%s errors", mode).isEmpty();
            JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
            assertThat(manifest.getAsJsonArray("fontFaces")).isEmpty();
            assertThat(manifest.getAsJsonArray("glyphPaths")).hasSize(1);
            JsonObject node = node(manifest, included);
            assertThat(node.get("searchText").getAsString()).isEqualTo("aaa");
            assertThat(node.get("artwork").getAsString()).contains("#export-glyph-0").doesNotContain("<text");
            assertThat(read(output)).doesNotContain("EXCLUDED_Z", excluded.getID());
            assertThat(warnings).isEmpty();
        }
    }

    private void export(IExportEngine engine, Path output) throws Exception {
        export(engine, output, () -> {});
    }

    private void export(IExportEngine engine, Path output, Runnable onWarning) throws Exception {
        map.onEdt(() -> {
            try (MockedStatic<UITools> dialogs = dialogs(onWarning)) {
                engine.export(Collections.singletonList(map.model.getRootNode()), output.toFile());
            }
            return null;
        });
    }

    private MockedStatic<UITools> dialogs() {
        return dialogs(() -> {});
    }

    private MockedStatic<UITools> dialogs(Runnable onWarning) {
        return mockStatic(UITools.class, call -> {
            if (call.getMethod().getName().equals("errorMessage")) { errors.add(String.valueOf(call.getArguments()[0])); return null; }
            if (call.getMethod().getName().equals("showMessage")) {
                assertThat(call.getArguments()[1]).isEqualTo(JOptionPane.WARNING_MESSAGE);
                warnings.add(String.valueOf(call.getArguments()[0]));
                onWarning.run();
                return null;
            }
            return call.callRealMethod();
        });
    }

    private void assertSummaryMembers(JsonArray summaries, NodeModel marker, NodeModel start, NodeModel... members) {
        assertThat(summaries.asList()).map(JsonElement::getAsJsonObject)
                .filteredOn(summary -> summary.get("markerId").getAsString().equals(marker.getID()))
                .singleElement().satisfies(summary -> {
                    assertThat(summary.get("startMarkerId").getAsString()).isEqualTo(start.getID());
                    assertThat(summary.getAsJsonArray("memberIds").asList()).map(JsonElement::getAsString)
                            .containsExactly(Arrays.stream(members).map(NodeModel::getID).toArray(String[]::new));
                });
    }

    private IExportEngine registeredEngine() throws Exception {
        return SvgPluginTestInstallation.installExports(map).values().stream()
                .filter(ExportDynamicSvg.class::isInstance).findFirst().get();
    }

    private JsonObject node(JsonObject payload, NodeModel model) {
        return payload.getAsJsonArray("nodes").asList().stream().map(element -> element.getAsJsonObject())
                .filter(node -> node.get("id").getAsString().equals(model.getID())).findFirst().get();
    }

    private String read(Path file) throws Exception { return new String(Files.readAllBytes(file), StandardCharsets.UTF_8); }
}
