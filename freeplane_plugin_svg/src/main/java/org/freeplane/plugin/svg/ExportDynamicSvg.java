// SPDX-License-Identifier: GPL-2.0-or-later
// Adapted from shlomiv/freeplane-interactive-html; see dynamic-svg-NOTICE.txt.
package org.freeplane.plugin.svg;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.StringWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.batik.svggen.SVGGraphics2DIOException;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.ColorUtils;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.Hyperlink;
import org.freeplane.core.util.LogUtils;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.export.mindmapmode.ExportController;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.link.ArrowType;
import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.link.NodeLinkModel;
import org.freeplane.features.link.NodeLinks;
import org.freeplane.features.map.AlwaysUnfoldedNode;
import org.freeplane.features.map.EncryptionModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.SummaryLevels;
import org.freeplane.features.map.SummaryNode;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.features.text.TransformationException;
import org.freeplane.features.url.UrlManager;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.ZoomableLabel;
import org.freeplane.view.swing.map.link.ConnectorView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

final class ExportDynamicSvg extends ExportVectorGraphic {
    private static final String FREEPLANE_FILE_PATH_PREFIX = "/%20";

    private final BiConsumer<String, Exception> onFailure;
    private final Consumer<Exception> onNoteFailure;

    ExportDynamicSvg() {
        this((message, failure) -> UITools.errorMessage(message), failure -> LogUtils.warn(failure.getMessage()));
    }

    ExportDynamicSvg(BiConsumer<String, Exception> onFailure, Consumer<Exception> onNoteFailure) {
        this.onFailure = onFailure;
        this.onNoteFailure = onNoteFailure;
    }

    @Override
    public void export(List<NodeModel> branches, File chosenFile) {
        Controller controller = Controller.getCurrentController();
        if (!ExportController.getContoller().checkCurrentMap(branches.get(0).getMap()))
            return;
        MapView view = (MapView) controller.getMapViewManager().getMapViewComponent();
        if (view == null)
            return;
        Set<String> omittedSummaryIds = new LinkedHashSet<>();
        try {
            controller.getViewController().setWaitingCursor(true);
            SvgExportText text = SvgExportText.fromPreferences(ResourceController.getResourceController());
            Path outputFile = chosenFile.toPath();
            DynamicSvgDocument document = capture(view, text, outputFile, omittedSummaryIds);
            document.write(outputFile);
        } catch (Exception failure) {
            onFailure.accept(TextUtils.format("dynamic_svg_export_failed", failure.getLocalizedMessage()), failure);
            return;
        } finally {
            controller.getViewController().setWaitingCursor(false);
        }
        if (!omittedSummaryIds.isEmpty())
            UITools.showMessage(TextUtils.format("dynamic_svg_omitted_summary_brackets", String.join(", ", omittedSummaryIds)),
                    JOptionPane.WARNING_MESSAGE);
    }

    DynamicSvgDocument capture(MapView view, SvgExportText exportText, Path outputFile) {
        return capture(view, exportText, outputFile, new LinkedHashSet<>());
    }

    private DynamicSvgDocument capture(MapView view, SvgExportText exportText, Path outputFile,
            Set<String> omittedSummaryIds) {
        UnaryOperator<Font> resolver = exportText == null ? null : exportText.fontResolver();
        if (exportText != null && exportText.embedsFonts())
            exportText.trackSelectableText();
        Path absoluteOutputFile = outputFile.toAbsolutePath().normalize();
        int zoomPercent = Math.round(view.getZoom() * 100f);
        DynamicSvgDocument document = new MapViewExportCapture(view).capture(resolver,
                context -> captureArtwork(context, exportText, absoluteOutputFile, omittedSummaryIds));
        document.manifest.addProperty("zoomPercent", zoomPercent);
        if (exportText == null) {
            document.manifest.add("fontFaces", new JsonArray());
            document.manifest.add("glyphPaths", new JsonArray());
        } else {
            exportText.addToManifest(document.manifest);
        }
        return document;
    }

