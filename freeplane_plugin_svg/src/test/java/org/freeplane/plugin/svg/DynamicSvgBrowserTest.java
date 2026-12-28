package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.swing.Icon;

import org.assertj.core.api.AutoCloseableSoftAssertions;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.map.FirstGroupNodeFlag;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.map.SummaryNodeFlag;
import org.freeplane.features.note.NoteController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.note.mindmapmode.MNoteController;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.IContentTransformer;
import org.freeplane.features.text.TextController;
import org.freeplane.features.url.FreeplaneUriConverter;
import org.freeplane.plugin.latex.LatexRenderer;
import org.freeplane.plugin.markdown.MarkdownRenderer;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.mockito.MockedStatic;
import org.openqa.selenium.By;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.Platform;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeDriverService;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.firefox.GeckoDriverService;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.WheelInput;
import org.openqa.selenium.safari.SafariDriver;
import org.openqa.selenium.safari.SafariDriverService;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

@RunWith(Parameterized.class)
public class DynamicSvgBrowserTest {
    @Parameterized.Parameters(name = "{0}")
    public static List<Object[]> browsers() {
        return Arrays.asList(new Object[]{"Chrome", "chromedriver"}, new Object[]{"Firefox", "geckodriver"},
                new Object[]{"Safari", "safaridriver"}, new Object[]{"Edge", "msedgedriver"});
    }

    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private final String browser;
    private final String executable;
    private WebDriver driver;
    private DynamicSvgTestMap map;
    private Path directory;
    private Path output;
    private NodeModel parent;
    private NodeModel leaf;
    private NodeModel hidden;
    private NodeModel throughHidden;
    private NodeModel internal;
    private NodeModel relative;
    private NodeModel custom;
    private NodeModel outside;
    private NodeModel summaryMember;
    private NodeModel summary;
    private NodeModel summaryLabel;

    public DynamicSvgBrowserTest(String browser, String executable) { this.browser = browser; this.executable = executable; }

