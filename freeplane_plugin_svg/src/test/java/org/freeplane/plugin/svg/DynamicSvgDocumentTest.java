package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang.StringEscapeUtils;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.note.NoteModel;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

public class DynamicSvgDocumentTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void writesOneSelfContainedUtf8HtmlFileFromCrlfTemplate() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel child = map.add(map.model.getRootNode(), "alpha \u03b1", false);
            map.attach();
            Path output = temporary.getRoot().toPath().resolve("map.html");
            DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, null, output));
            byte[] font = DynamicSvgTestMap.gentiumBytes();
            JsonObject face = new JsonObject();
            face.addProperty("family", "export-font-0"); face.addProperty("style", "normal"); face.addProperty("weight", 400);
            face.addProperty("format", "truetype"); face.addProperty("data", Base64.getEncoder().encodeToString(font));
            document.manifest.getAsJsonArray("fontFaces").add(face);
            document.manifest.getAsJsonArray("glyphPaths").add(glyphPath("M0 0 L1 1 Z", "nonzero"));
            String template;
            try (Scanner bundledTemplate = new Scanner(DynamicSvgDocument.class.getResourceAsStream("dynamic-svg.html"), "UTF-8")) {
                template = bundledTemplate.useDelimiter("\\A").next().replaceAll("\\r?\\n", "\r\n");
            }

            document.write(output, template);

            String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
            assertThat(html).contains("alpha \u03b1", "Freeplane Interactive HTML Companion", "GPL-2.0-or-later",
                    "GNU GENERAL PUBLIC LICENSE", "918c34f2c1d593b4505fbc016c554b5210e94d24",
                    "not the exported map", "<style>", "<script>", "id=\"dynamic-svg-notice\"")
                    .doesNotContain("window.probe", "/*__MANIFEST__*/", "__MAP_TITLE__", "__CSP__", "<script src=");
            Matcher license = Pattern.compile("<template id=\"dynamic-svg-license\">([\\s\\S]*?)</template>").matcher(html);
            assertThat(license.find()).isTrue();
            try (Scanner existingLicense = new Scanner(ResourceController.class.getResourceAsStream("/license.txt"), "UTF-8")) {
                assertThat(StringEscapeUtils.unescapeHtml(license.group(1)))
                        .isEqualTo(existingLicense.useDelimiter("\\A").next());
            }
            assertThat(manifest(html).getAsJsonArray("nodes").toString()).contains(child.getID(), "alpha");
            assertThat(Base64.getDecoder().decode(manifest(html).getAsJsonArray("fontFaces").get(0).getAsJsonObject().get("data").getAsString()))
                    .containsExactly(font);
            assertThat(manifest(html).getAsJsonArray("glyphPaths")).containsExactly(glyphPath("M0 0 L1 1 Z", "nonzero"));
            assertThat(temporary.getRoot().list()).containsExactly("map.html");
            Matcher script = Pattern.compile("<script>([\\s\\S]*?)</script>").matcher(html);
            assertThat(script.find()).isTrue();
            String browserScript = script.group(1).replace("\r\n", "\n").replace('\r', '\n');
            try (Scanner logic = new Scanner(DynamicSvgDocument.class.getResourceAsStream("dynamic-svg-logic.js"), "UTF-8")) {
                assertThat(browserScript).contains(logic.useDelimiter("\\A").next().replace("\r\n", "\n").replace('\r', '\n'))
                        .doesNotContain("__MAP_LOGIC__");
            }
            String hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(browserScript.getBytes(StandardCharsets.UTF_8)));
            assertThat(html).contains("script-src 'sha256-" + hash + "'", "default-src 'none'", "font-src data:");
        }
    }

    @Test
    public void escapesMapDataWithoutChangingLinks() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.model.getRootNode().setUserObject("<title> & \"__MAP_TITLE__\" /*__MANIFEST__*/");
            NodeModel custom = map.add(map.model.getRootNode(), "</script><script>window.mapScriptRan=true</script> \u03b1", false);
            NodeModel relative = map.add(map.model.getRootNode(), "relative", false);
            String note = "<html><body></script><script>window.noteScriptRan=true</script></body></html>";
            custom.addExtension(new NoteModel("html", note, null));
            map.hyperlink(custom, "custom-map:open?value=1&next=2");
            map.hyperlink(relative, "documents/linked.html#anchor");
            map.attach();
            Path output = temporary.newFile("escaped.html").toPath();
            DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, null, output));

            document.write(output);

            String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
            assertThat(html).contains("<title>&lt;title&gt; &amp; &quot;__MAP_TITLE__&quot; /*__MANIFEST__*/</title>")
                    .doesNotContain("</script><script>window.mapScriptRan", "</script><script>window.noteScriptRan");
            JsonObject payload = manifest(html);
            assertThat(payload.getAsJsonArray("nodes").asList()).anySatisfy(node ->
                    assertThat(node.getAsJsonObject().get("noteHtml")).isEqualTo(new JsonPrimitive(note)));
            assertThat(payload.getAsJsonArray("nodes").asList()).anySatisfy(node ->
                    assertThat(node.getAsJsonObject().get("linkHref").isJsonNull() ? null
                            : node.getAsJsonObject().get("linkHref").getAsString()).isEqualTo("custom-map:open?value=1&next=2"));
            assertThat(payload.getAsJsonArray("nodes").asList()).anySatisfy(node ->
                    assertThat(node.getAsJsonObject().get("linkHref").isJsonNull() ? null
                            : node.getAsJsonObject().get("linkHref").getAsString()).isEqualTo("documents/linked.html#anchor"));
            assertThat(payload.getAsJsonArray("nodes").asList()).anySatisfy(node ->
                    assertThat(node.getAsJsonObject().get("label").getAsString()).contains("</script><script>"));
        }
    }

    @Test
    public void rejectsInvalidManifestBeforeReplacingDestination() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel first = map.add(map.model.getRootNode(), "first", false);
            NodeModel second = map.add(map.model.getRootNode(), "second", false);
            map.connect(first, second);
            map.hyperlink(first, "linked.html");
            map.hyperlink(second, "other.html");
            map.attach();
            Path output = temporary.newFile("preserved.html").toPath();
            DynamicSvgDocument captured = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, null, output));
            Map<String, Consumer<JsonObject>> invalid = new LinkedHashMap<>();
            invalid.put("missing field", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().remove("artwork"));
            invalid.put("missing zoom", payload -> payload.remove("zoomPercent"));
            invalid.put("non-numeric zoom", payload -> payload.addProperty("zoomPercent", "150"));
            invalid.put("fractional zoom", payload -> payload.addProperty("zoomPercent", 99.5));
            invalid.put("zoom below minimum", payload -> payload.addProperty("zoomPercent", 0));
            invalid.put("zoom above maximum", payload -> payload.addProperty("zoomPercent", 3201));
            invalid.put("missing map background color", payload -> payload.remove("mapBackgroundColor"));
            invalid.put("non-string map background color", payload -> payload.addProperty("mapBackgroundColor", true));
            invalid.put("missing map background opacity", payload -> payload.addProperty("mapBackgroundColor", "#123456"));
            invalid.put("invalid map background color", payload -> payload.addProperty("mapBackgroundColor", "#123456gg"));
            invalid.put("missing edge color", payload -> firstNode(payload).remove("edgeColor"));
            invalid.put("non-string edge color", payload -> firstNode(payload).addProperty("edgeColor", true));
            invalid.put("invalid edge color", payload -> firstNode(payload).addProperty("edgeColor", "#123456"));
            invalid.put("missing note position", payload -> payload.remove("notePanelPosition"));
            invalid.put("invalid note position", payload -> payload.addProperty("notePanelPosition", "middle"));
            invalid.put("missing link icon bounds", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().remove("linkIconBounds"));
            invalid.put("malformed link icon bounds", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("linkIconBounds", true));
            invalid.put("link icon outside artwork", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject()
                    .add("linkIconBounds", linkIconBounds(1_000_000)));
            invalid.put("link icon bounds on an unlinked node", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject()
                    .add("linkIconBounds", linkIconBounds(2)));
            invalid.put("link icon bounds on a hidden node", payload -> {
                JsonObject hidden = payload.getAsJsonArray("nodes").get(2).getAsJsonObject();
                hidden.addProperty("contentVisible", false);
                hidden.add("linkIconBounds", linkIconBounds(2));
            });
            invalid.put("missing note field", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().remove("noteHtml"));
            invalid.put("wrong note type", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().addProperty("noteHtml", 42));
            invalid.put("empty note", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().addProperty("noteHtml", ""));
            invalid.put("note image text without HTML", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().addProperty("noteImageText", "formula"));
            invalid.put("note on a hidden node", payload -> {
                JsonObject hidden = payload.getAsJsonArray("nodes").get(0).getAsJsonObject();
                hidden.addProperty("contentVisible", false);
                hidden.addProperty("label", "");
                hidden.addProperty("searchText", "");
                hidden.addProperty("artwork", "");
                hidden.addProperty("width", 0);
                hidden.addProperty("height", 0);
                hidden.addProperty("noteHtml", "<p>Hidden note</p>");
            });
            invalid.put("missing summary helper flag", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().remove("summaryHelper"));
            invalid.put("non-boolean summary helper flag", payload -> payload.getAsJsonArray("nodes").get(0).getAsJsonObject().addProperty("summaryHelper", "true"));
            invalid.put("visible summary helper", payload -> {
                JsonObject node = payload.getAsJsonArray("nodes").get(0).getAsJsonObject();
                node.addProperty("firstGroup", true);
                node.addProperty("alwaysUnfolded", true);
                node.addProperty("summaryHelper", true);
            });
            invalid.put("duplicate ID", payload -> payload.getAsJsonArray("nodes").add(payload.getAsJsonArray("nodes").get(0).deepCopy()));
            invalid.put("missing root", payload -> payload.addProperty("rootId", "missing"));
            invalid.put("unknown parent", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("parentId", "missing"));
            invalid.put("parent cycle", payload -> {
                payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("parentId", second.getID());
                payload.getAsJsonArray("nodes").get(2).getAsJsonObject().addProperty("parentId", first.getID());
            });
            invalid.put("hidden content", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("contentVisible", false));
            invalid.put("non-finite dimensions", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("width", Double.NaN));
            invalid.put("wrong dimension type", payload -> payload.getAsJsonArray("nodes").get(1).getAsJsonObject().addProperty("width", "100"));
            invalid.put("connector endpoint", payload -> payload.getAsJsonArray("links").get(0).getAsJsonObject().addProperty("targetId", "missing"));
            invalid.put("unknown connector shape", payload -> firstLink(payload).getAsJsonObject("resolved").addProperty("shape", "UNKNOWN"));
            invalid.put("Line with Curve controls", payload -> firstLink(payload).getAsJsonObject("resolved").addProperty("shape", "LINE"));
            invalid.put("Linear path without target bend", payload -> {
                JsonObject link = firstLink(payload);
                link.getAsJsonObject("resolved").addProperty("shape", "LINEAR_PATH");
                JsonObject geometry = link.getAsJsonObject("geometry");
                geometry.add("sourceBend", geometry.remove("sourceControl"));
                geometry.remove("targetControl");
            });
            invalid.put("Simulate edge with geometry", payload ->
                    firstLink(payload).getAsJsonObject("resolved").addProperty("shape", "EDGE_LIKE"));
            invalid.put("Simulate edge with identical IDs", payload -> {
                JsonObject link = simulateEdge(payload);
                link.add("targetId", link.get("sourceId"));
            });
            invalid.put("invalid Simulate edge color", payload ->
                    simulateEdge(payload).getAsJsonObject("resolved").addProperty("color", "#12345678"));
            invalid.put("invalid Simulate edge opacity", payload ->
                    simulateEdge(payload).getAsJsonObject("resolved").addProperty("alpha", 256));
            invalid.put("malformed connector point", payload -> firstLink(payload).getAsJsonObject("geometry")
                    .addProperty("sourceAnchor", 5));
            invalid.put("non-finite connector coordinate", payload -> firstLink(payload).getAsJsonObject("geometry")
                    .getAsJsonObject("sourceAnchor").addProperty("x", Double.POSITIVE_INFINITY));
            invalid.put("glyph coordinates", payload -> payload.getAsJsonArray("glyphPaths").add(glyphPath("M0 Z", "nonzero")));
            invalid.put("glyph fill rule", payload -> payload.getAsJsonArray("glyphPaths").add(glyphPath("M0 0 L1 1 Z", "inherit")));
            invalid.put("font ID", payload -> {
                JsonObject face = new JsonObject();
                face.addProperty("family", "export-font-1"); face.addProperty("style", "normal");
                face.addProperty("weight", 400); face.addProperty("format", "truetype"); face.addProperty("data", "AQIDBA==");
                payload.getAsJsonArray("fontFaces").add(face);
            });
            for (Map.Entry<String, Consumer<JsonObject>> entry : invalid.entrySet()) {
                JsonObject payload = captured.manifest.deepCopy();
                entry.getValue().accept(payload);
                DynamicSvgDocument document = new DynamicSvgDocument(captured.title, payload);
                Files.write(output, new byte[]{1, 2, 3});

                assertThatThrownBy(() -> document.write(output))
                        .as(entry.getKey()).isInstanceOf(IllegalStateException.class).hasMessageContaining("Invalid dynamic SVG manifest");

                assertThat(Files.readAllBytes(output)).as(entry.getKey()).containsExactly(1, 2, 3);
                assertThat(temporary.getRoot().list()).containsExactly("preserved.html");
            }
        }
    }

    static JsonObject linkIconBounds(int x) {
        JsonObject bounds = new JsonObject();
        bounds.addProperty("x", x);
        bounds.addProperty("y", 2);
        bounds.addProperty("width", 10);
        bounds.addProperty("height", 10);
        return bounds;
    }

    private static JsonObject firstLink(JsonObject payload) {
        return payload.getAsJsonArray("links").get(0).getAsJsonObject();
    }

    private static JsonObject firstNode(JsonObject payload) {
        return payload.getAsJsonArray("nodes").get(0).getAsJsonObject();
    }

    static JsonObject simulateEdge(JsonObject payload) {
        JsonObject link = firstLink(payload);
        link.getAsJsonObject("resolved").addProperty("shape", "EDGE_LIKE");
        link.add("geometry", JsonNull.INSTANCE);
        return link;
    }

    static JsonObject glyphPath(String d, String fillRule) {
        JsonObject path = new JsonObject();
        path.addProperty("d", d);
        path.addProperty("fillRule", fillRule);
        return path;
    }

    static JsonObject manifest(String html) {
        Matcher manifest = Pattern.compile("<script id=\"manifest\" type=\"application/json\">([\\s\\S]*?)</script>").matcher(html);
        assertThat(manifest.find()).isTrue();
        return JsonParser.parseString(manifest.group(1)).getAsJsonObject();
    }
}