    private DynamicSvgDocument captureArtwork(MapViewExportCapture.ExportContext context, SvgExportText exportText,
            Path outputFile, Set<String> omittedSummaryIds) {
        MapView view = context.root.getMap();
        List<NodeView> nodes = new ArrayList<>(context.nodes);
        Map<NodeModel, String> ids = exportIds(nodes);
        Map<NodeModel, NodeView> content = new IdentityHashMap<>();
        Set<NodeModel> emptySummaryHelpers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (NodeView node : nodes) {
            NodeModel model = node.getNode();
            if (isEmptySummaryHelper(model))
                emptySummaryHelpers.add(model);
            else if (node.isContentVisible())
                content.put(model, node);
        }
        JsonArray summaries = view.getLayoutType() == MapViewLayout.OUTLINE ? new JsonArray()
                : captureSummaries(context.root.getNode(), nodes, ids, content.keySet(), omittedSummaryIds);
        Set<String> requiredSummaryNodeIds = new HashSet<>();
        summaries.forEach(summary -> {
            JsonObject group = summary.getAsJsonObject();
            requiredSummaryNodeIds.add(group.get("startMarkerId").getAsString());
            group.getAsJsonArray("summaryChildIds").forEach(child -> requiredSummaryNodeIds.add(child.getAsString()));
        });
        nodes.removeIf(node -> node != context.root && node.isFirstGroupNode() && !content.containsKey(node.getNode())
                && node.getChildrenViews().isEmpty() && !requiredSummaryNodeIds.contains(ids.get(node.getNode())));
        List<ConnectorModel> connectors = connectors(view, nodes, content);
        JsonArray records = new JsonArray();
        URI sourceMapUri = sourceMapUri(context.root.getNode().getMap().getURL());
        TextController text = TextController.getController(view.getModeController());
        JLabel noteView = new JLabel();
        noteView.setSize(Math.max(5, view.getVisibleRect().width), 1);
        Font noteFont = view.getNoteFont();
        if (noteFont != null)
            noteView.setFont(noteFont);
        Color noteForeground = view.getNoteForeground();
        if (noteForeground != null)
            noteView.setForeground(noteForeground);
        for (NodeView node : nodes) {
            NodeModel model = node.getNode();
            JsonObject record = new JsonObject();
            record.addProperty("id", ids.get(model));
            record.add("parentId", node == context.root ? JsonNull.INSTANCE
                    : new com.google.gson.JsonPrimitive(ids.get(model.getParentNode())));
            boolean visible = content.containsKey(model);
            String label = visible ? plain(text, model) : "";
            record.addProperty("label", label);
            record.addProperty("searchText", visible ? searchText(node, label) : "");
            int width = visible ? node.getContent().getWidth() + 6 : 0;
            int height = visible ? node.getContent().getHeight() + 6 : 0;
            if (visible && (width <= 6 || height <= 6))
                throw new IllegalStateException("Native node artwork has no layout: " + ids.get(model));
            record.addProperty("width", width);
            record.addProperty("height", height);
            String linkHref = visible ? linkHref(model, sourceMapUri, outputFile) : null;
            if (visible)
                captureArtwork(record, context, node, new Dimension(width, height), exportText, linkHref);
            else {
                record.addProperty("artwork", "");
                record.add("linkIconBounds", JsonNull.INSTANCE);
            }
            record.addProperty("edgeColor", ColorUtils.colorToRGBAString(node.getEdgeColor()));
            record.addProperty("topOrLeft", node.isTopOrLeft());
            record.addProperty("firstGroup", node.isFirstGroupNode());
            record.addProperty("summary", node.isSummary());
            boolean emptySummaryHelper = emptySummaryHelpers.contains(model);
            record.addProperty("summaryHelper", emptySummaryHelper);
            record.addProperty("alwaysUnfolded", emptySummaryHelper || AlwaysUnfoldedNode.isAlwaysUnfolded(model));
            record.addProperty("collapsed", !emptySummaryHelper && context.initialFolding.get(model));
            record.addProperty("contentVisible", visible);
            record.addProperty("linkHref", linkHref);
            captureNote(record, model, visible, text, noteView);
            records.add(record);
        }
        JsonArray links = new JsonArray();
        for (ConnectorModel connector : connectors)
            links.add(captureConnector(view, connector, content, ids));
        JsonObject manifest = new JsonObject();
        manifest.addProperty("rootId", ids.get(context.root.getNode()));
        manifest.addProperty("mapBackgroundColor", ColorUtils.colorToRGBAString(view.getBackground()));
        manifest.add("nodes", records);
        manifest.add("links", links);
        manifest.add("summaries", summaries);
        String notePosition = ResourceController.getResourceController().getProperty("note_location");
        manifest.addProperty("notePanelPosition", Arrays.asList("top", "left", "right", "bottom").contains(notePosition)
                ? notePosition : "bottom");
        String title = content.containsKey(context.root.getNode()) ? plain(text, context.root.getNode()) : "";
        return new DynamicSvgDocument(title.isEmpty() ? "Mind map" : title, manifest);
    }