    @Before
    public void openNativeExportInActualBrowser() throws Exception {
        Path path = driverOnPath(executable);
        Assume.assumeTrue("BLOCKED: " + browser + " requires an installed browser and " + executable + " on PATH", path != null);
        try {
            switch (browser) {
            case "Chrome": driver = new ChromeDriver(new ChromeDriverService.Builder().usingDriverExecutable(path.toFile()).build()); break;
            case "Firefox": driver = new FirefoxDriver(new GeckoDriverService.Builder().usingDriverExecutable(path.toFile()).build(),
                    new FirefoxOptions().setAcceptInsecureCerts(false)); break;
            case "Safari": driver = new SafariDriver(new SafariDriverService.Builder().usingDriverExecutable(path.toFile()).build()); break;
            case "Edge": driver = new EdgeDriver(new EdgeDriverService.Builder().usingDriverExecutable(path.toFile()).build()); break;
            default: throw new AssertionError(browser);
            }
        } catch (WebDriverException prerequisite) {
            Assume.assumeNoException("BLOCKED: " + browser + " browser/driver startup; Safari requires existing remote-automation permission", prerequisite);
        }
        assertThat(((HasCapabilities) driver).getCapabilities().getCapability("acceptInsecureCerts")).isEqualTo(false);
        driver.manage().window().setSize(new org.openqa.selenium.Dimension(1280, 900));
        map = new DynamicSvgTestMap();
        NodeModel root = map.model.getRootNode();
        parent = map.add(root, "parent", true);
        leaf = map.add(parent, "search target", false);
        map.details(leaf, "detail match");
        hidden = map.add(root, "EXCLUDED_ANCESTOR", true);
        throughHidden = map.add(hidden, "visible through hidden", false);
        NodeModel excluded = map.add(root, "EXCLUDED_OUTSIDE", false);
        NodeModel start = map.add(root, "", false);
        start.addExtension(FirstGroupNodeFlag.FIRST_GROUP);
        summaryMember = map.add(root, "member", false);
        summary = map.add(root, "", false);
        summary.addExtension(SummaryNodeFlag.SUMMARY);
        summaryLabel = map.add(summary, "summary label", false);
        internal = map.add(root, "internal link", false);
        relative = map.add(root, "relative link", false);
        custom = map.add(root, "custom link", false);
        outside = map.add(root, "outside link", false);
        map.hyperlink(internal, "#" + leaf.getID());
        map.hyperlink(relative, "linked.html");
        map.hyperlink(custom, "freeplane-test:open?value=1&next=2");
        map.hyperlink(outside, "#" + excluded.getID());
        map.connect(leaf, summaryMember);
        map.connect(summaryMember, summaryLabel);
        map.attach();
        map.filter(new Filter(node -> node != hidden && node != excluded, false, false, false, false, Filter.FilteredElement.NODE, null));
        Icon artwork = new Icon() {
            public int getIconWidth() { return 20; }
            public int getIconHeight() { return 20; }
            public void paintIcon(Component component, Graphics g, int x, int y) {
                Graphics2D graphics = (Graphics2D) g.create();
                try {
                    graphics.setPaint(new GradientPaint(x, y, Color.RED, x + 20, y + 20, Color.BLUE));
                    graphics.fillRect(x, y, 20, 20);
                    graphics.drawImage(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), x, y, null);
                } finally { graphics.dispose(); }
            }
        };
        map.icon(root, artwork);
        map.icon(summaryMember, artwork);
        directory = temporary.newFolder("source").toPath();
        output = directory.resolve("map.html");
        Files.write(directory.resolve("linked.html"), "<!doctype html><title>Relative link fixture</title>linked".getBytes(StandardCharsets.UTF_8));
        IExportEngine engine = SvgPluginTestInstallation.installExports(map).values().stream()
                .filter(ExportDynamicSvg.class::isInstance).findFirst().get();
        map.onEdt(() -> { engine.export(Collections.singletonList(root), output.toFile()); return null; });
        assertThat(Files.exists(output)).isTrue();
        open(output);
    }

    @After
    public void closeBrowserAndMap() throws Exception {
        try { if (driver != null) driver.quit(); }
        finally { if (map != null) map.close(); }
    }

    @Test
    public void opensLocallyWithInitialFolding() {
        assertThat(driver.getCurrentUrl()).startsWith("file:");
        assertThat(node(parent).isDisplayed()).isTrue();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(node(summaryLabel).isDisplayed()).isTrue();
        assertThat(driver.findElements(By.cssSelector(".crosslink"))).hasSize(1);
        assertThat(driver.findElements(By.cssSelector(".summary-edge[data-summary-id]"))).hasSize(1);
        assertThat(js("return performance.getEntriesByType('resource').filter(e => /^https?:/.test(e.name)).length")).isEqualTo(0L);
        assertNoPageErrors();
    }

    @Test
    public void displaysTheExportedMapBackgroundColor() throws Exception {
        map.onEdt(() -> { map.view.setBackground(new Color(18, 52, 171, 102)); return null; });
        Path file = directory.resolve("background.html");
        exportCurrentMap(file);

        open(file);

        assertThat(js("return getComputedStyle(document.getElementById('canvas')).backgroundColor"))
                .isEqualTo("rgba(18, 52, 171, 0.4)");
    }

    @Test
    public void foldControlsUpdateTheRenderedMap() {
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(driver.findElements(By.cssSelector(".crosslink"))).hasSize(2);
        node(parent).findElement(By.cssSelector(".toggle")).sendKeys(Keys.SPACE);
        assertThat(node(leaf).isDisplayed()).isFalse();
        node(map.model.getRootNode()).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(summaryLabel).isDisplayed()).isFalse();
        assertThat(driver.findElements(By.cssSelector(".crosslink"))).isEmpty();
        driver.findElement(By.id("expand-all")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(throughHidden).isDisplayed()).isTrue();
        assertThat(node(summaryLabel).isDisplayed()).isTrue();
        assertThat(driver.findElements(By.cssSelector("polygon[data-arrow-end]"))).hasSize(4);
        driver.findElement(By.id("collapse-all")).click();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(node(throughHidden).isDisplayed()).isFalse();
        assertThat(node(summaryLabel).isDisplayed()).isTrue();
        assertNoPageErrors();
    }

    @Test
    public void collapsesAllFromMixedFolding() throws Exception {
        String query = "quartz";
        NodeModel openBranch = map.add(map.model.getRootNode(), "open branch", false);
        NodeModel match = map.add(openBranch, query, false);
        map.attach();
        Path exported = directory.resolve("fold-all.html");
        exportCurrentMap(exported);
        driver.get(exported.toUri().toString());
        WebElement status = driver.findElement(By.id("status"));
        waitFor().until(browser -> status.getText().contains(" nodes"));

        WebElement search = driver.findElement(By.id("search"));
        search.sendKeys(query);
        assertSearchMatch(match, "1/1 matches");
        assertThat(node(leaf).isDisplayed()).isFalse();
        WebElement expand = driver.findElement(By.id("expand-all"));
        WebElement collapse = driver.findElement(By.id("collapse-all"));
        assertFoldingButton(expand, "Expand all");
        assertFoldingButton(collapse, "Collapse all");
        WebElement zoomIn = driver.findElement(By.id("zoom-in"));

        zoomIn.click();
        collapse.click();
        assertThat(node(parent).isDisplayed()).isTrue();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(node(match).isDisplayed()).isFalse();
        assertThat(search.getDomProperty("value")).isEqualTo(query);
        assertThat(status.getText()).contains(" · 1/1 matches");
        assertViewportIsFitted();

        zoomIn.click();
        collapse.click();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(node(match).isDisplayed()).isFalse();
        assertViewportIsFitted();

        zoomIn.click();
        expand.click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(match).isDisplayed()).isTrue();
        assertFoldingButton(expand, "Expand all");
        assertFoldingButton(collapse, "Collapse all");
        assertViewportIsFitted();
    }

    @Test
    public void redrawsLinesAndLinearPathsWhenFoldingMovesNodes() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel shiftingBranch = map.add(root, "shifting branch", true);
        map.add(shiftingBranch, "first descendant", false);
        map.add(shiftingBranch, "second descendant", false);
        map.add(shiftingBranch, "third descendant", false);
        NodeModel moving = map.add(root, "moving endpoint", false);
        for (NodeModel right : Arrays.asList(parent, shiftingBranch, moving))
            right.setSide(Side.BOTTOM_OR_RIGHT);
        map.connect(root, moving, ConnectorShape.LINE);
        map.connect(moving, moving, ConnectorShape.LINE);
        map.connect(leaf, moving, ConnectorShape.LINEAR_PATH);
        map.attach();
        Path file = directory.resolve("line-connectors.html");
        exportCurrentMap(file);
        open(file);

        assertThat(driver.findElements(connectorPath(leaf, moving))).isEmpty();
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        WebElement line = driver.findElement(connectorPath(root, moving));
        WebElement self = driver.findElement(connectorPath(moving, moving));
        WebElement linear = driver.findElement(connectorPath(leaf, moving));
        double[] lineBefore = pathCoordinates(line, 1);
        double[] selfBefore = pathCoordinates(self, 1);
        double[] bendsBefore = pathCoordinates(linear, 3);
        double[] arrowBefore = targetArrow(line, lineBefore);
        double[] selfArrowBefore = targetArrow(self, selfBefore);

        node(shiftingBranch).findElement(By.cssSelector(".toggle circle")).click();

        line = driver.findElement(connectorPath(root, moving));
        self = driver.findElement(connectorPath(moving, moving));
        linear = driver.findElement(connectorPath(leaf, moving));
        double[] lineAfter = pathCoordinates(line, 1);
        double[] selfAfter = pathCoordinates(self, 1);
        double[] bendsAfter = pathCoordinates(linear, 3);
        double[] arrowAfter = targetArrow(line, lineAfter);
        double[] selfArrowAfter = targetArrow(self, selfAfter);
        assertThat(lineAfter[3] - lineAfter[1]).isNotEqualTo(lineBefore[3] - lineBefore[1]);
        assertThat(lineAfter[2] - lineAfter[0]).isEqualTo(lineBefore[2] - lineBefore[0]);
        assertThat(alongAndPerpendicular(lineAfter, arrowAfter)).containsExactly(
                alongAndPerpendicular(lineBefore, arrowBefore), within(0.00001));
        assertThat(selfAfter[1]).isNotEqualTo(selfBefore[1]);
        assertThat(selfAfter[2] - selfAfter[0]).isEqualTo(selfBefore[2] - selfBefore[0]);
        assertThat(selfAfter[3] - selfAfter[1]).isEqualTo(selfBefore[3] - selfBefore[1]);
        assertThat(selfArrowAfter).containsExactly(selfArrowBefore, within(0.00001));
        assertThat(bendsAfter[7]).isNotEqualTo(bendsBefore[7]);
        for (int axis = 0; axis < 2; axis++) {
            assertThat(bendsAfter[2 + axis] - bendsAfter[axis]).isEqualTo(bendsBefore[2 + axis] - bendsBefore[axis]);
            assertThat(bendsAfter[4 + axis] - bendsAfter[6 + axis]).isEqualTo(bendsBefore[4 + axis] - bendsBefore[6 + axis]);
        }
        assertThat(connectorArrows(linear)).hasSize(2);

        driver.findElement(By.id("fit")).click();
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(driver.findElements(connectorPath(leaf, moving))).isEmpty();
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(driver.findElement(connectorPath(leaf, moving)).isDisplayed()).isTrue();
        assertNoPageErrors();
    }

    @Test
    public void preservesNodeAndSummaryEdgeColorsAfterFoldingAndUnfolding() throws Exception {
        map.setEdgeColor(parent, new Color(18, 52, 171, 102));
        map.setEdgeColor(leaf, Color.BLUE);
        map.setEdgeColor(summary, Color.RED);
        map.setEdgeColor(summaryLabel, Color.GREEN);
        Path file = directory.resolve("edge-colors.html");
        exportCurrentMap(file);
        open(file);

        assertThat(stroke(edgeTo(parent))).isEqualTo("rgba(18, 52, 171, 0.4)");
        assertThat(stroke(summaryBracket(summary))).isEqualTo("rgb(255, 0, 0)");
        assertThat(stroke(edgeTo(summaryLabel))).isEqualTo("rgb(0, 255, 0)");
        assertThat(driver.findElements(edgeTo(leaf))).isEmpty();

        WebElement rootToggle = node(map.model.getRootNode()).findElement(By.cssSelector(".toggle"));
        rootToggle.sendKeys(Keys.SPACE);
        assertThat(summaryBrackets()).isEmpty();
        rootToggle.sendKeys(Keys.SPACE);
        node(parent).findElement(By.cssSelector(".toggle circle")).click();

        assertThat(stroke(edgeTo(parent))).isEqualTo("rgba(18, 52, 171, 0.4)");
        assertThat(stroke(edgeTo(leaf))).isEqualTo("rgb(0, 0, 255)");
        assertThat(stroke(summaryBracket(summary))).isEqualTo("rgb(255, 0, 0)");
        assertThat(stroke(edgeTo(summaryLabel))).isEqualTo("rgb(0, 255, 0)");
        assertNoPageErrors();
    }

    private String stroke(By path) {
        return (String) js("return getComputedStyle(arguments[0]).stroke", driver.findElement(path));
    }

    @Test
    public void drawsSimulateEdgeAsAnEdgeWithoutChangingFolding() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel sibling = map.add(root, "same column", false);
        NodeModel left = map.add(root, "left branch", false);
        parent.setSide(Side.BOTTOM_OR_RIGHT);
        sibling.setSide(Side.BOTTOM_OR_RIGHT);
        left.setSide(Side.TOP_OR_LEFT);
        map.setEdgeColor(left, new Color(100, 150, 200, 102));
        map.setEdgeColor(leaf, Color.RED);
        map.connect(parent, leaf, ConnectorShape.EDGE_LIKE);
        map.connect(parent, sibling, ConnectorShape.EDGE_LIKE);
        map.connect(root, left, ConnectorShape.EDGE_LIKE);
        map.connect(sibling, sibling, ConnectorShape.EDGE_LIKE);
        map.attach();
        Path file = directory.resolve("simulate-edge.html");
        exportCurrentMap(file);
        open(file);

        assertThat(driver.findElements(connectorPath(parent, leaf))).isEmpty();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertSamePathAsParentChildEdge(root, left);
        assertThat(stroke(connectorPath(root, left))).isEqualTo("rgb(70, 105, 140)");
        assertThat(js("return Number(getComputedStyle(arguments[0]).strokeOpacity)",
                driver.findElement(connectorPath(root, left)))).isEqualTo(0.4);
        WebElement sameColumn = driver.findElement(connectorPath(parent, sibling));
        assertThat(sameColumn.isDisplayed()).isTrue();
        assertThat(sameColumn.getDomAttribute("d")).contains(" C");
        assertThat(((Number) js("return arguments[0].getTotalLength()", sameColumn)).doubleValue()).isPositive();
        assertThat(connectorArrows(sameColumn)).isEmpty();
        WebElement self = driver.findElement(connectorPath(sibling, sibling));
        assertThat(self.getDomAttribute("class")).isEqualTo("crosslink");
        assertThat(self.getDomAttribute("d")).contains(" C");
        assertThat(connectorArrows(self)).hasSize(2);

        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertSamePathAsParentChildEdge(parent, leaf);
        assertThat(stroke(connectorPath(parent, leaf))).isEqualTo("rgb(178, 0, 0)");

        node(parent).findElement(By.cssSelector(".toggle")).sendKeys(Keys.SPACE);
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(node(sibling).isDisplayed()).isTrue();
        assertThat(driver.findElements(connectorPath(parent, leaf))).isEmpty();
        assertThat(driver.findElement(connectorPath(parent, sibling)).isDisplayed()).isTrue();
        assertNoPageErrors();
    }

    private By connectorPath(NodeModel source, NodeModel target) {
        return By.cssSelector(".crosslink[data-source-id='" + source.getID() + "'][data-target-id='" + target.getID() + "']");
    }

    private List<WebElement> connectorArrows(WebElement path) {
        String nextArrow = "following-sibling::*[1][local-name()='polygon']";
        return path.findElements(By.xpath(nextArrow + " | " + nextArrow + "/" + nextArrow));
    }

    private double[] pathCoordinates(WebElement path, int segments) {
        String d = path.getDomAttribute("d");
        assertThat(d).startsWith("M").doesNotContain("C");
        assertThat(d.chars().filter(c -> c == 'L').count()).isEqualTo(segments);
        double[] coords = coordinates(d.replace('M', ' ').replace('L', ' '));
        assertThat(coords).hasSize(2 * (1 + segments));
        return coords;
    }

    private double[] coordinates(String value) {
        return Arrays.stream(value.trim().split("[,\\s]+")).mapToDouble(Double::parseDouble).toArray();
    }

    private double[] targetArrow(WebElement path, double[] line) {
        List<WebElement> arrows = connectorArrows(path);
        assertThat(arrows).hasSize(2);
        assertThat(arrows.get(0).getDomAttribute("data-arrow-end")).isEqualTo("source");
        double[] source = coordinates(arrows.get(0).getDomAttribute("points"));
        assertThat(source[0]).isCloseTo(line[0], within(0.00001));
        assertThat(source[1]).isCloseTo(line[1], within(0.00001));
        assertThat(arrows.get(1).getDomAttribute("data-arrow-end")).isEqualTo("target");
        double[] target = coordinates(arrows.get(1).getDomAttribute("points"));
        assertThat(target[0]).isCloseTo(line[2], within(0.00001));
        assertThat(target[1]).isCloseTo(line[3], within(0.00001));
        return new double[]{target[2] - target[0], target[3] - target[1]};
    }

    private double[] alongAndPerpendicular(double[] line, double[] offset) {
        double dx = line[2] - line[0], dy = line[3] - line[1];
        double length = Math.hypot(dx, dy);
        return new double[]{(dx * offset[0] + dy * offset[1]) / length,
                (dx * offset[1] - dy * offset[0]) / length};
    }

    private void assertSamePathAsParentChildEdge(NodeModel source, NodeModel target) {
        WebElement connector = driver.findElement(connectorPath(source, target));
        WebElement edge = driver.findElement(By.cssSelector("#edges .edge[data-target-id='" + target.getID() + "']"));
        assertThat(connector.getDomAttribute("d")).isEqualTo(edge.getDomAttribute("d"));
        assertThat(connector.getCssValue("stroke-width")).isEqualTo(edge.getCssValue("stroke-width"));
        assertThat(connectorArrows(connector)).isEmpty();
    }

    @Test
    public void opensWithLevel1BracketsBelowSummaryLabels() throws Exception {
        NodeModel start = map.addFirstGroupNode(summaryLabel, "visible nested group start");
        NodeModel nestedMember = map.add(summaryLabel, "nested summary member", false);
        NodeModel nestedSummary = map.addSummaryNode(summaryLabel, "nested summary label");
        map.attach();
        Path nested = directory.resolve("nested-summary.html");

        exportCurrentMap(nested);
        open(nested);

        assertThat(node(start).isDisplayed()).isTrue();
        assertThat(summaryBrackets()).hasSize(2);
        assertBracketOutsideMembers(summary, summaryMember);
        assertBracketOutsideMembers(nestedSummary, start, nestedMember);

        node(summaryLabel).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(nestedMember).isDisplayed()).isFalse();
        assertThat(summaryBrackets()).singleElement().isEqualTo(driver.findElement(summaryBracket(summary)));
        driver.findElement(By.id("search")).sendKeys("nested summary member");
        assertThat(node(nestedMember).isDisplayed()).isTrue();
        assertThat(driver.findElement(summaryBracket(nestedSummary)).isDisplayed()).isTrue();

        WebElement rootToggle = node(map.model.getRootNode()).findElement(By.cssSelector(".toggle"));
        rootToggle.sendKeys(Keys.SPACE);
        assertThat(summaryBrackets()).isEmpty();
        rootToggle.sendKeys(Keys.SPACE);
        assertThat(summaryBrackets()).hasSize(2);
        assertNoPageErrors();
    }

    @Test
    public void hidesEmptySummaryHelpersWithoutLosingTheirLabels() throws Exception {
        NodeModel branch = map.add(map.model.getRootNode(), "branch with a summary", false);
        map.addFirstGroupNode(branch, "");
        map.add(branch, "branch member", false);
        NodeModel marker = map.addSummaryNode(branch, "branch summary label");
        marker.setFolded(true);
        NodeModel label = marker.getChildAt(0);
        map.attach();
        Path file = directory.resolve("folded-summary-helper.html");

        exportCurrentMap(file);
        openExport(file);

        assertSummaryHelperNotDrawn(marker);
        assertThat(node(label).isDisplayed()).isTrue();
        assertEdgeRunsFromBracketToLabel(marker, label);

        node(branch).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(label).isDisplayed()).isFalse();
        assertThat(driver.findElements(summaryBracket(marker))).isEmpty();
        assertThat(driver.findElements(edgeTo(label))).isEmpty();

        driver.findElement(By.id("search")).sendKeys("branch summary label");
        assertSearchMatch(label, "1/1 matches");
        assertEdgeRunsFromBracketToLabel(marker, label);
        assertSummaryHelperNotDrawn(marker);
    }

    @Test
    public void findsTheLabelOfAnOmittedHigherLevelBracket() throws Exception {
        NodeModel root = map.model.getRootNode();
        summary.addExtension(FirstGroupNodeFlag.FIRST_GROUP);
        map.addFirstGroupNode(root, "");
        map.add(root, "second member", false);
        NodeModel secondSummary = map.addSummaryNode(root, "second summary label");
        NodeModel higherSummary = map.addSummaryNode(root, "higher-level summary label");
        higherSummary.setFolded(true);
        NodeModel higherLabel = higherSummary.getChildAt(0);
        map.attach();
        Path higherLevel = directory.resolve("higher-level-summary.html");
        DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, null, higherLevel));
        document.write(higherLevel);

        openExport(higherLevel);

        assertSummaryHelperNotDrawn(higherSummary);
        assertThat(node(higherLabel).isDisplayed()).isTrue();
        assertTreeEdgeStartsAtRoot(higherLabel);
        assertThat(summaryBrackets()).extracting(bracket -> bracket.getDomAttribute("data-summary-id"))
                .containsExactlyInAnyOrder(summary.getID(), secondSummary.getID());
        driver.findElement(By.id("search")).sendKeys("higher-level summary label");
        assertSearchMatch(higherLabel, "1/1 matches");
        assertThat(driver.findElements(summaryBracket(higherSummary))).isEmpty();
    }

    @Test
    public void opensWithoutSummaryBracketsFromOutlineView() throws Exception {
        NodeModel start = map.addFirstGroupNode(map.model.getRootNode(), "");
        NodeModel nestedStart = map.addFirstGroupNode(start, "");
        NodeModel child = map.add(nestedStart, "child of consecutive helpers", false);
        map.attach();
        map.useOutlineView();
        map.onEdt(() -> {
            summary.setFolded(true);
            map.node(summary).setFolded(true);
            return null;
        });
        Path outline = directory.resolve("outline.html");

        exportCurrentMap(outline);
        openExport(outline);

        assertThat(summaryBrackets()).isEmpty();
        assertSummaryHelperNotDrawn(summary);
        assertThat(node(summaryLabel).isDisplayed()).isTrue();
        assertTreeEdgeStartsAtRoot(summaryLabel);
        assertTreeEdgeStartsAtRoot(child);
        driver.findElement(By.id("search")).sendKeys("summary label");
        assertSearchMatch(summaryLabel, "1/1 matches");
        driver.findElement(By.id("expand-all")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(summaryLabel).isDisplayed()).isTrue();
        assertTreeEdgeStartsAtRoot(summaryLabel);
        assertTreeEdgeStartsAtRoot(child);
        assertSummaryHelperNotDrawn(summary);
        assertThat(summaryBrackets()).isEmpty();
    }

    @Test
    public void searchFindsTextAndDetailsInsideFoldedBranches() {
        driver.findElement(By.id("search")).sendKeys("detail match");
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(leaf).findElement(By.cssSelector(".node-highlight")).getAttribute("visibility")).isEqualTo("visible");
        assertCentered(leaf);
        driver.findElement(By.id("next")).click();
        assertCentered(leaf);
        driver.findElement(By.id("search")).clear();
        driver.findElement(By.id("search")).sendKeys("EXCLUDED_");
        assertThat(driver.findElement(By.id("status")).getText()).contains("No matches");
        assertNoPageErrors();
    }

    @Test
    public void searchDoesNotFindHiddenDetails() throws Exception {
        String hiddenDetails = "quartz details";
        summaryMember.addExtension(new DetailModel("plain", hiddenDetails, hiddenDetails, true));
        Path exported = directory.resolve("hidden-details.html");
        exportCurrentMap(exported);
        driver.get(exported.toUri().toString());
        WebElement status = driver.findElement(By.id("status"));
        waitFor().until(browser -> status.getText().contains(" nodes"));
        WebElement search = driver.findElement(By.id("search"));

        search.sendKeys(hiddenDetails);
        assertThat(status.getText()).contains("No matches");

        search.clear();
        search.sendKeys(summaryMember.getText());
        assertSearchMatch(summaryMember, "1/1 matches");
    }

    @Test
    public void navigatesMatchesInBothDirectionsFromTheToolbar() throws Exception {
        NodeModel root = map.model.getRootNode();
        NodeModel first = map.add(root, "navigation match one", false);
        NodeModel second = map.add(root, "navigation match two", false);
        NodeModel folded = map.add(root, "folded branch", true);
        NodeModel last = map.add(folded, "navigation match three", false);
        map.attach();
        Path exported = directory.resolve("search-navigation.html");
        exportCurrentMap(exported);
        driver.get(exported.toUri().toString());
        WebElement status = driver.findElement(By.id("status"));
        waitFor().until(browser -> status.getText().contains(" nodes"));
        assertThat(node(last).isDisplayed()).isFalse();
        WebElement search = driver.findElement(By.id("search"));

        search.sendKeys("navigation match");
        assertSearchMatch(first, "1/3 matches");
        assertThat(node(last).isDisplayed()).isFalse();

        WebElement previous = driver.findElement(By.cssSelector("#search + button#previous"));
        WebElement next = driver.findElement(By.cssSelector("#previous + button#next"));
        assertThat(previous.getText()).isEqualTo("←");
        assertThat(previous.getDomAttribute("title")).isEqualTo("Previous match");
        assertThat(previous.getAccessibleName()).isEqualTo("Previous match");
        previous.click();
        assertSearchMatch(last, "3/3 matches");
        assertThat(node(folded).findElement(By.cssSelector(".toggle")).getDomAttribute("aria-expanded"))
                .isEqualTo("true");

        next.click();
        assertSearchMatch(first, "1/3 matches");
        next.click();
        assertSearchMatch(second, "2/3 matches");
        previous.click();
        assertSearchMatch(first, "1/3 matches");
        search.sendKeys(Keys.ENTER);
        assertSearchMatch(second, "2/3 matches");

        search.sendKeys(" missing");
        String noMatches = status.getText();
        assertThat(noMatches).contains("No matches");
        WebElement viewport = driver.findElement(By.id("viewport"));
        String before = viewport.getDomAttribute("transform");
        previous.click();
        assertThat(status.getText()).isEqualTo(noMatches);
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(before);
    }

    @Test
    public void clearsSearchFieldOnReload() throws Exception {
        note(leaf, "plain", "Note before reloading");
        Path exported = directory.resolve("search-reload.html");
        exportCurrentMap(exported);
        openExport(exported);
        assertThat(node(leaf).isDisplayed()).isFalse();
        WebElement search = driver.findElement(By.id("search"));
        assertThat(search.getDomAttribute("autocomplete")).isEqualTo("off");
        search.sendKeys("search target");
        assertSearchMatch(leaf, "1/1 matches");
        chooseNoteSize(50);
        assertThat(noteContent().getText()).isEqualTo("Note before reloading");

        driver.navigate().refresh();
        waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));

        assertThat(driver.findElement(By.id("search")).getDomProperty("value")).isEmpty();
        assertThat(driver.findElement(By.id("status")).getText()).doesNotContain("matches");
        assertThat(driver.findElements(By.cssSelector(".node-highlight[visibility='visible']"))).isEmpty();
        assertThat(node(leaf).isDisplayed()).isFalse();
        assertThat(notePanel().isDisplayed()).isFalse();
        driver.findElement(By.id("search")).sendKeys("search target");
        assertSearchMatch(leaf, "1/1 matches");
        assertNoteSizeSelected(0);
        assertThat(noteContent().isDisplayed()).isFalse();
    }

    @Test
    public void internalLinksRevealAndCenterTargets() throws Exception {
        note(leaf, "plain", "Note from the target node");
        loadNotes("link-note.html");
        clickLink(node(internal).findElement(By.cssSelector("a.node-link")));
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertCentered(leaf);
        assertThat(driver.getWindowHandles()).hasSize(1);
        assertSelected(leaf);
        chooseNoteSize(50);
        assertThat(noteContent().getText()).isEqualTo("Note from the target node");
        assertThat(js("return document.getElementById('canvas').classList.contains('dragging')")).isEqualTo(false);
        assertNoPageErrors();
    }

    @Test
    public void selectsLinkedNodesWithoutFollowingLinks() throws Exception {
        note(internal, "plain", "Note on a same-map link");
        note(relative, "plain", "Note on a link outside the export");
        loadNotes("select-linked-nodes.html");
        String location = driver.getCurrentUrl();

        clickNode(internal);
        assertSelected(internal);
        chooseNoteSize(25);
        assertThat(noteContent().getText()).isEqualTo("Note on a same-map link");
        clickNode(internal);
        assertSelected(internal);
        assertThat(node(leaf).isDisplayed()).isFalse();

        driver.findElement(By.id("fit")).click();
        clickNode(relative);
        clickNode(relative);
        assertSelected(relative);
        assertThat(noteContent().getText()).isEqualTo("Note on a link outside the export");
        assertThat(driver.getWindowHandles()).hasSize(1);
        assertThat(driver.getCurrentUrl()).isEqualTo(location);
        assertNoPageErrors();
    }

    @Test
    public void usesPaintedLinkIconsAndAddsOnlyMissingIcons() throws Exception {
        map.hyperlink(parent, "#" + summaryMember.getID());
        Rectangle2D painted = map.onEdt(() -> map.linkIcon(parent));
        loadNotes("painted-link-icon.html");
        WebElement paintedLink = node(parent).findElement(By.cssSelector("a.node-link"));
        WebElement hitarea = paintedLink.findElement(By.cssSelector(".link-hitarea"));
        assertThat(node(parent).findElements(By.cssSelector("a.node-link"))).hasSize(1);
        assertThat(paintedLink.findElements(By.tagName("svg"))).isEmpty();
        assertThat(Double.parseDouble(hitarea.getDomAttribute("x"))).isCloseTo(painted.getX(), within(0.001));
        assertThat(Double.parseDouble(hitarea.getDomAttribute("width"))).isCloseTo(painted.getWidth(), within(0.001));

        int hitWidth = hitarea.getSize().width;
        new Actions(driver).moveToElement(hitarea, -hitWidth / 2 - Math.max(2, hitWidth / 4), 0).click().perform();
        assertSelected(parent);
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        assertSelected(parent);
        assertThat(driver.getWindowHandles()).hasSize(1);

        assertThat(js("arguments[0].focus(); return document.activeElement === arguments[0];", paintedLink)).isEqualTo(true);
        new Actions(driver).sendKeys(Keys.ENTER).perform();
        assertSelected(summaryMember);
        assertCentered(summaryMember);

        driver.findElement(By.id("fit")).click();
        WebElement addedLink = node(relative).findElement(By.cssSelector("a.node-link"));
        assertThat(addedLink.findElements(By.tagName("svg"))).hasSize(1);
        assertThat(js("return arguments[0].getBoundingClientRect().right <= arguments[1].getBoundingClientRect().left;",
                node(relative).findElement(By.cssSelector(".artwork")), addedLink.findElement(By.cssSelector(".link-hitarea")))).isEqualTo(true);
        clickLink(addedLink);
        waitFor().until(browser -> browser.getWindowHandles().size() == 2);
        assertNoPageErrors();
    }

    @Test
    public void preservesBrowserNavigationForOtherLinks() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "plain", "Note on the selected node");
        note(custom, "plain", "Note on the custom link node");
        note(outside, "plain", "Note on the out-of-scope link node");
        loadNotes("browser-navigation.html");
        List<NodeModel> browserLinks = Arrays.asList(custom, outside);

        for (NodeModel link : browserLinks) {
            assertLinkAllowsBrowserNavigation(link);
            assertThat(visibleHighlights()).isEmpty();
            assertThat(notePanel().isDisplayed()).isFalse();
        }

        clickNode(root);
        chooseNoteSize(25);
        driver.findElement(By.id("fit")).click();
        for (NodeModel link : browserLinks) {
            assertLinkAllowsBrowserNavigation(link);
            assertSelected(root);
            assertNoteSizeSelected(25);
            assertThat(noteContent().getText()).isEqualTo("Note on the selected node");
        }
        assertNoPageErrors();
    }

    private void assertLinkAllowsBrowserNavigation(NodeModel link) {
        WebElement anchor = node(link).findElement(By.cssSelector("a.node-link"));
        assertThat(anchor.getDomAttribute("href")).isEqualTo(org.freeplane.features.link.NodeLinks.getLinkAsString(link));
        js("window.navigationWasPrevented=null; document.addEventListener('click', e => { window.navigationWasPrevented=e.defaultPrevented; e.preventDefault(); }, { once: true });");
        clickLink(anchor);
        assertThat(js("return window.navigationWasPrevented")).isEqualTo(false);
    }

    @Test
    public void relativeLinksWorkAfterMovingTheDirectoryTree() throws Exception {
        Path moved = temporary.getRoot().toPath().resolve("moved");
        Files.move(directory, moved);
        open(moved.resolve("map.html"));
        String originalWindow = driver.getWindowHandle();
        WebElement anchor = node(relative).findElement(By.cssSelector("a.node-link"));
        assertThat(anchor.getDomAttribute("href")).isEqualTo("linked.html");
        clickLink(anchor);
        waitFor().until(browser -> browser.getWindowHandles().size() == 2);
        assertThat(visibleHighlights()).isEmpty();
        driver.switchTo().window(driver.getWindowHandles().stream().filter(handle -> !handle.equals(originalWindow)).findFirst().get());
        assertThat(driver.getCurrentUrl()).isEqualTo(moved.resolve("linked.html").toUri().toString());
        assertThat(driver.getTitle()).isEqualTo("Relative link fixture");
    }

    @Test
    public void opensTargetNodeInAnotherExport() throws Exception {
        Path targetDirectory = Files.createDirectory(directory.resolve("details"));
        Path targetMapFile = targetDirectory.resolve("Task list.mm");
        Path targetExport = targetDirectory.resolve("Task list.html");
        NodeModel target;
        try (DynamicSvgTestMap targetMap = new DynamicSvgTestMap()) {
            targetMap.model.setURL(targetMapFile.toUri().toURL());
            NodeModel branch = targetMap.add(targetMap.model.getRootNode(), "folded branch", true);
            target = targetMap.add(branch, "linked target", false);
            note(target, "plain", "Note on the linked target");
            targetMap.attach();
            exportMap(targetMap, targetExport);
        }
        capturePageErrors(targetExport);
        Path sourceDirectory = Files.createDirectory(directory.resolve("plan"));
        map.model.setURL(sourceDirectory.resolve("map.mm").toUri().toURL());
        String fragment = "#" + target.getID();
        map.hyperlink(relative, "../details/Task%20list.mm" + fragment);
        map.hyperlink(custom, new FreeplaneUriConverter().freeplaneUriForFile(targetMapFile.toUri() + fragment));
        Path sourceExport = sourceDirectory.resolve("linked-maps.html");
        exportCurrentMap(sourceExport);
        Path moved = Files.move(directory, directory.resolveSibling("moved-exports"));
        Path movedTarget = moved.resolve(directory.relativize(targetExport));
        open(moved.resolve(directory.relativize(sourceExport)));
        NodeModel sourceRoot = map.model.getRootNode();
        clickNode(sourceRoot);
        String sourceWindow = driver.getWindowHandle();

        for (NodeModel linked : Arrays.asList(relative, custom)) {
            WebElement anchor = node(linked).findElement(By.cssSelector("a.node-link"));
            assertThat(anchor.getDomAttribute("href")).isEqualTo("../details/Task%20list.html" + fragment);
            clickLink(anchor);

            waitFor().until(browser -> browser.getWindowHandles().size() == 2);
            assertSelected(sourceRoot);
            driver.switchTo().window(driver.getWindowHandles().stream()
                    .filter(handle -> !handle.equals(sourceWindow)).findFirst().get());
            waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));
            URI destination = URI.create(driver.getCurrentUrl());
            assertThat(destination.getScheme()).isEqualTo("file");
            assertThat(destination.getPath()).isEqualTo(movedTarget.toUri().getPath());
            assertThat(destination.getFragment()).isEqualTo(target.getID());
            assertThat(node(target).isDisplayed()).isTrue();
            assertSelected(target);
            assertCentered(target);
            assertNoteSizeSelected(0);
            chooseNoteSize(25);
            assertThat(noteContent().getText()).isEqualTo("Note on the linked target");
            assertNoPageErrors();
            driver.close();
            driver.switchTo().window(sourceWindow);
        }
    }

    @Test
    public void keepsInitialViewWhenLinkedNodeIsNotExported() {
        String initialView = driver.findElement(By.id("viewport")).getDomAttribute("transform");
        String url = output.toUri().toString();

        for (String fragment : Arrays.asList("#" + hidden.getID(), "#missing-node", "#at(parent)")) {
            driver.get("about:blank");
            driver.get(url + fragment);

            waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));
            assertThat(node(leaf).isDisplayed()).as(fragment).isFalse();
            assertThat(visibleHighlights()).as(fragment).isEmpty();
            assertThat(driver.findElement(By.id("viewport")).getDomAttribute("transform")).as(fragment).isEqualTo(initialView);
            assertNoPageErrors();
        }
    }

    @Test
    public void placesTheNotePanelUsingTheExportedPosition() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "plain", "Note retained on resize");
        for (String position : Arrays.asList("top", "left", "right", "bottom")) {
            when(map.resources.getProperty("note_location")).thenReturn(position);
            resizeViewport(1200);
            loadNotes("note-" + position + ".html");
            clickNode(root);
            chooseNoteSize(50);
            assertNotePosition(position);
            assertNoteShare(50, isSidePosition(position));

            resizeViewport(850);

            assertNotePosition(isSidePosition(position) ? "bottom" : position);
            assertNoteShare(50, false);
            assertThat(noteContent().getText()).isEqualTo("Note retained on resize");
            assertSelected(root);
            resizeViewport(1200);
            assertNotePosition(position);
            assertNoteShare(50, isSidePosition(position));
            assertNoteSizeSelected(50);
            assertThat(noteContent().getText()).isEqualTo("Note retained on resize");
            assertNoPageErrors();
        }
    }

    @Test
    public void sizesTheNotePanelWithoutUsingNoteContent() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "plain", "Short note");
        note(summaryMember, "html", "<html><body>" + String.join("", Collections.nCopies(100, "<p>Long note line</p>")) + "</body></html>");
        resizeViewport(1200);
        for (String position : Arrays.asList("bottom", "left")) {
            when(map.resources.getProperty("note_location")).thenReturn(position);
            loadNotes("note-size-" + position + ".html");
            WebElement canvas = driver.findElement(By.id("canvas"));
            boolean horizontal = isSidePosition(position);
            clickNode(root);
            WebElement heading = notePanel().findElement(By.tagName("h2"));
            assertThat(heading.getText()).isEqualTo("Notes");
            assertNoteSizeSelected(0);
            assertThat(noteContent().isDisplayed()).isFalse();
            assertNotePosition(position);
            Number closedShare = noteShare(horizontal);
            assertThat(closedShare.doubleValue()).isBetween(0.0, 0.25);
            for (int percent : Arrays.asList(25, 50, 75)) {
                chooseNoteSize(percent);
                assertNoteShare(percent, horizontal);
                assertNotePosition(position);
            }
            chooseNoteSize(50);
            driver.findElement(By.id("fit")).click();
            clickNode(summaryMember);
            assertThat(noteContent().getText()).startsWith("Long note line");
            assertNoteShare(50, horizontal);
            int headingY = heading.getLocation().getY();
            org.openqa.selenium.Rectangle mapBounds = canvas.getRect();
            noteContent().sendKeys(Keys.END);
            waitFor().until(browser -> ((Number) js("return arguments[0].scrollTop;", noteContent())).doubleValue() > 0);
            assertThat(heading.getLocation().getY()).isEqualTo(headingY);
            assertThat(canvas.getRect()).isEqualTo(mapBounds);

            String fitted = driver.findElement(By.id("viewport")).getDomAttribute("transform");
            chooseNoteSize(100);
            assertNoteShare(100, horizontal);
            assertThat(canvas.isDisplayed()).isFalse();
            assertThat(js("arguments[0].focus(); return document.activeElement === arguments[0];",
                    canvas.findElement(By.cssSelector("a.node-link")))).isEqualTo(false);
            driver.findElement(By.id("fit")).click();
            assertThat(driver.findElement(By.id("viewport")).getDomAttribute("transform")).isEqualTo(fitted);
            chooseNoteSize(50);
            assertThat(canvas.isDisplayed()).isTrue();
            assertNoteShare(50, horizontal);
            chooseNoteSize(0);
            assertThat(noteContent().isDisplayed()).isFalse();
            assertThat(noteShare(horizontal)).isEqualTo(closedShare);
            assertNoPageErrors();
        }
    }

    @Test
    public void updatesTheNotePanelWhenNodesAreClicked() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "html", "<html><body><p><strong>First note</strong></p></body></html>");
        note(summaryMember, "html", "<html><body><p><em>Second note</em></p></body></html>");
        loadNotes("click-notes.html");
        assertThat(notePanel().isDisplayed()).isFalse();
        WebElement viewport = driver.findElement(By.id("viewport"));
        String transform = viewport.getDomAttribute("transform");

        clickNode(root);

        assertSelected(root);
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(transform);
        assertNoteSizeSelected(0);
        chooseNoteSize(50);
        assertThat(noteContent().getShadowRoot().findElement(By.cssSelector("strong")).getText()).isEqualTo("First note");
        emptyMapSpace().click().perform();
        assertThat(visibleHighlights()).isEmpty();
        assertNoteSizeSelected(50);
        assertThat(noteContent().getText()).isEqualTo("First note");

        chooseNoteSize(0);
        clickNode(summaryMember);
        assertNoteSizeSelected(0);
        assertThat(noteContent().isDisplayed()).isFalse();
        chooseNoteSize(50);
        assertThat(noteContent().getShadowRoot().findElement(By.cssSelector("em")).getText()).isEqualTo("Second note");
        driver.findElement(By.id("fit")).click();
        clickNode(parent);
        assertSelected(parent);
        assertThat(notePanel().isDisplayed()).isFalse();
        clickNode(root);
        assertNoteSizeSelected(50);
        assertThat(noteContent().getText()).isEqualTo("First note");
        assertNoPageErrors();
    }

    @Test
    public void leavesSelectionUnchangedWhenPanningOrFolding() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "plain", "Keep this note");
        loadNotes("pan-with-note.html");
        clickNode(root);
        chooseNoteSize(50);
        String before = driver.findElement(By.id("viewport")).getDomAttribute("transform");

        emptyMapSpace().clickAndHold().moveByOffset(30, 20).release().perform();
        assertThat(driver.findElement(By.id("viewport")).getDomAttribute("transform")).isNotEqualTo(before);
        driver.findElement(By.id("fit")).click();
        node(parent).findElement(By.cssSelector(".toggle circle")).click();
        assertThat(node(leaf).isDisplayed()).isTrue();
        driver.findElement(By.id("fit")).click();
        Keys key = ((HasCapabilities) driver).getCapabilities().getPlatformName().is(Platform.MAC)
                ? Keys.COMMAND : Keys.CONTROL;
        new Actions(driver).keyDown(key).moveToElement(node(leaf).findElement(By.cssSelector(".artwork")))
                .click().keyUp(key).perform();

        assertSelected(root);
        assertThat(noteContent().getText()).isEqualTo("Keep this note");
        assertNoPageErrors();
    }

    @Test
    public void searchSelectsNodesAndUpdatesTheirNotes() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "plain", "Quartz phrase from the root");
        note(leaf, "html", "<html><body><p>Quartz<br>phrase from the leaf</p></body></html>");
        note(summaryMember, "plain", "Different note");
        loadNotes("search-notes.html");
        WebElement search = driver.findElement(By.id("search"));
        assertThat(node(leaf).isDisplayed()).isFalse();

        search.sendKeys("quartz phrase");
        assertSearchMatch(root, "1/2 matches");
        driver.findElement(By.id("next")).click();
        assertSearchMatch(leaf, "2/2 matches");
        assertNoteSizeSelected(0);
        assertThat(noteContent().isDisplayed()).isFalse();
        chooseNoteSize(50);
        assertThat(noteContent().getText()).contains("from the leaf");
        search.clear();
        search.sendKeys("member");
        assertSearchMatch(summaryMember, "1/1 matches");
        assertThat(noteContent().getText()).isEqualTo("Different note");

        chooseNoteSize(100);
        search.clear();
        search.sendKeys("from the leaf");
        assertSelected(leaf);
        assertThat(driver.findElement(By.id("canvas")).isDisplayed()).isFalse();
        assertThat(noteContent().getText()).contains("from the leaf");
        chooseNoteSize(50);
        assertSearchMatch(leaf, "1/1 matches");

        clearSearchWithBackspace(search);
        assertThat(visibleHighlights()).isEmpty();
        assertNoteSizeSelected(50);
        assertThat(noteContent().getText()).contains("from the leaf");

        search.sendKeys("quartz phrase");
        assertSearchMatch(root, "1/2 matches");
        WebElement viewport = driver.findElement(By.id("viewport"));
        String before = viewport.getDomAttribute("transform");
        chooseNoteSize(100);
        driver.findElement(By.id("next")).click();
        assertSelected(leaf);
        clearSearchWithBackspace(search);
        chooseNoteSize(50);
        assertThat(visibleHighlights()).isEmpty();
        assertThat(noteContent().getText()).contains("from the leaf");
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(before);
        assertNoPageErrors();
    }

    @Test
    public void rendersMarkdownAndLatexNotesInALocalExport() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "markdown", "**Bold Markdown**");
        String latex = "$x^{17} + y$";
        note(parent, "latex", latex);
        when(map.resources.getLengthQuantityProperty("latex_interline_spacing")).thenReturn(new Quantity<>(2, LengthUnit.pt));
        MNoteController noteController = mock(MNoteController.class);
        when(map.mode.getExtension(NoteController.class)).thenReturn(noteController);
        when(noteController.getNoteContentType(any())).thenAnswer(call -> NoteModel.getNoteContentType(call.getArgument(0)));
        TextController text = map.mode.getExtension(TextController.class);
        List<IContentTransformer> transformers = Arrays.asList(new LatexRenderer(), new MarkdownRenderer());
        when(text.getTransformedObject(any(), any(), any(), any())).thenAnswer(call -> {
            Object content = call.getArgument(2);
            for (IContentTransformer transformer : transformers)
                content = transformer.transformContent(call.getArgument(0), call.getArgument(1), content,
                        text, IContentTransformer.Mode.VIEW, call.getArgument(3));
            return content;
        });
        loadNotes("markdown-latex-notes.html");
        assertThat(driver.getCurrentUrl()).startsWith("file:");
        clickNode(root);
        chooseNoteSize(50);
        assertThat(noteContent().getShadowRoot().findElement(By.cssSelector("strong")).getText()).isEqualTo("Bold Markdown");

        driver.findElement(By.id("search")).sendKeys("x^{17}");

        assertSearchMatch(parent, "1/1 matches");
        WebElement formula = noteContent().getShadowRoot().findElement(By.cssSelector("img"));
        assertThat(formula.getDomAttribute("alt")).isEqualTo(latex);
        waitFor().until(browser -> ((Number) js("return arguments[0].naturalWidth", formula)).intValue() > 0);
        String src = formula.getDomAttribute("src"), prefix = "data:image/png;base64,";
        assertThat(src).startsWith(prefix);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(src.substring(prefix.length()))));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isPositive();
        assertThat(image.getHeight()).isPositive();
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        assertThat(Arrays.stream(pixels).anyMatch(pixel -> (pixel >>> 24) > 0)).isTrue();
        assertNoPageErrors();
    }

    @Test
    public void omitsTheNotePanelWhenNoExportedNodeHasANote() throws Exception {
        note(hidden, "plain", "Note outside the filter");
        loadNotes("no-exported-notes.html");

        assertThat(driver.findElements(By.id("note-panel"))).isEmpty();
        driver.findElement(By.id("search")).sendKeys("Note outside the filter");
        assertThat(driver.findElement(By.id("status")).getText()).contains("No matches");
        assertNoPageErrors();
    }

    @Test
    public void keepsNoteMarkupReadOnly() throws Exception {
        NodeModel root = map.model.getRootNode();
        note(root, "html", "<html><body><p><strong>Formatted note</strong>"
                + " <a href='linked.html'>Ordinary link</a>"
                + " <a href='javascript:window.noteScriptRan=true'>Disallowed link</a></p>"
                + "<script>window.noteScriptRan=true</script><form><input value='Editable'></form>"
                + "<img src='https://example.invalid/external.png' alt='External image' onerror='window.noteScriptRan=true'>"
                + "</body></html>");
        loadNotes("read-only-note.html");
        clickNode(root);
        chooseNoteSize(50);

        WebElement note = noteContent();
        assertThat(note.getShadowRoot().findElement(By.cssSelector("strong")).getText()).isEqualTo("Formatted note");
        assertThat(note.getShadowRoot().findElement(By.cssSelector("a[href]")).getDomAttribute("href")).isEqualTo("linked.html");
        assertThat(note.getShadowRoot().findElements(By.cssSelector("script, form, input, img, [onerror], [href^='javascript:']"))).isEmpty();
        assertThat(note.getText()).contains("External image", "Disallowed link");
        assertThat(js("return Boolean(window.noteScriptRan)")).isEqualTo(false);
        assertNoPageErrors();
    }

    @Test
    public void rejectsInvalidMapBackgroundColorInTheBrowser() throws Exception {
        String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);

        payload.remove("mapBackgroundColor");
        assertManifestRejected(html, payload, "missing background", "Invalid dynamic SVG schema");
        payload.addProperty("mapBackgroundColor", true);
        assertManifestRejected(html, payload, "non-string background", "Invalid map background color");
        payload.addProperty("mapBackgroundColor", "#123456");
        assertManifestRejected(html, payload, "missing background opacity", "Invalid map background color");
    }

    @Test
    public void rejectsInvalidEdgeColorsInTheBrowser() throws Exception {
        String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);
        JsonObject branch = manifestNode(payload, parent);

        branch.remove("edgeColor");
        assertManifestRejected(html, payload, "missing edge color", "Invalid dynamic SVG schema");
        branch.addProperty("edgeColor", true);
        assertManifestRejected(html, payload, "non-string edge color", "Invalid edge color");
        branch.addProperty("edgeColor", "#123456zz");
        assertManifestRejected(html, payload, "malformed edge color", "Invalid edge color");

        JsonObject invalid = DynamicSvgDocumentTest.manifest(html);
        JsonObject style = DynamicSvgDocumentTest.simulateEdge(invalid).getAsJsonObject("resolved");
        style.addProperty("color", "#12345678");
        assertManifestRejected(html, invalid, "invalid Simulate edge color", "Invalid connector color");
        style.addProperty("color", "#123456");
        style.addProperty("alpha", -1);
        assertManifestRejected(html, invalid, "invalid Simulate edge opacity", "Invalid connector color");
    }

    @Test
    public void rejectsInvalidNoteFieldsInTheBrowser() throws Exception {
        Path valid = directory.resolve("valid-note-payload.html");
        exportCurrentMap(valid);
        String html = new String(Files.readAllBytes(valid), StandardCharsets.UTF_8);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);
        for (String error : Arrays.asList("hidden note", "wrong type", "invalid position")) {
            JsonObject invalid = payload.deepCopy();
            JsonObject hiddenNode = manifestNode(invalid, hidden);
            String expected;
            if (error.equals("hidden note")) {
                hiddenNode.addProperty("noteHtml", "<p>Hidden note</p>");
                expected = "Hidden node contains content";
            } else if (error.equals("wrong type")) {
                hiddenNode.addProperty("noteHtml", true);
                expected = "Invalid note fields";
            } else {
                invalid.addProperty("notePanelPosition", "middle");
                expected = "Invalid note panel position";
            }
            assertManifestRejected(html, invalid, error, expected);
        }
    }

    @Test
    public void rejectsInvalidLinkIconBoundsInTheBrowser() throws Exception {
        String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);
        for (String error : Arrays.asList("missing bounds", "malformed bounds", "bounds outside artwork", "bounds on unlinked node", "bounds on hidden node")) {
            JsonObject invalid = payload.deepCopy();
            JsonObject linked = manifestNode(invalid, internal);
            String expected = "Invalid link icon bounds";
            switch (error) {
            case "missing bounds":
                linked.remove("linkIconBounds");
                expected = "Invalid dynamic SVG schema";
                break;
            case "malformed bounds":
                linked.addProperty("linkIconBounds", true);
                expected = "Invalid dynamic SVG schema";
                break;
            case "bounds outside artwork":
                linked.add("linkIconBounds", DynamicSvgDocumentTest.linkIconBounds(1_000_000));
                break;
            case "bounds on unlinked node":
                manifestNode(invalid, parent).add("linkIconBounds", DynamicSvgDocumentTest.linkIconBounds(2));
                break;
            case "bounds on hidden node":
                manifestNode(invalid, hidden).add("linkIconBounds", DynamicSvgDocumentTest.linkIconBounds(2));
                break;
            default:
                throw new AssertionError(error);
            }
            assertManifestRejected(html, invalid, error, expected);
        }
    }

    private JsonObject manifestNode(JsonObject payload, NodeModel node) {
        return payload.getAsJsonArray("nodes").asList().stream().map(n -> n.getAsJsonObject())
                .filter(n -> n.get("id").getAsString().equals(node.getID())).findFirst().get();
    }

    private void assertManifestRejected(String html, JsonObject invalid, String name, String expected) throws Exception {
        Matcher manifest = Pattern.compile("(?s)<script id=\"manifest\" type=\"application/json\">(.*?)</script>").matcher(html);
        assertThat(manifest.find()).isTrue();
        String json = new GsonBuilder().serializeNulls().create().toJson(invalid);
        Path file = directory.resolve(name.replace(' ', '-') + ".html");
        Files.write(file, (html.substring(0, manifest.start(1)) + json + html.substring(manifest.end(1)))
                .getBytes(StandardCharsets.UTF_8));
        capturePageErrors(file);

        driver.get(file.toUri().toString());

        waitFor().until(browser -> (Boolean) js("return window.testPageErrors.some(e => e.includes(arguments[0]))", expected));
        assertThat(driver.findElements(By.cssSelector("[data-node-id], #note-panel"))).isEmpty();
    }

    private void clickLink(WebElement anchor) {
        new Actions(driver).moveToElement(anchor.findElement(By.cssSelector(".link-hitarea"))).click().perform();
    }

    @Test
    public void keepsToolbarButtonsStationaryWhenStatusTextChanges() throws Exception {
        WebElement title = driver.findElement(By.cssSelector("header h1"));
        WebElement expand = driver.findElement(By.id("expand-all"));
        WebElement status = driver.findElement(By.id("status"));
        String initialStatus = status.getText();
        List<?> initialPositions = toolbarButtonPositions();

        expand.click();

        assertThat(status.getText()).isNotEqualTo(initialStatus);
        assertThat(toolbarButtonPositions()).isEqualTo(initialPositions);
        assertThat(expand.getLocation().x - title.getRect().x - title.getRect().width).isBetween(11, 13);

        resizeViewport(760);
        map.model.getRootNode().setUserObject("A long map title that does not fit next to the toolbar");
        openMapAtZoom(1.5f);
        assertThat(js("const title = document.querySelector('header h1'); return title.scrollWidth > title.clientWidth;"))
                .isEqualTo(true);
        List<?> narrowPositions = toolbarButtonPositions();
        driver.findElement(By.id("search")).sendKeys("search target");
        assertThat(driver.findElement(By.id("status")).getText()).contains("1/1 matches");
        assertThat(toolbarButtonPositions()).isEqualTo(narrowPositions);
    }

    private List<?> toolbarButtonPositions() {
        return (List<?>) js("return Array.from(document.querySelectorAll('header button'), button => {"
                + "const box = button.getBoundingClientRect(); return [box.x, box.y]; });");
    }

    @Test
    public void opensAtTheExportedZoom() throws Exception {
        openMapAtZoom(1.496f);
        assertThat(viewportScale()).isCloseTo(1.5, within(0.00001));

        String linked = driver.getCurrentUrl() + "#" + leaf.getID();
        driver.get("about:blank");
        driver.get(linked);
        waitFor().until(browser -> !visibleHighlights().isEmpty());
        assertCentered(leaf);
        assertThat(viewportScale()).isCloseTo(1.5, within(0.00001));
    }

    @Test
    public void positionsRootProportionallyToVisibleMapBounds() throws Exception {
        try (DynamicSvgTestMap branches = new DynamicSvgTestMap()) {
            NodeModel root = branches.model.getRootNode();
            openBranches(branches, "root-only.html", null);
            assertRootPosition(root, 0.5, 0.5);

            NodeModel filtered = branches.add(root, "filtered", true);
            branches.add(filtered, "folded descendant", false);
            NodeModel right = branches.add(root, "right", false);
            filtered.setSide(Side.BOTTOM_OR_RIGHT);
            right.setSide(Side.BOTTOM_OR_RIGHT);
            openBranches(branches, "right-below.html", filtered);
            assertRootPosition(root, 0, 0);

            NodeModel left = branches.add(root, "left", true);
            left.setSide(Side.TOP_OR_LEFT);
            branches.add(left, "folded left", false);
            branches.add(right, "visible right", false);
            branches.onEdt(() -> { branches.view.setZoom(1.5f); return null; });
            openBranches(branches, "asymmetric.html", filtered);
            assertRootPosition(root, 1.0 / 3, 0);
        }

        try (DynamicSvgTestMap branches = new DynamicSvgTestMap()) {
            NodeModel root = branches.model.getRootNode();
            NodeModel left = branches.add(root, "left", false);
            NodeModel filtered = branches.add(root, "filtered", true);
            branches.add(filtered, "folded descendant", false);
            left.setSide(Side.TOP_OR_LEFT);
            filtered.setSide(Side.TOP_OR_LEFT);
            openBranches(branches, "left-above.html", filtered);
            assertRootPosition(root, 1, 1);
        }
    }

    private void openBranches(DynamicSvgTestMap branches, String name, NodeModel filtered) throws Exception {
        branches.attach();
        if (filtered != null)
            branches.filter(new Filter(node -> node != filtered, false, false, false, false, Filter.FilteredElement.NODE, null));
        Path file = directory.resolve(name);
        exportMap(branches, file);
        open(file);
    }

    private void assertRootPosition(NodeModel root, double horizontalShare, double verticalShare) {
        org.openqa.selenium.Rectangle canvas = driver.findElement(By.id("canvas")).getRect();
        org.openqa.selenium.Rectangle rootBounds = node(root)
                .findElement(By.cssSelector(":scope > rect[fill='transparent']")).getRect();
        int margin = 25;
        assertThat((double) rootBounds.x - canvas.x)
                .isCloseTo(margin + (canvas.width - rootBounds.width - 2 * margin) * horizontalShare, within(1.0));
        assertThat((double) rootBounds.y - canvas.y)
                .isCloseTo(margin + (canvas.height - rootBounds.height - 2 * margin) * verticalShare, within(1.0));
    }

    @Test
    public void indicatesTheActiveZoomPercentage() throws Exception {
        openMapAtZoom(0.8f);
        assertActiveZoom("80%");
        WebElement original = driver.findElement(By.cssSelector("header button[aria-pressed='true']"));
        String selectedBackground = original.getCssValue("background-color");

        zoomToPercent(100);
        assertActiveZoom("100%");
        assertThat(original.getCssValue("background-color")).isNotEqualTo(selectedBackground);

        driver.findElement(By.id("zoom-in")).click();
        assertActiveZoom();
        driver.findElement(By.id("zoom-out")).click();
        assertActiveZoom("100%");
        driver.findElement(By.id("fit")).click();
        assertActiveZoom();
    }

    private void assertActiveZoom(String... percentages) {
        assertThat(driver.findElements(By.cssSelector("header button[aria-pressed='true']")))
                .extracting(WebElement::getText).containsExactly(percentages);
    }

    @Test
    public void showsDistinctZoomPercentagesInAscendingOrder() throws Exception {
        assertZoomButtons("100%");
        assertActiveZoom("100%");

        openMapAtZoom(0.8f);
        assertZoomButtons("80%", "100%");

        openMapAtZoom(1.004f);
        assertZoomButtons("100%");
        assertActiveZoom("100%");

        openMapAtZoom(1.496f);
        assertZoomButtons("100%", "150%");
    }

    private void assertZoomButtons(String... percentages) {
        List<WebElement> controls = driver.findElements(By.cssSelector("header nav > *"));
        assertThat(controls).extracting(control -> control.getDomAttribute("id"))
                .startsWith("expand-all", "collapse-all", "fit", "zoom-out", "zoom-in");
        int search = controls.indexOf(driver.findElement(By.id("search")));
        List<WebElement> buttons = controls.subList(5, search);
        assertThat(buttons).extracting(WebElement::getText).containsExactly(percentages);
        for (WebElement button : buttons) {
            String title = button.getText().equals("100%") ? "Actual size" : "Freeplane zoom at export time";
            assertThat(button.getDomAttribute("title")).isEqualTo(title);
        }
    }

    @Test
    public void zoomPercentageButtonsPreserveTheViewportCenter() throws Exception {
        openMapAtZoom(1.5f);
        panCanvas();
        double[] center = viewportCenter();

        zoomToPercent(100);
        assertThat(viewportScale()).isCloseTo(1, within(0.00001));
        assertThat(viewportCenter()).containsExactly(center, within(0.001));

        zoomToPercent(150);
        assertThat(viewportScale()).isCloseTo(1.5, within(0.00001));
        assertThat(viewportCenter()).containsExactly(center, within(0.001));
        assertNoPageErrors();
    }

    @Test
    public void supportsTheFullFreeplaneZoomRange() throws Exception {
        openMapAtZoom(0.01f);
        zoomToPercent(1);
        assertThat(viewportScale()).isCloseTo(0.01, within(0.00001));
        driver.findElement(By.id("zoom-out")).click();
        assertThat(viewportScale()).isCloseTo(0.01, within(0.00001));

        openMapAtZoom(32f);
        zoomToPercent(3200);
        assertThat(viewportScale()).isCloseTo(32, within(0.00001));
        driver.findElement(By.id("zoom-in")).click();
        assertThat(viewportScale()).isCloseTo(32, within(0.00001));
    }

    private void openMapAtZoom(float zoom) throws Exception {
        map.onEdt(() -> { map.view.setZoom(zoom); return null; });
        Path file = directory.resolve("zoom-" + zoom + ".html");
        exportCurrentMap(file);
        open(file);
    }

    private void panCanvas() {
        WebElement canvas = driver.findElement(By.id("canvas"));
        new Actions(driver).moveToElement(canvas, -canvas.getSize().width / 2 + 10, -canvas.getSize().height / 2 + 10)
                .clickAndHold().moveByOffset(30, 20).release().perform();
    }

    private void zoomToPercent(int percent) {
        driver.findElement(By.xpath("//header/nav/button[text()='" + percent + "%']")).click();
    }

    private double viewportScale() {
        return ((Number) js("return document.getElementById('viewport').getCTM().a")).doubleValue();
    }

    private double[] viewportCenter() {
        List<?> point = (List<?>) js("const box = document.getElementById('canvas').getBoundingClientRect();"
                + "const center = new DOMPoint(box.left + box.width / 2, box.top + box.height / 2);"
                + "const p = center.matrixTransform(document.getElementById('viewport').getScreenCTM().inverse());"
                + "return [p.x, p.y];");
        return new double[] { ((Number) point.get(0)).doubleValue(), ((Number) point.get(1)).doubleValue() };
    }

    @Test
    public void rejectsInvalidZoomPercentagesInTheBrowser() throws Exception {
        String html = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
        JsonObject payload = DynamicSvgDocumentTest.manifest(html);

        payload.remove("zoomPercent");
        assertManifestRejected(html, payload, "missing zoom", "Invalid dynamic SVG schema");
        payload.addProperty("zoomPercent", "150");
        assertManifestRejected(html, payload, "non-numeric zoom", "Invalid zoom percentage");
        for (Number zoom : Arrays.asList(0, 99.5, 3201)) {
            payload.addProperty("zoomPercent", zoom);
            assertManifestRejected(html, payload, "invalid zoom " + zoom, "Invalid zoom percentage");
        }
    }

    @Test
    public void panZoomAndFitUpdateTheRenderedViewport() {
        WebElement viewport = driver.findElement(By.id("viewport"));
        driver.findElement(By.id("fit")).click();
        String fitted = viewport.getAttribute("transform");
        driver.findElement(By.id("zoom-in")).click();
        assertThat(viewport.getAttribute("transform")).isNotEqualTo(fitted);
        driver.findElement(By.id("zoom-out")).click();
        String beforeWheel = viewport.getAttribute("transform");
        WebElement canvas = driver.findElement(By.id("canvas"));
        new Actions(driver).scrollFromOrigin(WheelInput.ScrollOrigin.fromElement(canvas), 0, 200).perform();
        assertThat(viewport.getAttribute("transform")).isNotEqualTo(beforeWheel);
        String beforePan = viewport.getAttribute("transform");
        panCanvas();
        assertThat(viewport.getAttribute("transform")).isNotEqualTo(beforePan);
        driver.findElement(By.id("fit")).click();
        assertThat(viewport.getAttribute("transform")).isEqualTo(fitted);
        assertNoPageErrors();
    }

    @Test
    public void keepsSyntheticEmphasisSelectableInBothSvgExports() throws Exception {
        Path file = Files.write(directory.resolve("regular.ttf"), DynamicSvgTestMap.gentiumBytes());
        SvgExportFontLayoutTest.exportSyntheticSamples(directory, file);
        for (String extension : Arrays.asList("svg", "html")) {
            Path exported = directory.resolve("styles." + extension);
            if ("html".equals(extension))
                open(exported);
            else
                driver.get(exported.toUri().toString());
            waitFor().until(browser -> Boolean.TRUE.equals(js(
                    "return [...document.fonts].some(f=>f.status==='loaded' && f.family.includes('export-font-0'))")));
            WebElement plain = styledLine(0);
            double origin = ((Number) js("return arguments[0].getStartPositionOfChar(0).x", plain)).doubleValue();
            double baseline = ((Number) js("return arguments[0].getStartPositionOfChar(0).y", plain)).doubleValue();
            for (int style : new int[]{Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC}) {
                WebElement line = styledLine(style);
                assertThat(js("const selection=getSelection(), range=document.createRange();"
                        + "range.selectNodeContents(arguments[0]);selection.removeAllRanges();selection.addRange(range);"
                        + "return selection.toString()", line)).isEqualTo("l alpha" + style);
                assertThat(js("const s=getComputedStyle(arguments[0]);"
                        + "return s.stroke!=='none' && s.stroke===s.fill && parseFloat(s.strokeWidth)>0", line))
                        .isEqualTo((style & Font.BOLD) != 0);
                double shear = ((Number) js("const m=arguments[0].getCTM();return m.c/m.a", line)).doubleValue();
                assertThat(shear).isCloseTo((style & Font.ITALIC) != 0 ? -0.2125 : 0, within(0.001));
                assertThat(((Number) js("return arguments[0].getStartPositionOfChar(0).x", line)).doubleValue())
                        .isCloseTo(origin, within(0.01));
                assertThat(((Number) js("return arguments[0].getStartPositionOfChar(0).y", line)).doubleValue())
                        .isCloseTo(baseline + 48 * style, within(0.01));
                if (style != Font.PLAIN)
                    assertThat(js("const t=arguments[0],x=t.getAttribute('x').split(' ').map(Number);"
                            + "return x.length===t.getNumberOfChars() && "
                            + "x.every((p,i)=>Math.abs(t.getStartPositionOfChar(i).x-p)<0.01)", line)).isEqualTo(true);
            }
        }
    }

    private WebElement styledLine(int style) {
        return (WebElement) js("return [...document.querySelectorAll('text')].find(t=>t.textContent===arguments[0])",
                "l alpha" + style);
    }

    @Test
    public void loadsEmbeddedFontsAndKeepsFallbackTextUsable() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new java.io.ByteArrayInputStream(bytes)).deriveFont(12f);
        map.model.getRootNode().setUserObject("alpha \u03b1");
        map.node(map.model.getRootNode()).getMainView().setText("alpha \u03b1");
        map.node(map.model.getRootNode()).getMainView().setFont(font);
        Path file = temporary.newFile("gentium.ttf").toPath();
        Files.write(file, bytes);
        SvgExportText text = new SvgExportText(new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font)), "");
        DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, text, output));
        JsonObject face = document.manifest.getAsJsonArray("fontFaces").get(0).getAsJsonObject();
        document.write(output);
        open(output);
        assertThat(js("return [...document.fonts].some(font => font.status==='loaded' && font.family.includes('export-font-0'))")).isEqualTo(true);
        assertThat(js("return getComputedStyle(document.querySelector('#nodes text')).fontFamily")).asString().contains("export-font-0");
        face.addProperty("data", "AQIDBA==");
        document.write(output);
        open(output);
        assertThat(driver.findElement(By.id("status")).getText()).contains("Font embedding incomplete");
        assertThat(node(map.model.getRootNode()).isDisplayed()).isTrue();
        driver.findElement(By.id("zoom-in")).click();
        assertNoPageErrors();
    }

    @Test
    public void keepsArtworkReferencesLocalAndMapScriptsInactive() throws Exception {
        DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, null, output));
        document.manifest.getAsJsonArray("glyphPaths").add(DynamicSvgDocumentTest.glyphPath("M0 0 L8 0 L8 8 Z", "nonzero"));
        document.manifest.getAsJsonArray("nodes").forEach(record -> {
            JsonObject node = record.getAsJsonObject();
            if (node.get("contentVisible").getAsBoolean()) {
                String probes = "<script>window.mapScriptRan=true</script><rect onload=\"window.mapScriptRan=true\"/>"
                        + "<use data-reference=\"shared\" href=\"#export-glyph-0\"/>"
                        + "<use data-reference=\"missing\" href=\"#export-glyph-99\"/>"
                        + "<textPath data-reference=\"wrong-element\" href=\"#export-glyph-0\"/>"
                        + "<rect data-reference=\"wrong-attribute\" clip-path=\"url(#export-glyph-0)\"/>";
                node.addProperty("artwork", node.get("artwork").getAsString().replace("</svg", probes + "</svg"));
            }
        });
        document.write(output);
        open(output);
        assertThat(js("return Boolean(window.mapScriptRan)")).isEqualTo(false);
        assertThat(js("return [...document.querySelectorAll('#nodes [id]')].map(e=>e.id).length === new Set([...document.querySelectorAll('#nodes [id]')].map(e=>e.id)).size")).isEqualTo(true);
        assertThat(driver.findElements(By.cssSelector("#nodes linearGradient"))).hasSizeGreaterThanOrEqualTo(2);
        assertThat(js("return [...document.querySelectorAll('#nodes image')].every(e => (e.getAttribute('href') || e.getAttributeNS('http://www.w3.org/1999/xlink','href')).startsWith('data:image/'))")).isEqualTo(true);
        assertThat(driver.findElement(By.id("nodes")).getText()).doesNotContain("EXCLUDED_");
        assertThat(driver.findElements(By.cssSelector("#nodes script, #nodes [onload]"))).isEmpty();
        assertThat(js("return document.querySelector('[data-reference=shared]').getAttribute('href')")).isEqualTo("#export-glyph-0");
        assertThat(driver.findElements(By.cssSelector("[data-reference=missing][href], [data-reference=wrong-element][href]"))).isEmpty();
        assertThat(js("return document.querySelector('[data-reference=wrong-attribute]').getAttribute('clip-path')")).isEqualTo("none");
        assertNoPageErrors();
    }

    @Test
    public void rendersEmbeddedFontsAndSharedPathsInLocalExports() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes)).deriveFont(20f);
        Path file = Files.write(temporary.newFile("local-gentium.ttf").toPath(), bytes);
        try (DynamicSvgTestMap exportMap = new DynamicSvgTestMap()) {
            NodeModel root = exportMap.model.getRootNode();
            root.setUserObject("alpha beta");
            NodeModel first = exportMap.add(root, "zz", false);
            NodeModel second = exportMap.add(root, "zz", false);
            exportMap.attach();
            exportMap.placeNode(root, 0, 0, 350, 200);
            exportMap.placeNode(first, 20, 60, 280, 60);
            exportMap.placeNode(second, 20, 120, 280, 60);
            exportMap.node(root).getMainView().setFont(font);
            when(exportMap.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
            for (IExportEngine engine : Arrays.asList(new ExportSvg(), new ExportDynamicSvg())) {
                boolean interactive = engine instanceof ExportDynamicSvg;
                Path exported = directory.resolve(interactive ? "fonts.html" : "fonts.svg");
                List<String> errors = new ArrayList<>();
                exportMap.onEdt(() -> {
                    try (MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(file.toUri());
                            MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                        engine.export(Collections.singletonList(root), exported.toFile());
                    }
                    return null;
                });
                assertThat(errors).as(exported.getFileName().toString()).isEmpty();
                assertThat(exported).exists();

                if (interactive)
                    open(exported);
                else
                    driver.get(exported.toUri().toString());
                List<WebElement> selectableText = driver.findElements(By.cssSelector("text[font-family='export-font-0']"));
                assertThat(selectableText).as("%s: %s", exported.getFileName(), js("return [document.documentElement.localName, [...document.querySelectorAll('text')].map(e => [e.textContent, e.getAttribute('font-family')]), document.querySelectorAll('use').length, document.querySelector('parsererror')?.textContent?.slice(0, 250)]"))
                        .hasSize(1);
                WebElement selectable = selectableText.get(0);
                waitFor().until(browser -> Boolean.TRUE.equals(js("return [...document.fonts].some(f => f.family.includes('export-font-0') && f.status === 'loaded')")));
                float size = Float.parseFloat(selectable.getDomAttribute("font-size"));
                FontRenderContext context = new FontRenderContext(new AffineTransform(), true, true);
                double expected = font.deriveFont(size).getStringBounds("alpha beta", context).getWidth();
                double actual = ((Number) js("return arguments[0].getComputedTextLength()", selectable)).doubleValue();
                assertThat(actual).isCloseTo(expected, within(0.75));
                assertThat(js("return [...document.querySelectorAll('use')].filter(u => u.getAttributeNS('http://www.w3.org/1999/xlink','href') === '#export-glyph-0' && u.getBBox().width > 0).length"))
                        .isEqualTo(4L);
                assertThat(driver.findElements(By.cssSelector("path#export-glyph-0"))).hasSize(1);
                int width = selectable.getSize().width;
                WebElement viewport = interactive ? driver.findElement(By.id("viewport")) : null;
                String beforeSelection = interactive ? viewport.getDomAttribute("transform") : null;
                Platform platform = ((HasCapabilities) driver).getCapabilities().getPlatformName();
                Keys selectionKey = platform.is(Platform.MAC) ? Keys.COMMAND : Keys.CONTROL;
                Actions selection = new Actions(driver);
                if (interactive)
                    selection.keyDown(selectionKey);
                selection.moveToElement(selectable, -width / 2 + 1, 0).clickAndHold().moveByOffset(width - 2, 0).release();
                if (interactive)
                    selection.keyUp(selectionKey);
                selection.perform();
                assertThat(js("return getSelection().toString()")).as("Selected text in %s", exported.getFileName())
                        .asString().contains("pha be");
                if (interactive)
                    assertThat(viewport.getDomAttribute("transform")).isEqualTo(beforeSelection);
            }
        }
    }

    @Test
    public void keepsStaticSvgTextAlignedWithTheFullFontExport() throws Exception {
        byte[] fullFont = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(fullFont)).deriveFont(20f);
        Path file = Files.write(temporary.newFile("layout-gentium.ttf").toPath(), fullFont);
        Path smaller = directory.resolve("subset-font.svg");
        try (DynamicSvgTestMap exportMap = new DynamicSvgTestMap()) {
            NodeModel root = exportMap.model.getRootNode();
            root.setUserObject("<html>alpha beta<br>beta alpha</html>");
            when(exportMap.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
            when(exportMap.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(font.getFamily());
            List<String> errors = new ArrayList<>();
            exportMap.onEdt(() -> {
                exportMap.attach();
                exportMap.configureLabel(root, font, 180);
                try (MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(file.toUri());
                        MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                    new ExportSvg().export(Collections.singletonList(root), smaller.toFile());
                }
                return null;
            });
            assertThat(errors).isEmpty();
        }

        String svg = new String(Files.readAllBytes(smaller), StandardCharsets.UTF_8);
        Matcher data = Pattern.compile("data:font/ttf;base64,([^)]+)").matcher(svg);
        assertThat(data.find()).as("Embedded TrueType font in %s", smaller).isTrue();
        assertThat(Base64.getDecoder().decode(data.group(1)).length).isLessThan(fullFont.length);
        String control = svg.substring(0, data.start(1)) + Base64.getEncoder().encodeToString(fullFont)
                + svg.substring(data.end(1));
        Path full = Files.write(directory.resolve("full-font.svg"), control.getBytes(StandardCharsets.UTF_8));
        assertThat(Files.size(smaller)).isLessThan(Files.size(full));

        List<?> fullGeometry = staticTextGeometry(full);
        assertThat(staticTextGeometry(smaller)).isEqualTo(fullGeometry);
    }

    private List<?> staticTextGeometry(Path svg) {
        driver.get(svg.toUri().toString());
        waitFor().until(browser -> Boolean.TRUE.equals(js("return [...document.fonts].some(f => f.family.includes('export-font-0') && f.status === 'loaded')")));
        assertThat(driver.findElements(By.cssSelector("text")))
                .extracting(element -> element.getDomProperty("textContent"))
                .containsExactly("alpha beta", " ", "beta alpha");
        assertThat(js("const line = document.querySelector('text'); line.selectSubString(0, line.getNumberOfChars());"
                + "return getSelection().toString()")).isEqualTo("alpha beta");
        return (List<?>) js("const node = document.documentElement.getBoundingClientRect();"
                + "const point = p => [p.x,p.y]; const box = b => [b.x,b.y,b.width,b.height];"
                + "return [...document.querySelectorAll('text')].map(t=>{"
                + " const b = t.getBoundingClientRect();"
                + " const exceedsBounds = b.left < node.left || b.top < node.top || b.right > node.right || b.bottom > node.bottom;"
                + " if (t.textContent.trim() && exceedsBounds)"
                + "   throw Error('Text exceeds node bounds: ' + JSON.stringify([t.textContent,box(b),box(node)]));"
                + " const glyphs = Array.from({length:t.getNumberOfChars()}, (_,i)=>["
                + " point(t.getStartPositionOfChar(i)),point(t.getEndPositionOfChar(i)),box(t.getExtentOfChar(i))]);"
                + " return [t.textContent,t.getComputedTextLength(),box(b),glyphs]; });");
    }

    @Test
    public void keepsTextAlignedWithNodesInTheSmallerExport() throws Exception {
        byte[] fullFont = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(fullFont)).deriveFont(20f);
        Path file = Files.write(temporary.newFile("layout-gentium.ttf").toPath(), fullFont);
        Path smaller = directory.resolve("subset-font.html");
        try (DynamicSvgTestMap exportMap = new DynamicSvgTestMap()) {
            NodeModel root = exportMap.model.getRootNode();
            root.setUserObject("<html>alpha beta<br>beta alpha</html>");
            DynamicSvgDocument subset = exportMap.onEdt(() -> {
                exportMap.attach();
                exportMap.configureLabel(root, font, 180);
                SvgExportText text = new SvgExportText(new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font)), font.getFamily());
                return new ExportDynamicSvg().capture(exportMap.view, text, smaller);
            });
            JsonObject subsetFace = subset.manifest.getAsJsonArray("fontFaces").get(0).getAsJsonObject();
            assertThat(Base64.getDecoder().decode(subsetFace.get("data").getAsString()).length)
                    .isLessThan(fullFont.length);
            DynamicSvgDocument original = new DynamicSvgDocument(subset.title, subset.manifest);
            original.manifest.getAsJsonArray("fontFaces").get(0).getAsJsonObject()
                    .addProperty("data", Base64.getEncoder().encodeToString(fullFont));
            Path full = directory.resolve("full-font.html");
            original.write(full);
            subset.write(smaller);
            assertThat(Files.size(smaller)).isLessThan(Files.size(full));

            open(full);
            assertThat(driver.findElements(By.cssSelector("#nodes .artwork text")))
                    .extracting(element -> element.getDomProperty("textContent"))
                    .containsExactly("alpha beta", " ", "beta alpha");
            List<?> fullGeometry = embeddedTextGeometry();
            assertThat(embeddedTextSelection()).contains("pha be");

            open(smaller);
            assertThat(embeddedTextGeometry()).isEqualTo(fullGeometry);
            assertThat(embeddedTextSelection()).contains("pha be");
        }
    }

    private List<?> embeddedTextGeometry() {
        assertThat(js("return [...document.fonts].some(f=>f.status==='loaded' && f.family.includes('export-font-0'))"))
                .isEqualTo(true);
        return (List<?>) js("const point = p => [p.x,p.y]; const box = b => [b.x,b.y,b.width,b.height];"
                + "return [...document.querySelectorAll('#nodes .artwork text')].map(t=>{"
                + " const art = t.closest('.artwork');"
                + " const textBox = t.getBBox();"
                + " if (textBox.x < 0 || textBox.y < 0 || textBox.x+textBox.width > art.width.baseVal.value"
                + "     || textBox.y+textBox.height > art.height.baseVal.value) throw Error('Text exceeds node bounds');"
                + " const glyphs = Array.from({length:t.getNumberOfChars()}, (_,i)=>["
                + " point(t.getStartPositionOfChar(i)),point(t.getEndPositionOfChar(i)),box(t.getExtentOfChar(i))]);"
                + " return [t.textContent,t.getComputedTextLength(),box(textBox),"
                + " art.getAttribute('viewBox'),art.getAttribute('width'),art.getAttribute('height'),glyphs]; });");
    }

    private String embeddedTextSelection() {
        WebElement text = driver.findElement(By.cssSelector("#nodes .artwork text"));
        int width = text.getSize().width;
        WebElement viewport = driver.findElement(By.id("viewport"));
        String before = viewport.getDomAttribute("transform");
        Platform platform = ((HasCapabilities) driver).getCapabilities().getPlatformName();
        Keys key = platform.is(Platform.MAC) ? Keys.COMMAND : Keys.CONTROL;
        new Actions(driver).keyDown(key).moveToElement(text, -width / 2 + 1, 0)
                .clickAndHold().moveByOffset(width - 2, 0).release().keyUp(key).perform();
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(before);
        return (String) js("return getSelection().toString()");
    }

    @Test
    public void findsOutlinedNodeByItsOriginalText() throws Exception {
        leaf.setUserObject("<html>Status: \u0645\u0631\u062d\u0628\u0627</html>");
        map.attach();
        SvgExportText text = new SvgExportText(new SvgExportFonts(Collections.emptyList(), Collections.emptyList()), "");
        DynamicSvgDocument document = map.onEdt(() -> new ExportDynamicSvg().capture(map.view, text, output));
        document.write(output);
        open(output);

        assertThat(node(leaf).isDisplayed()).isFalse();
        driver.findElement(By.id("search")).sendKeys("\u0645\u0631\u062d\u0628\u0627");

        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(leaf).findElement(By.cssSelector(".node-highlight")).getDomAttribute("visibility")).isEqualTo("visible");
        assertThat(node(leaf).findElements(By.cssSelector(".artwork use"))).isNotEmpty();
        assertThat(node(leaf).findElements(By.cssSelector(".artwork text"))).isEmpty();
    }

    @Test
    public void findsNodesWhenArtworkTextIsDrawnAsShapes() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes)).deriveFont(18f);
        Path file = Files.write(directory.resolve("gentium.ttf"), bytes);
        assertThat(new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font)).findOriginal(font)).isNotNull();
        Path shapedExport = directory.resolve("shapes.html");
        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());
        map.onEdt(() -> {
            leaf.setUserObject("alpha beta");
            map.attach();
            map.configureLabel(leaf, font, 160);
            return null;
        });
        exportCurrentMap(shapedExport);
        assertThat(DynamicSvgDocumentTest.manifest(new String(Files.readAllBytes(shapedExport), StandardCharsets.UTF_8))
                .getAsJsonArray("fontFaces")).isEmpty();
        driver.get(shapedExport.toUri().toString());
        waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));

        assertThat(node(leaf).isDisplayed()).isFalse();
        driver.findElement(By.id("search")).sendKeys("alpha beta");

        assertThat(node(leaf).isDisplayed()).isTrue();
        assertThat(node(leaf).findElement(By.cssSelector(".node-highlight")).getDomAttribute("visibility")).isEqualTo("visible");
        assertThat(node(leaf).findElements(By.cssSelector(".artwork use"))).isNotEmpty();
        assertThat(driver.findElements(By.cssSelector("#nodes .artwork text"))).isEmpty();
    }

    @Test
    public void clipsSharedGlyphsInDrawingCoordinates() throws Exception {
        NodeModel root = map.model.getRootNode();
        map.onEdt(() -> {
            map.placeNode(root, 0, 0, 280, 90);
            map.node(root).getContent().setSize(280, 90);
            map.node(root).getMainView().setSize(280, 90);
            map.icon(root, new Icon() {
                public int getIconWidth() { return 70; }
                public int getIconHeight() { return 70; }

                @Override
                public void paintIcon(Component component, Graphics g, int x, int y) {
                    Graphics2D ink = (Graphics2D) g.create();
                    try {
                        ink.translate(x, y);
                        ink.setColor(Color.MAGENTA);
                        ink.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 38));
                        ink.fillRect(0, 0, 1, 1);
                        ink.translate(3, 15);
                        float baseline = 44;
                        Rectangle2D outline = new TextLayout("I", ink.getFont(), ink.getFontRenderContext()).getBounds();
                        double top = baseline + outline.getCenterY();
                        ink.clip(new Rectangle2D.Double(0, top, 64, baseline + 4 - top));
                        ink.drawString("I", 12f, baseline);
                    } finally {
                        ink.dispose();
                    }
                }
            });
            return null;
        });
        try (AutoCloseableSoftAssertions checks = new AutoCloseableSoftAssertions()) {
            for (SvgTextOutput mode : Arrays.asList(SvgTextOutput.CONVERT_TEXT_TO_SHAPES, SvgTextOutput.EMBED_FONTS)) {
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(mode.name());
                for (IExportEngine engine : Arrays.asList(new ExportSvg(), new ExportDynamicSvg())) {
                    boolean interactive = engine instanceof ExportDynamicSvg;
                    Path exported = directory.resolve(mode + (interactive ? ".html" : ".svg"));
                    List<String> errors = new ArrayList<>();
                    map.onEdt(() -> {
                        try (MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery();
                                MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                            engine.export(Collections.singletonList(root), exported.toFile());
                        }
                        return null;
                    });
                    assertThat(errors).isEmpty();
                    assertThat(exported).isRegularFile();
                    driver.get(exported.toUri().toString());
                    if (interactive)
                        waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));

                    WebElement glyph = (WebElement) js("return Array.from(document.querySelectorAll('use'))"
                            + ".find(use => getComputedStyle(use).fill === 'rgb(255, 0, 255)')");
                    assertThat(glyph).as("shared glyph in %s", exported.getFileName()).isNotNull();
                    checks.assertThat(js("const glyph = arguments[0];"
                            + "const href = glyph.getAttributeNS('http://www.w3.org/1999/xlink', 'href');"
                            + "const outline = document.getElementById(href.slice(1));"
                            + "const box = glyph.getBBox();"
                            + "return [0.25, 0.75].map(fraction => {"
                            + "  const point = new DOMPoint(box.x + box.width / 2, box.y + fraction * box.height);"
                            + "  const local = new DOMPoint(point.x - glyph.x.baseVal.value, point.y - glyph.y.baseVal.value);"
                            + "  if (!outline.isPointInFill(local)) return 'outside outline';"
                            + "  const screen = point.matrixTransform(glyph.getScreenCTM());"
                            + "  return document.elementsFromPoint(screen.x, screen.y).includes(glyph);"
                            + "});", glyph))
                            .as("top and bottom of the glyph in %s (transform %s)", exported.getFileName(), glyph.getDomAttribute("transform"))
                            .isEqualTo(Arrays.asList(false, true));
                }
            }
        }
    }

    private void note(NodeModel node, String type, String content) {
        node.putExtension(new NoteModel(type, content, null));
    }

    private void loadNotes(String fileName) throws Exception {
        Path file = directory.resolve(fileName);
        exportCurrentMap(file);
        open(file);
    }

    private WebElement notePanel() { return driver.findElement(By.id("note-panel")); }
    private WebElement noteContent() { return driver.findElement(By.id("note-content")); }
    private void chooseNoteSize(int percent) {
        WebElement button = notePanel().findElement(By.cssSelector("button[aria-label='" + percent + "%']"));
        assertThat(button.getDomAttribute("title")).isEqualTo(percent + "%");
        assertThat(button.getAccessibleName()).isEqualTo(percent + "%");
        button.click();
        assertNoteSizeSelected(percent);
    }

    private void assertNoteSizeSelected(int percent) {
        List<WebElement> pressed = notePanel().findElements(By.cssSelector("button[aria-pressed='true']"));
        assertThat(pressed).hasSize(1);
        assertThat(pressed.get(0).getAccessibleName()).isEqualTo(percent + "%");
    }

    private boolean isSidePosition(String position) { return position.equals("left") || position.equals("right"); }

    private Number noteShare(boolean horizontal) {
        return (Number) js("const dimension = arguments[1] ? 'width' : 'height';"
                + "return arguments[0].getBoundingClientRect()[dimension] / arguments[0].parentElement.getBoundingClientRect()[dimension];",
                notePanel(), horizontal);
    }

    private void assertNoteShare(int percent, boolean horizontal) {
        assertThat(noteShare(horizontal).doubleValue()).isCloseTo(percent / 100.0, within(0.002));
    }

    private void clickNode(NodeModel model) {
        new Actions(driver).moveToElement(node(model).findElement(By.cssSelector(".artwork"))).click().perform();
    }

    private Actions emptyMapSpace() {
        WebElement canvas = driver.findElement(By.id("canvas"));
        return new Actions(driver).moveToElement(canvas, -canvas.getSize().width / 2 + 10, -canvas.getSize().height / 2 + 10);
    }

    private void resizeViewport(int width) {
        int currentViewport = ((Number) js("return window.innerWidth")).intValue();
        int chromeWidth = driver.manage().window().getSize().width - currentViewport;
        driver.manage().window().setSize(new org.openqa.selenium.Dimension(width + chromeWidth, 900));
        waitFor().until(browser -> ((Number) js("return window.innerWidth")).intValue() == width);
    }

    private void assertNotePosition(String position) {
        assertThat(js("const panel = arguments[0].getBoundingClientRect(), map = document.querySelector('#canvas').getBoundingClientRect();"
                + "return panel.bottom <= map.top ? 'top' : panel.top >= map.bottom ? 'bottom' : "
                + "panel.right <= map.left ? 'left' : panel.left >= map.right ? 'right' : 'overlap';", notePanel()))
                .isEqualTo(position);
    }

    private void open(Path file) throws Exception {
        capturePageErrors(file);
        openExport(file);
        assertNoPageErrors();
    }

    private void capturePageErrors(Path file) throws Exception {
        // Test-only error capture; the production viewer has no test API.
        String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        Matcher script = Pattern.compile("<script>([\\s\\S]*?)</script>").matcher(html);
        assertThat(script.find()).isTrue();
        String body = "window.testPageErrors=[]; window.addEventListener('error',e=>window.testPageErrors.push(e.message));\n" + script.group(1);
        String hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
        html = html.substring(0, script.start(1)) + body + html.substring(script.end(1));
        html = html.replaceFirst("script-src 'sha256-[^']+'", Matcher.quoteReplacement("script-src 'sha256-" + hash + "'"));
        Files.write(file, html.getBytes(StandardCharsets.UTF_8));
    }

    private void openExport(Path file) {
        driver.get(file.toUri().toString());
        waitFor().until(browser -> browser.findElement(By.id("status")).getText().contains(" nodes"));
    }

    private void exportCurrentMap(Path file) throws Exception {
        exportMap(map, file);
    }

    private void exportMap(DynamicSvgTestMap map, Path file) throws Exception {
        List<String> errors = new ArrayList<>();
        map.onEdt(() -> {
            try (MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                new ExportDynamicSvg().export(Collections.singletonList(map.model.getRootNode()), file.toFile());
            }
            return null;
        });
        assertThat(errors).isEmpty();
        assertThat(file).isRegularFile();
    }

    private void assertSummaryHelperNotDrawn(NodeModel marker) {
        assertThat(node(marker).findElements(By.cssSelector(".artwork, .toggle"))).isEmpty();
    }

    private By edgeTo(NodeModel target) {
        return By.cssSelector("#edges path[data-target-id='" + target.getID() + "']");
    }

    private void assertEdgeRunsFromBracketToLabel(NodeModel marker, NodeModel label) {
        assertThat(driver.findElements(edgeTo(marker))).isEmpty();
        assertThat(driver.findElements(edgeTo(label))).singleElement().satisfies(edge -> {
            assertThat(edge.getDomAttribute("class")).isEqualTo("summary-edge");
            assertThat(js("const [edge, bracket, label] = arguments;"
                    + "const from = bracket.getPointAtLength(bracket.getTotalLength() / 2);"
                    + "const start = edge.getPointAtLength(0), end = edge.getPointAtLength(edge.getTotalLength());"
                    + "const pos = label.transform.baseVal.getItem(0).matrix;"
                    + "const box = label.querySelector('.artwork');"
                    + "const right = pos.e + Number(box.getAttribute('width'));"
                    + "const nearX = from.x < pos.e ? pos.e : right;"
                    + "const centerY = pos.f + Number(box.getAttribute('height')) / 2;"
                    + "return [Math.hypot(start.x - from.x, start.y - from.y), Math.hypot(end.x - nearX, end.y - centerY)]"
                    + ".every(offset => offset < 0.01);", edge, driver.findElement(summaryBracket(marker)), node(label)))
                    .isEqualTo(true);
        });
        assertThat(driver.findElements(By.cssSelector("#edges .summary-edge"))).hasSize(4);
    }

    private void assertTreeEdgeStartsAtRoot(NodeModel target) {
        assertThat(driver.findElements(edgeTo(target))).singleElement().satisfies(edge -> {
            assertThat(edge.getDomAttribute("class")).isEqualTo("edge");
            assertThat(js("const [edge, root, target] = arguments;"
                    + "const pos = root.transform.baseVal.getItem(0).matrix;"
                    + "const box = root.querySelector('.artwork');"
                    + "const left = target.transform.baseVal.getItem(0).matrix.e < pos.e;"
                    + "const startX = left ? pos.e : pos.e + Number(box.getAttribute('width')) + 26;"
                    + "const startY = pos.f + Number(box.getAttribute('height')) / 2;"
                    + "const start = edge.getPointAtLength(0);"
                    + "return Math.hypot(start.x - startX, start.y - startY) < 0.01;",
                    edge, node(map.model.getRootNode()), node(target))).isEqualTo(true);
        });
    }

    private List<WebElement> summaryBrackets() {
        return driver.findElements(By.cssSelector(".summary-edge[data-summary-id]"));
    }

    private By summaryBracket(NodeModel marker) {
        return By.cssSelector(".summary-edge[data-summary-id='" + marker.getID() + "']");
    }

    private void assertBracketOutsideMembers(NodeModel marker, NodeModel... members) {
        List<WebElement> memberElements = new ArrayList<>();
        for (NodeModel member : members)
            memberElements.add(node(member));
        assertThat(js("const b = arguments[0].getBBox(); return arguments[1].every(n => {"
                + " const p = n.transform.baseVal.getItem(0).matrix, a = n.querySelector('.artwork');"
                + " return b.x > p.e + Number(a.getAttribute('width')) && b.y <= p.f"
                + " && b.y + b.height >= p.f + Number(a.getAttribute('height')); });",
                driver.findElement(summaryBracket(marker)), memberElements)).isEqualTo(true);
    }

    private void assertNoPageErrors() { assertThat((List<?>) js("return window.testPageErrors")).isEmpty(); }
    private Object js(String script, Object... arguments) { return ((JavascriptExecutor) driver).executeScript(script, arguments); }
    private WebDriverWait waitFor() { return new WebDriverWait(driver, Duration.ofSeconds(15)); }
    private WebElement node(NodeModel node) { return driver.findElement(By.cssSelector("[data-node-id='" + node.getID() + "']")); }
    private void assertFoldingButton(WebElement button, String label) {
        assertThat(button.isDisplayed()).isTrue();
        assertThat(button.isEnabled()).isTrue();
        assertThat(button.getDomAttribute("title")).isEqualTo(label);
        assertThat(button.getAccessibleName()).isEqualTo(label);
    }

    private void assertViewportIsFitted() {
        WebElement viewport = driver.findElement(By.id("viewport"));
        String transform = viewport.getDomAttribute("transform");
        driver.findElement(By.id("fit")).click();
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(transform);
    }

    private void clearSearchWithBackspace(WebElement search) {
        js("arguments[0].focus(); arguments[0].select();", search);
        new Actions(driver).sendKeys(Keys.BACK_SPACE).perform();
        assertThat(search.getDomProperty("value")).isEmpty();
    }

    private void assertSearchMatch(NodeModel match, String status) {
        assertThat(driver.findElement(By.id("status")).getText()).contains(" · " + status);
        assertThat(node(match).isDisplayed()).isTrue();
        assertSelected(match);
        assertCentered(match);
    }

    private List<WebElement> visibleHighlights() {
        return driver.findElements(By.cssSelector(".node-highlight[visibility='visible']"));
    }

    private void assertSelected(NodeModel match) {
        assertThat(visibleHighlights()).containsExactly(node(match).findElement(By.cssSelector(".node-highlight")));
    }

    private void assertCentered(NodeModel node) {
        assertThat((Boolean) js("const n=arguments[0].getBoundingClientRect(), c=document.querySelector('#canvas').getBoundingClientRect(); return Math.abs((n.left+n.right-c.left-c.right)/2)<30 && Math.abs((n.top+n.bottom-c.top-c.bottom)/2)<30;", node(node))).isTrue();
    }
    private Path driverOnPath(String executable) {
        String path = System.getenv("PATH");
        if (path != null) for (String directory : path.split(java.io.File.pathSeparator)) {
            Path candidate = Paths.get(directory, executable);
            if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) return candidate;
        }
        return null;
    }
}
