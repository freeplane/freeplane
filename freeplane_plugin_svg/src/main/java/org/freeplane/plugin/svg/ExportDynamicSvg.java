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
import java.awt.geom.CubicCurve2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.apache.batik.svggen.SVGGraphics2D;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.HtmlUtils;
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
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.SummaryLevels;
import org.freeplane.features.map.SummaryNode;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.link.ConnectorView;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

final class ExportDynamicSvg extends ExportVectorGraphic {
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
            DynamicSvgDocument document = capture(new MapViewExportCapture(view), text, omittedSummaryIds);
            document.write(chosenFile.toPath());
        } catch (Exception failure) {
            UITools.errorMessage(TextUtils.format("dynamic_svg_export_failed", failure.getLocalizedMessage()));
            return;
        } finally {
            controller.getViewController().setWaitingCursor(false);
        }
        if (!omittedSummaryIds.isEmpty())
            UITools.showMessage(TextUtils.format("dynamic_svg_omitted_summary_brackets", String.join(", ", omittedSummaryIds)),
                    JOptionPane.WARNING_MESSAGE);
    }

    DynamicSvgDocument capture(MapViewExportCapture capture, SvgExportText exportText) {
        return capture(capture, exportText, new LinkedHashSet<>());
    }

    private DynamicSvgDocument capture(MapViewExportCapture capture, SvgExportText exportText, Set<String> omittedSummaryIds) {
        UnaryOperator<Font> resolver = exportText == null ? null : exportText::resolve;
        if (exportText != null)
            exportText.trackSelectableText();
        DynamicSvgDocument document = capture.capture(resolver, context -> captureArtwork(context, exportText, omittedSummaryIds));
        if (exportText == null) {
            document.manifest.add("fontFaces", new JsonArray());
            document.manifest.add("glyphPaths", new JsonArray());
        } else {
            exportText.addToManifest(document.manifest);
        }
        return document;
    }

    private DynamicSvgDocument captureArtwork(MapViewExportCapture.ExportContext context, SvgExportText exportText,
            Set<String> omittedSummaryIds) {
        MapView view = context.root.getMap();
        List<NodeView> nodes = new ArrayList<>(context.nodes);
        Map<NodeModel, String> ids = exportIds(nodes);
        Map<NodeModel, NodeView> content = new IdentityHashMap<>();
        for (NodeView node : nodes)
            if (node.isContentVisible())
                content.put(node.getNode(), node);
        JsonArray summaries = view.getLayoutType() == MapViewLayout.OUTLINE ? new JsonArray()
                : captureSummaries(context.root.getNode(), nodes, ids, content.keySet(), omittedSummaryIds);
        Set<String> requiredMarkers = new HashSet<>();
        summaries.forEach(summary -> requiredMarkers.add(summary.getAsJsonObject().get("startMarkerId").getAsString()));
        nodes.removeIf(node -> node != context.root && node.isFirstGroupNode() && !node.isContentVisible()
                && node.getChildrenViews().isEmpty() && !requiredMarkers.contains(ids.get(node.getNode())));
        List<ConnectorModel> connectors = connectors(view, nodes, content, ids);
        JsonArray records = new JsonArray();
        TextController text = TextController.getController(view.getModeController());
        for (NodeView node : nodes) {
            NodeModel model = node.getNode();
            JsonObject record = new JsonObject();
            record.addProperty("id", ids.get(model));
            record.add("parentId", node == context.root ? JsonNull.INSTANCE
                    : new com.google.gson.JsonPrimitive(ids.get(model.getParentNode())));
            boolean visible = content.containsKey(model);
            String label = visible ? plain(text, model) : "";
            record.addProperty("label", label);
            String details = visible ? DetailModel.getDetailText(model) : null;
            record.addProperty("searchText", visible ? label + (details == null ? "" : "\n" + HtmlUtils.htmlToPlain(details)) : "");
            int width = visible ? node.getContent().getWidth() + 6 : 0;
            int height = visible ? node.getContent().getHeight() + 6 : 0;
            if (visible && (width <= 6 || height <= 6))
                throw new IllegalStateException("Native node artwork has no layout: " + ids.get(model));
            record.addProperty("width", width);
            record.addProperty("height", height);
            record.addProperty("artwork", visible ? artwork(context, node, width, height, exportText) : "");
            record.addProperty("topOrLeft", node.isTopOrLeft());
            record.addProperty("firstGroup", node.isFirstGroupNode());
            record.addProperty("summary", node.isSummary());
            record.addProperty("alwaysUnfolded", AlwaysUnfoldedNode.isAlwaysUnfolded(model));
            record.addProperty("collapsed", context.initialFolding.get(model));
            record.addProperty("contentVisible", visible);
            record.addProperty("linkHref", visible ? NodeLinks.getLinkAsString(model) : null);
            records.add(record);
        }
        JsonArray links = new JsonArray();
        for (ConnectorModel connector : connectors)
            links.add(captureConnector(view, connector, content, ids));
        JsonObject manifest = new JsonObject();
        manifest.addProperty("rootId", ids.get(context.root.getNode()));
        manifest.add("nodes", records);
        manifest.add("links", links);
        manifest.add("summaries", summaries);
        String title = content.containsKey(context.root.getNode()) ? plain(text, context.root.getNode()) : "";
        return new DynamicSvgDocument(title.isEmpty() ? "Mind map" : title, manifest);
    }

    private String plain(TextController controller, NodeModel node) {
        String value = controller.getPlainTransformedTextWithoutNodeNumber(node);
        return value == null ? "" : value;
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

    private String artwork(MapViewExportCapture.ExportContext context, NodeView node, int width, int height,
            SvgExportText exportText) {
        SVGGraphics2D graphics = createSVGGraphics2D(new Dimension(width, height), exportText);
        try {
            graphics.setClip(0, 0, width, height);
            graphics.translate(3, 3);
            graphics.setFont(node.getMainView().getFont());
            graphics.setColor(node.getMainView().getForeground());
            context.paintNode(node, graphics);
            StringWriter writer = new StringWriter();
            graphics.stream(writer, exportText == null);
            return writer.toString();
        } catch (org.apache.batik.svggen.SVGGraphics2DIOException failure) {
            throw new IllegalStateException("Could not capture native node artwork", failure);
        } finally {
            graphics.dispose();
        }
    }

    private List<ConnectorModel> connectors(MapView view, List<NodeView> nodes,
            Map<NodeModel, NodeView> content, Map<NodeModel, String> ids) {
        List<ConnectorModel> result = new ArrayList<>();
        LinkController links = LinkController.getController(view.getModeController());
        Filter filter = view.getFilter();
        for (NodeView node : nodes)
            for (NodeLinkModel link : NodeLinks.getLinks(node.getNode())) {
                if (!(link instanceof ConnectorModel))
                    continue;
                ConnectorModel connector = (ConnectorModel) link;
                if (!content.containsKey(connector.getSource()) || !content.containsKey(connector.getTarget())
                        || filter != null && !filter.isVisible(connector))
                    continue;
                ConnectorShape shape = links.getShape(connector);
                if (shape != ConnectorShape.CUBIC_CURVE)
                    throw new IllegalArgumentException(TextUtils.format("dynamic_svg_unsupported_connector",
                            ids.get(connector.getSource()), ids.get(connector.getTarget()), shape));
                result.add(connector);
            }
        return result;
    }

    private JsonObject captureConnector(MapView view, ConnectorModel model,
            Map<NodeModel, NodeView> content, Map<NodeModel, String> ids) {
        NodeView source = content.get(model.getSource()), target = content.get(model.getTarget());
        ConnectorView nativeView = new ConnectorView(model, source, target, view.getBackground(), true);
        Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            nativeView.paint(graphics);
        } finally {
            graphics.dispose();
        }
        ConnectorView.ExportGeometry geometry = nativeView.getExportGeometry();
        CubicCurve2D curve = geometry.curve;
        Point sourceOrigin = SwingUtilities.convertPoint(source.getContent(), 0, 0, view);
        Point targetOrigin = SwingUtilities.convertPoint(target.getContent(), 0, 0, view);
        JsonObject captured = new JsonObject();
        captured.addProperty("zoom", 1);
        captured.add("sourceAnchor", point(curve.getX1() - sourceOrigin.x + 3, curve.getY1() - sourceOrigin.y + 3));
        captured.add("targetAnchor", point(curve.getX2() - targetOrigin.x + 3, curve.getY2() - targetOrigin.y + 3));
        captured.add("sourceControl", point(curve.getCtrlX1() - curve.getX1(), curve.getCtrlY1() - curve.getY1()));
        captured.add("targetControl", point(curve.getCtrlX2() - curve.getX2(), curve.getCtrlY2() - curve.getY2()));
        LinkController links = LinkController.getController(view.getModeController());
        ConnectorArrows arrows = links.getArrows(model);
        List<String> ends = new ArrayList<>();
        if (arrows.start != ArrowType.NONE) ends.add("source");
        if (arrows.end != ArrowType.NONE) ends.add("target");
        if (ends.size() != geometry.arrows.size())
            throw new IllegalStateException("Incomplete native connector arrows: " + ids.get(model.getSource()));
        JsonArray polygons = new JsonArray();
        for (int index = 0; index < ends.size(); index++) {
            boolean atSource = ends.get(index).equals("source");
            Polygon polygon = geometry.arrows.get(index);
            JsonArray points = new JsonArray();
            for (int vertex = 0; vertex < polygon.npoints; vertex++)
                points.add(point(polygon.xpoints[vertex] - (atSource ? curve.getX1() : curve.getX2()),
                        polygon.ypoints[vertex] - (atSource ? curve.getY1() : curve.getY2())));
            JsonObject arrow = new JsonObject();
            arrow.addProperty("end", ends.get(index));
            arrow.add("points", points);
            polygons.add(arrow);
        }
        captured.add("arrowPolygons", polygons);
        BasicStroke stroke = geometry.stroke;
        captured.addProperty("strokeWidth", stroke.getLineWidth());
        captured.addProperty("strokeCap", stroke.getEndCap());
        captured.addProperty("strokeJoin", stroke.getLineJoin());
        JsonArray dash = new JsonArray();
        if (stroke.getDashArray() != null)
            for (float length : stroke.getDashArray()) dash.add(length);
        captured.add("strokeDash", dash);
        JsonObject resolved = new JsonObject();
        Color color = links.getColor(model);
        resolved.addProperty("color", String.format(java.util.Locale.ROOT, "#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue()));
        resolved.addProperty("alpha", links.getOpacity(model));
        resolved.addProperty("shape", ConnectorShape.CUBIC_CURVE.name());
        JsonObject result = new JsonObject();
        result.addProperty("sourceId", ids.get(model.getSource()));
        result.addProperty("targetId", ids.get(model.getTarget()));
        result.add("resolved", resolved);
        result.add("geometry", captured);
        return result;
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