    private boolean isEmptySummaryHelper(NodeModel node) {
        // Match SummaryNode.isHidden's text and marker checks without depending on the saved fold.
        if (!(SummaryNode.isFirstGroupNode(node) || SummaryNode.isSummaryNode(node) && node.hasChildren())
                || !node.getText().isEmpty())
            return false;
        EncryptionModel encryption = EncryptionModel.getModel(node);
        return encryption == null || encryption.isAccessible();
    }

    private String plain(TextController controller, NodeModel node) {
        String value = controller.getPlainTransformedTextWithoutNodeNumber(node);
        return value == null ? "" : value;
    }

    private void captureNote(JsonObject record, NodeModel model, boolean visible, TextController text, JLabel noteView) {
        String html = null;
        String imageText = null;
        NoteModel note = visible ? NoteModel.getNote(model) : null;
        String source = note == null ? null : note.getText();
        if (source != null && !source.trim().isEmpty()) {
            try {
                Object content = text.getTransformedObject(model, note, source, noteView);
                Icon icon = text.getIcon(content);
                html = HtmlUtils.objectToHtml(icon != null ? icon : content);
                if (icon != null) {
                    String plainSource = HtmlUtils.htmlToPlain(source);
                    if (!plainSource.trim().isEmpty())
                        imageText = plainSource;
                }
            } catch (TransformationException | RuntimeException failure) {
                onNoteFailure.accept(failure);
                html = HtmlUtils.objectToHtml(TextUtils.format("MainView.errorUpdateText", source, failure.getLocalizedMessage()));
            }
        }
        record.addProperty("noteHtml", html == null || html.trim().isEmpty() ? null : html);
        record.addProperty("noteImageText", imageText);
    }

    private URI sourceMapUri(URL url) {
        if (url == null || !UrlManager.FILE_SCHEME.equalsIgnoreCase(url.getProtocol()))
            return null;
        try {
            return url.toURI().normalize();
        } catch (URISyntaxException invalidUri) {
            return null;
        }
    }

    private String linkHref(NodeModel node, URI sourceMapUri, Path outputFile) {
        Hyperlink link = NodeLinks.getValidLink(node);
        if (link == null)
            return null;
        URI uri = fileUriForFreeplaneLink(link.getUri());
        String path = uri.getRawPath();
        String extension = UrlManager.FREEPLANE_FILE_EXTENSION;
        boolean relative = uri.getScheme() == null && uri.getRawAuthority() == null;
        if ((!relative && !UrlManager.FILE_SCHEME.equalsIgnoreCase(uri.getScheme()))
                || path == null || !path.regionMatches(true, path.length() - extension.length(),
                        extension, 0, extension.length())
                || isSourceMap(sourceMapUri, uri))
            return link.toString();

        String href = uri.toString();
        int pathEnd = href.length();
        if (uri.getRawFragment() != null)
            pathEnd -= 1 + uri.getRawFragment().length();
        if (uri.getRawQuery() != null)
            pathEnd -= 1 + uri.getRawQuery().length();
        String htmlPath = href.substring(0, pathEnd - extension.length()) + ".html";
        String suffix = href.substring(pathEnd);
        if (relative && !path.startsWith("/"))
            return htmlPath + suffix;

        URI target = URI.create(htmlPath);
        if (relative)
            target = resolveFileUri(outputFile.toUri(), target);
        return relativeOrAbsoluteFileHref(outputFile.getParent(), target) + suffix;
    }

    private URI fileUriForFreeplaneLink(URI uri) {
        String path = uri.getRawPath();
        if (!UrlManager.FREEPLANE_SCHEME.equalsIgnoreCase(uri.getScheme()) || uri.getRawAuthority() != null
                || path == null || !path.startsWith(FREEPLANE_FILE_PATH_PREFIX + "/"))
            return uri;
        String fragment = uri.getRawFragment();
        try {
            URI fileUri = new URI(UrlManager.FILE_SCHEME + ":"
                    + uri.getRawSchemeSpecificPart().substring(FREEPLANE_FILE_PATH_PREFIX.length())
                    + (fragment == null ? "" : "#" + fragment));
            return fileUri.getRawPath() != null && fileUri.getRawPath().startsWith("/") ? fileUri : uri;
        } catch (URISyntaxException invalidFileUri) {
            return uri;
        }
    }

    private String relativeOrAbsoluteFileHref(Path directory, URI target) {
        String rawPath = target.getRawPath();
        if (rawPath.contains("%2F") || rawPath.contains("%2f")
                || (File.separatorChar == '\\' && (rawPath.contains("%5C") || rawPath.contains("%5c"))))
            return target.toString();
        try {
            Path relative = directory.relativize(Paths.get(target).normalize());
            StringJoiner names = new StringJoiner("/");
            relative.forEach(name -> names.add(name.toString()));
            String path = names.toString();
            if (path.isEmpty())
                return target.toString();
            if (relative.getName(0).toString().indexOf(':') >= 0)
                path = "./" + path;
            return new URI(null, null, path, null).toASCIIString();
        } catch (IllegalArgumentException | FileSystemNotFoundException | URISyntaxException cannotRelativize) {
            return target.toString();
        }
    }

    private URI resolveFileUri(URI base, URI reference) {
        String path = reference.getRawPath();
        if (File.separatorChar == '\\' && reference.getScheme() == null && path.startsWith("/")) {
            if (hasWindowsDrive(path))
                return URI.create(UrlManager.FILE_SCHEME + ":" + reference);
            String basePath = base.getRawPath();
            if (base.getRawAuthority() == null && hasWindowsDrive(basePath))
                return base.resolve(basePath.substring(0, 3) + reference);
        }
        return base.resolve(reference);
    }

    private boolean hasWindowsDrive(String path) {
        if (path == null || path.length() < 3 || path.charAt(0) != '/' || path.charAt(2) != ':')
            return false;
        char drive = Character.toUpperCase(path.charAt(1));
        return drive >= 'A' && drive <= 'Z';
    }

    private boolean isSourceMap(URI sourceMapUri, URI linkUri) {
        if (sourceMapUri == null)
            return false;
        URI resolved = resolveFileUri(sourceMapUri, linkUri).normalize();
        return UrlManager.FILE_SCHEME.equalsIgnoreCase(resolved.getScheme())
                && Objects.equals(sourceMapUri.getAuthority(), resolved.getAuthority())
                && Objects.equals(sourceMapUri.getPath(), resolved.getPath());
    }

    private String searchText(NodeView node, String label) {
        DetailModel details = DetailModel.getDetail(node.getNode());
        if (details == null || details.isHidden())
            return label;
        JComponent detailView = node.getContent(NodeView.DETAIL_VIEWER_POSITION);
        if (!(detailView instanceof ZoomableLabel) || !detailView.isVisible())
            return label;
        String detailText = HtmlUtils.htmlToPlain(((ZoomableLabel) detailView).getText());
        return detailText == null || detailText.isEmpty() ? label : label + "\n" + detailText;
    }

    private Map<NodeModel, String> exportIds(List<NodeView> nodes) {
        Map<NodeModel, String> ids = new IdentityHashMap<>();
        Set<String> used = new HashSet<>();
        for (NodeView view : nodes) {
            String id = view.getNode().getID();
            if (id != null && !id.isEmpty()) {
                if (!used.add(id))
                    throw new IllegalStateException("Duplicate exported node ID: " + id);
                ids.put(view.getNode(), id);
            }
        }
        int index = 0;
        for (NodeView view : nodes)
            if (!ids.containsKey(view.getNode())) {
                String id;
                do { id = "export-node-" + index++; } while (!used.add(id));
                ids.put(view.getNode(), id);
            }
        return ids;
    }

    private void captureArtwork(JsonObject record, MapViewExportCapture.ExportContext context, NodeView node,
            Dimension size, SvgExportText exportText, String linkHref) {
        SVGGraphics2D graphics = createSVGGraphics2D(size, exportText);
        try {
            graphics.setClip(0, 0, size.width, size.height);
            graphics.translate(3, 3);
            graphics.setFont(node.getMainView().getFont());
            graphics.setColor(node.getMainView().getForeground());
            Rectangle2D iconBounds = context.paintNode(node, graphics);
            record.add("linkIconBounds", linkHref == null || linkHref.isEmpty() ? JsonNull.INSTANCE : linkIconBounds(iconBounds, size));
            StringWriter writer = new StringWriter();
            graphics.stream(writer, exportText == null);
            record.addProperty("artwork", writer.toString());
        } catch (SVGGraphics2DIOException failure) {
            throw new IllegalStateException("Could not capture native node artwork", failure);
        } finally {
            graphics.dispose();
        }
    }

    private JsonElement linkIconBounds(Rectangle2D painted, Dimension size) {
        if (painted == null)
            return JsonNull.INSTANCE;
        Rectangle2D bounds = painted.createIntersection(new Rectangle2D.Double(0, 0, size.width, size.height));
        if (bounds.isEmpty())
            return JsonNull.INSTANCE;
        JsonObject result = new JsonObject();
        result.addProperty("x", bounds.getX());
        result.addProperty("y", bounds.getY());
        result.addProperty("width", bounds.getWidth());
        result.addProperty("height", bounds.getHeight());
        return result;
    }

    private List<ConnectorModel> connectors(MapView view, List<NodeView> nodes, Map<NodeModel, NodeView> content) {
        List<ConnectorModel> result = new ArrayList<>();
        Filter filter = view.getFilter();
        for (NodeView node : nodes)
            for (NodeLinkModel link : NodeLinks.getLinks(node.getNode())) {
                if (!(link instanceof ConnectorModel))
                    continue;
                ConnectorModel connector = (ConnectorModel) link;
                if (content.containsKey(connector.getSource()) && content.containsKey(connector.getTarget())
                        && (filter == null || filter.isVisible(connector)))
                    result.add(connector);
            }
        return result;
    }

    private JsonObject captureConnector(MapView view, ConnectorModel model,
            Map<NodeModel, NodeView> content, Map<NodeModel, String> ids) {
        NodeView source = content.get(model.getSource()), target = content.get(model.getTarget());
        LinkController links = LinkController.getController(view.getModeController());
        ConnectorShape shape = links.getShape(model);
        if (shape == ConnectorShape.EDGE_LIKE && source == target)
            shape = ConnectorShape.CUBIC_CURVE;

        String sourceId = ids.get(model.getSource());
        JsonObject result = new JsonObject(), resolved = new JsonObject();
        result.addProperty("sourceId", sourceId);
        result.addProperty("targetId", ids.get(model.getTarget()));
        result.add("resolved", resolved);
        resolved.addProperty("shape", shape.name());
        boolean simulatesEdge = shape == ConnectorShape.EDGE_LIKE;
        Color color = simulatesEdge ? target.getEdgeColor().darker() : links.getColor(model);
        resolved.addProperty("color", ColorUtils.colorToString(color));
        resolved.addProperty("alpha", simulatesEdge ? color.getAlpha() : links.getOpacity(model));
        result.add("geometry", simulatesEdge ? JsonNull.INSTANCE
                : captureConnectorGeometry(view, model, source, target, shape, sourceId));
        return result;
    }

    private JsonObject captureConnectorGeometry(MapView view, ConnectorModel model, NodeView source, NodeView target,
            ConnectorShape shape, String sourceId) {
        ConnectorView nativeView = new ConnectorView(model, source, target, view.getBackground(), true);
        Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            nativeView.paint(graphics);
        } finally {
            graphics.dispose();
        }
        ConnectorView.ExportGeometry geometry = nativeView.getExportGeometry();
        Point2D.Double[] path = connectorPath(geometry.path.getPathIterator(null), shape);
        Point2D.Double start = path[0], end = path[path.length - 1];
        Point sourceOrigin = SwingUtilities.convertPoint(source.getContent(), 0, 0, view);
        Point targetOrigin = SwingUtilities.convertPoint(target.getContent(), 0, 0, view);
        JsonObject captured = new JsonObject();
        captured.addProperty("zoom", 1);
        captured.add("sourceAnchor", point(start.x - sourceOrigin.x + 3, start.y - sourceOrigin.y + 3));
        captured.add("targetAnchor", point(end.x - targetOrigin.x + 3, end.y - targetOrigin.y + 3));
        if (shape == ConnectorShape.CUBIC_CURVE) {
            captured.add("sourceControl", point(path[1].x - start.x, path[1].y - start.y));
            captured.add("targetControl", point(path[2].x - end.x, path[2].y - end.y));
            ConnectorArrows arrows = LinkController.getController(view.getModeController()).getArrows(model);
            if ((arrows.start == ArrowType.NONE) != (geometry.sourceArrow == null)
                    || (arrows.end == ArrowType.NONE) != (geometry.targetArrow == null))
                throw new IllegalStateException("Incomplete native connector arrows: " + sourceId);
        } else if (shape == ConnectorShape.LINEAR_PATH) {
            captured.add("sourceBend", point(path[1].x - start.x, path[1].y - start.y));
            captured.add("targetBend", point(path[2].x - end.x, path[2].y - end.y));
        }

        double length = shape == ConnectorShape.LINE ? start.distance(end) : 0;
        double alongX = length == 0 ? 1 : (end.x - start.x) / length;
        double alongY = length == 0 ? 0 : (end.y - start.y) / length;
        JsonArray polygons = new JsonArray();
        addArrow(polygons, geometry.sourceArrow, "source", start, alongX, alongY);
        addArrow(polygons, geometry.targetArrow, "target", end, alongX, alongY);
        captured.add("arrowPolygons", polygons);

        BasicStroke stroke = geometry.stroke;
        captured.addProperty("strokeWidth", stroke.getLineWidth());
        captured.addProperty("strokeCap", stroke.getEndCap());
        captured.addProperty("strokeJoin", stroke.getLineJoin());
        JsonArray dash = new JsonArray();
        if (stroke.getDashArray() != null)
            for (float lengthInStroke : stroke.getDashArray()) dash.add(lengthInStroke);
        captured.add("strokeDash", dash);
        return captured;
    }

    private static Point2D.Double[] connectorPath(PathIterator path, ConnectorShape shape) {
        Point2D.Double[] points = new Point2D.Double[shape == ConnectorShape.LINE ? 2 : 4];
        double[] coordinates = new double[6];
        readSegment(path, PathIterator.SEG_MOVETO, coordinates, points, 0, 1);
        if (shape == ConnectorShape.CUBIC_CURVE) {
            readSegment(path, PathIterator.SEG_CUBICTO, coordinates, points, 1, 3);
        } else {
            for (int i = 1; i < points.length; i++)
                readSegment(path, PathIterator.SEG_LINETO, coordinates, points, i, 1);
        }
        if (!path.isDone())
            throw new IllegalStateException("Unexpected native connector path segment");
        return points;
    }

    private static void readSegment(PathIterator path, int type, double[] coordinates,
            Point2D.Double[] points, int offset, int count) {
        if (path.isDone() || path.currentSegment(coordinates) != type)
            throw new IllegalStateException("Unexpected native connector path segment");
        for (int i = 0; i < count; i++)
            points[offset + i] = new Point2D.Double(coordinates[2 * i], coordinates[2 * i + 1]);
        path.next();
    }

    private void addArrow(JsonArray polygons, Polygon polygon, String end, Point2D.Double anchor, double alongX, double alongY) {
        if (polygon == null)
            return;
        JsonArray points = new JsonArray();
        for (int vertex = 0; vertex < polygon.npoints; vertex++) {
            double dx = polygon.xpoints[vertex] - anchor.x, dy = polygon.ypoints[vertex] - anchor.y;
            points.add(point(dx * alongX + dy * alongY, dy * alongX - dx * alongY));
        }
        JsonObject arrow = new JsonObject();
        arrow.addProperty("end", end);
        arrow.add("points", points);
        polygons.add(arrow);
    }

    private JsonObject point(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y))
            throw new IllegalStateException("Non-finite native connector geometry");
        JsonObject point = new JsonObject();
        point.addProperty("x", x);
        point.addProperty("y", y);
        return point;
    }

    private JsonArray captureSummaries(NodeModel root, List<NodeView> nodes, Map<NodeModel, String> ids,
            Set<NodeModel> content, Set<String> omittedSummaryIds) {
        JsonArray result = new JsonArray();
        for (NodeView parent : nodes) {
            NodeModel parentNode = parent.getNode();
            List<NodeModel> children = parentNode.getChildren();
            if (children.stream().noneMatch(child -> SummaryNode.isSummaryNode(child) && ids.containsKey(child)))
                continue;
            SummaryLevels levels = new SummaryLevels(root, parentNode);
            int[] lastChildBySide = {-1, -1};
            int[] lastSummaryBySide = {-1, -1};
            for (int index = 0; index < children.size(); index++) {
                NodeModel marker = children.get(index);
                int side = marker.isTopOrLeft(root) ? 0 : 1;
                int previousChild = lastChildBySide[side];
                lastChildBySide[side] = index;
                if (!SummaryNode.isSummaryNode(marker))
                    continue;
                int previousSummary = lastSummaryBySide[side];
                lastSummaryBySide[side] = index;
                int level = levels.summaryLevels[index];
                if (level == 0 || !ids.containsKey(marker))
                    continue;
                JsonArray labels = new JsonArray();
                marker.getChildren().stream().filter(ids::containsKey).forEach(label -> labels.add(ids.get(label)));
                if (labels.isEmpty())
                    continue;
                List<NodeModel> members = new ArrayList<>(levels.summarizedNodes(marker));
                members.removeIf(member -> !ids.containsKey(member));
                Collections.reverse(members);
                NodeModel start = level == 1 ? firstGroupNode(levels, children, previousChild, previousSummary) : null;
                boolean startRetained = start != null && ids.containsKey(start);
                if (startRetained && (content.contains(start) || start.getChildren().stream().anyMatch(ids::containsKey)))
                    members.add(0, start);
                if (members.isEmpty())
                    continue;
                if (!startRetained) {
                    omittedSummaryIds.add(ids.get(marker));
                    continue;
                }
                JsonArray memberIds = new JsonArray();
                members.forEach(member -> memberIds.add(ids.get(member)));
                JsonObject summary = new JsonObject();
                summary.addProperty("markerId", ids.get(marker));
                summary.addProperty("startMarkerId", ids.get(start));
                summary.addProperty("parentId", ids.get(parentNode));
                summary.add("memberIds", memberIds);
                summary.add("summaryChildIds", labels);
                result.add(summary);
            }
        }
        return result;
    }

    private NodeModel firstGroupNode(SummaryLevels levels, List<NodeModel> children, int previousChild, int previousSummary) {
        if (previousChild <= previousSummary || levels.summaryLevels[previousChild] != 0)
            return null;
        int startIndex = levels.findGroupBeginNodeIndex(previousChild);
        if (startIndex <= previousSummary || startIndex > previousChild)
            return null;
        NodeModel start = children.get(startIndex);
        return SummaryNode.isFirstGroupNode(start) && !SummaryNode.isSummaryNode(start) ? start : null;
    }
}
