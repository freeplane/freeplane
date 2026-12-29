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
import java.io.File;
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

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.NodeLinks;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeModel.Side;
import org.freeplane.features.note.NoteController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.note.mindmapmode.MNoteController;
import org.freeplane.features.text.IContentTransformer;
import org.freeplane.features.text.TextController;
import org.freeplane.features.text.TransformationException;
import org.freeplane.plugin.latex.LatexRenderer;
import org.freeplane.plugin.markdown.MarkdownRenderer;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.Platform;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.firefox.GeckoDriverService;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.WheelInput;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.google.gson.JsonObject;

public class DynamicSvgBrowserTest {
    private static File geckoDriver;

    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private WebDriver driver;
    private Path directory;

    @BeforeClass
    public static void locateGeckoDriver() {
        String executable = File.separatorChar == '\\' ? "geckodriver.exe" : "geckodriver";
        String path = System.getenv("PATH");
        if (path != null) {
            for (String directory : path.split(File.pathSeparator)) {
                Path candidate = Paths.get(directory, executable);
                if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                    geckoDriver = candidate.toFile();
                    return;
                }
            }
        }
        throw new IllegalStateException("SVG browser tests require Firefox and an executable " + executable + " on PATH");
    }

    @Before
    public void startHeadlessFirefox() throws Exception {
        FirefoxOptions options = new FirefoxOptions();
        options.addArguments("-headless");
        options.setAcceptInsecureCerts(false);
        driver = new FirefoxDriver(new GeckoDriverService.Builder().usingDriverExecutable(geckoDriver).build(), options);
        assertThat(((HasCapabilities) driver).getCapabilities().getCapability("acceptInsecureCerts")).isEqualTo(false);
        driver.manage().window().setSize(new Dimension(1280, 900));
        directory = temporary.newFolder("exports").toPath();
    }

    @After
    public void closeBrowser() {
        if (driver != null)
            driver.quit();
    }

    @Test
    public void opensLocallyWithInitialFolding() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel folded = map.add(root, "folded", true);
            NodeModel leaf = map.add(folded, "hidden leaf", false);
            NodeModel branch = map.add(root, "open", false);
            NodeModel match = map.add(branch, "quartz", false);
            folded.setSide(Side.BOTTOM_OR_RIGHT);
            branch.setSide(Side.BOTTOM_OR_RIGHT);
            map.onEdt(() -> {
                map.attach();
                map.view.setBackground(new Color(18, 52, 171, 102));
                map.view.setZoom(0.8f);
                return null;
            });
            exportAndOpen(map, "explore.html");

            assertLocalRendering();
            assertThat(driver.findElements(By.id("note-panel"))).isEmpty();
            assertThat(js("return getComputedStyle(document.getElementById('canvas')).backgroundColor"))
                    .isEqualTo("rgba(18, 52, 171, 0.4)");
            assertThat(node(root).findElement(By.cssSelector(".artwork")).getRect().x
                    - driver.findElement(By.id("canvas")).getRect().x).isCloseTo(25, within(1));
            assertThat(viewportScale()).isCloseTo(0.8, within(0.00001));
            assertZoomButtons("80%", "100%");
            assertActiveZoom("80%");
            assertThat(node(leaf).isDisplayed()).isFalse();
            assertThat(node(match).isDisplayed()).isTrue();

            clickToggle(folded);
            assertThat(node(leaf).isDisplayed()).isTrue();
            toggle(folded).sendKeys(Keys.SPACE);
            assertThat(node(leaf).isDisplayed()).isFalse();
            WebElement search = driver.findElement(By.id("search"));
            search.sendKeys("quartz");
            assertSearchMatch(match, "1/1 matches");
            WebElement expand = driver.findElement(By.id("expand-all"));
            WebElement collapse = driver.findElement(By.id("collapse-all"));
            assertFoldingButton(expand, "Expand all");
            assertFoldingButton(collapse, "Collapse all");
            collapse.click();
            assertThat(node(leaf).isDisplayed()).isFalse();
            assertThat(node(match).isDisplayed()).isFalse();
            assertThat(search.getDomProperty("value")).isEqualTo("quartz");
            assertViewportIsFitted();
            expand.click();
            assertThat(node(leaf).isDisplayed()).isTrue();
            assertThat(node(match).isDisplayed()).isTrue();
            assertViewportIsFitted();

            WebElement viewport = driver.findElement(By.id("viewport"));
            String fitted = viewport.getDomAttribute("transform");
            panCanvas();
            assertThat(viewport.getDomAttribute("transform")).as("Drag to pan").isNotEqualTo(fitted);
            double[] center = viewportCenter();
            zoomToPercent(100);
            assertActiveZoom("100%");
            assertThat(viewportCenter()).containsExactly(center, within(0.001));
            zoomToPercent(80);
            assertActiveZoom("80%");
            assertThat(viewportCenter()).containsExactly(center, within(0.001));
            driver.findElement(By.id("zoom-in")).click();
            assertActiveZoom("100%");
            driver.findElement(By.id("zoom-out")).click();
            assertActiveZoom("80%");
            String beforeWheel = viewport.getDomAttribute("transform");
            WebElement canvas = driver.findElement(By.id("canvas"));
            new Actions(driver).scrollFromOrigin(WheelInput.ScrollOrigin.fromElement(canvas), 0, 100).perform();
            waitFor().withMessage("Wheel should pan the map")
                    .until(browser -> !beforeWheel.equals(viewport.getDomAttribute("transform")));
            fit();
            assertThat(viewport.getDomAttribute("transform")).isEqualTo(fitted);
            assertLocalRendering();
        }
    }

    private void assertActiveZoom(String... percentages) {
        assertThat(driver.findElements(By.cssSelector("header button[aria-pressed='true']")))
                .extracting(WebElement::getText).containsExactly(percentages);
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
    public void findsAndRevealsFoldedMatches() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel first = map.add(root, "Quartz label", false);
            NodeModel second = map.add(root, "details", false);
            NodeModel branch = map.add(root, "folded", true);
            NodeModel last = map.add(branch, "outlined target", false);
            note(first, "plain", "First result");
            note(last, "html", "<html><body><p>Quartz<br>from the note</p></body></html>");
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());
            map.onEdt(() -> {
                map.details(second, "Quartz detail");
                map.attach();
                return null;
            });
            exportAndOpen(map, "search.html");
            WebElement search = driver.findElement(By.id("search"));
            WebElement previous = driver.findElement(By.cssSelector("#search + button#previous"));
            WebElement next = driver.findElement(By.cssSelector("#previous + button#next"));
            assertThat(previous.getAccessibleName()).isEqualTo("Previous match");
            assertThat(next.getAccessibleName()).isEqualTo("Next match");
            assertThat(search.getDomAttribute("autocomplete")).isEqualTo("off");
            assertThat(node(last).isDisplayed()).isFalse();
            List<?> positions = toolbarButtonPositions();

            search.sendKeys("quartz");
            assertSearchMatch(first, "1/3 matches");
            assertThat(node(first).findElements(By.cssSelector(".artwork use"))).isNotEmpty();
            assertThat(node(first).findElements(By.cssSelector(".artwork text"))).isEmpty();
            assertThat(node(last).isDisplayed()).isFalse();
            assertNoteSizeSelected(0);
            chooseNoteSize(50);
            assertThat(noteContent().getText()).isEqualTo("First result");

            previous.click();
            assertSearchMatch(last, "3/3 matches");
            assertThat(toggle(branch).getDomAttribute("aria-expanded")).isEqualTo("true");
            assertThat(noteContent().getText()).contains("from the note");
            next.click();
            assertSearchMatch(first, "1/3 matches");
            assertThat(noteContent().getText()).isEqualTo("First result");
            search.sendKeys(Keys.ENTER);
            assertSearchMatch(second, "2/3 matches");
            assertThat(notePanel().isDisplayed()).isFalse();
            assertThat(toolbarButtonPositions()).isEqualTo(positions);

            search.sendKeys(" missing");
            assertThat(driver.findElement(By.id("status")).getText()).contains("No matches");
            assertThat(visibleHighlights()).isEmpty();
            search.clear();
            search.sendKeys("outlined target");
            assertSearchMatch(last, "1/1 matches");
            assertNoPageErrors();
            driver.navigate().refresh();
            awaitViewer();
            assertThat(driver.findElement(By.id("search")).getDomProperty("value")).isEmpty();
            assertThat(driver.findElement(By.id("status")).getText()).doesNotContain("matches");
            assertThat(node(last).isDisplayed()).isFalse();
            assertThat(visibleHighlights()).isEmpty();
            assertThat(notePanel().isDisplayed()).isFalse();
            assertLocalRendering();
        }
    }

    private List<?> toolbarButtonPositions() {
        return (List<?>) js("return Array.from(document.querySelectorAll('header button'), button => {"
                + "const box = button.getBoundingClientRect(); return [box.x, box.y]; });");
    }

    @Test
    public void followsLinksAfterMovingExports() throws Exception {
        Path targetDirectory = Files.createDirectory(directory.resolve("details"));
        Path targetMapFile = targetDirectory.resolve("Task list.mm");
        Path targetExport = targetDirectory.resolve("Task list.html");
        NodeModel target;
        try (DynamicSvgTestMap targetMap = new DynamicSvgTestMap()) {
            targetMap.model.setURL(targetMapFile.toUri().toURL());
            NodeModel branch = targetMap.add(targetMap.model.getRootNode(), "folded branch", true);
            target = targetMap.add(branch, "linked target", false);
            note(target, "plain", "Note on the linked target");
            targetMap.onEdt(() -> { targetMap.attach(); return null; });
            exportMap(targetMap, targetExport);
        }
        capturePageErrors(targetExport);
        Path sourceDirectory = Files.createDirectory(directory.resolve("plan"));
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel branch = map.add(root, "folded", true);
            NodeModel leaf = map.add(branch, "internal target", false);
            NodeModel internal = map.add(root, "same map", false);
            NodeModel relative = map.add(root, "other map", false);
            NodeModel custom = map.add(root, "external", false);
            NodeModel outside = map.add(root, "not exported", false);
            map.hyperlink(internal, "#" + leaf.getID());
            map.hyperlink(custom, "freeplane-test:open?value=1&next=2");
            map.hyperlink(outside, "#missing");
            map.model.setURL(sourceDirectory.resolve("map.mm").toUri().toURL());
            String fragment = "#" + target.getID();
            map.hyperlink(relative, "../details/Task%20list.mm" + fragment);
            Rectangle2D painted = map.onEdt(() -> {
                map.attach();
                return map.linkIcon(internal);
            });
            Path sourceExport = sourceDirectory.resolve("linked-maps.html");
            exportMap(map, sourceExport);
            Path moved = Files.move(directory, directory.resolveSibling("moved-exports"));
            Path movedTarget = moved.resolve(directory.relativize(targetExport));
            open(moved.resolve(directory.relativize(sourceExport)));
            fit();
            WebElement paintedLink = node(internal).findElement(By.cssSelector("a.node-link"));
            WebElement hitarea = paintedLink.findElement(By.cssSelector(".link-hitarea"));
            assertThat(paintedLink.findElements(By.tagName("svg"))).isEmpty();
            assertThat(Double.parseDouble(hitarea.getDomAttribute("x"))).isCloseTo(painted.getX(), within(0.001));
            assertThat(Double.parseDouble(hitarea.getDomAttribute("width"))).isCloseTo(painted.getWidth(), within(0.001));
            int width = hitarea.getSize().width;
            new Actions(driver).moveToElement(hitarea, -width / 2 - Math.max(2, width / 4), 0).click().perform();
            assertSelected(internal);
            assertThat(node(leaf).isDisplayed()).isFalse();
            assertThat(driver.getWindowHandles()).hasSize(1);
            js("arguments[0].focus()", paintedLink);
            new Actions(driver).sendKeys(Keys.ENTER).perform();
            assertThat(node(leaf).isDisplayed()).isTrue();
            assertSelected(leaf);
            assertCentered(leaf);

            fit();
            assertLinkAllowsBrowserNavigation(custom);
            assertLinkAllowsBrowserNavigation(outside);
            assertSelected(leaf);
            WebElement anchor = node(relative).findElement(By.cssSelector("a.node-link"));
            assertThat(anchor.getDomAttribute("href")).isEqualTo("../details/Task%20list.html" + fragment);
            assertThat(anchor.findElements(By.tagName("svg"))).hasSize(1);
            assertThat(js("return arguments[0].getBoundingClientRect().right <= arguments[1].getBoundingClientRect().left;",
                    node(relative).findElement(By.cssSelector(".artwork")), anchor.findElement(By.cssSelector(".link-hitarea")))).isEqualTo(true);
            String sourceWindow = driver.getWindowHandle();
            clickLink(anchor);
            waitFor().withMessage("Opening the linked map").until(browser -> browser.getWindowHandles().size() == 2);
            assertLocalRendering();
            String linkedWindow = driver.getWindowHandles().stream()
                    .filter(handle -> !handle.equals(sourceWindow)).findFirst().get();
            driver.switchTo().window(linkedWindow);
            waitFor().until(browser -> browser.getCurrentUrl().startsWith("file:"));
            awaitViewer();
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
            assertLocalRendering();
            driver.close();
            driver.switchTo().window(sourceWindow);
            assertSelected(leaf);
            assertLocalRendering();
        }
    }

    private void assertLinkAllowsBrowserNavigation(NodeModel link) {
        WebElement anchor = node(link).findElement(By.cssSelector("a.node-link"));
        assertThat(anchor.getDomAttribute("href")).isEqualTo(NodeLinks.getLinkAsString(link));
        js("window.navigationWasPrevented=null; document.addEventListener('click', e => { window.navigationWasPrevented=e.defaultPrevented; e.preventDefault(); }, { once: true });");
        clickLink(anchor);
        assertThat(js("return window.navigationWasPrevented")).isEqualTo(false);
    }

    private void clickLink(WebElement anchor) {
        new Actions(driver).moveToElement(anchor.findElement(By.cssSelector(".link-hitarea"))).click().perform();
    }

    @Test
    public void readsNotesWhileNavigating() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel formula = map.add(root, "formula", false);
            NodeModel article = map.add(root, "article", false);
            String latex = "$x^{17} + y$";
            note(root, "markdown", "**Bold Markdown**");
            note(formula, "latex", latex);
            note(article, "html", "<html><body><p><strong>Formatted note</strong>"
                    + " <a href='linked.html'>Ordinary link</a>"
                    + " <a href='javascript:window.noteScriptRan=true'>Disallowed link</a></p>"
                    + "<script>window.noteScriptRan=true</script><form><input value='Editable'></form>"
                    + "<img src='https://example.invalid/external.png' alt='External image' onerror='window.noteScriptRan=true'>"
                    + String.join("", Collections.nCopies(100, "<p>Long note line</p>"))
                    + "</body></html>");
            when(map.resources.getProperty("note_location")).thenReturn("right");
            map.onEdt(() -> {
                map.attach();
                installNoteRenderers(map);
                return null;
            });
            exportAndOpen(map, "notes.html");

            clickNode(root);
            WebElement heading = notePanel().findElement(By.tagName("h2"));
            assertThat(heading.getText()).isEqualTo("Notes");
            assertNoteSizeSelected(0);
            assertThat(noteContent().isDisplayed()).isFalse();
            chooseNoteSize(50);
            assertNotePosition("right");
            assertNoteShare(50, true);
            assertThat(noteContent().getShadowRoot().findElement(By.cssSelector("strong")).getText()).isEqualTo("Bold Markdown");
            resizeViewport(850);
            assertNotePosition("bottom");
            assertNoteShare(50, false);
            assertSelected(root);
            resizeViewport(1200);
            assertNotePosition("right");
            fit();
            panCanvas();
            assertSelected(root);
            clickToggle(root);
            assertThat(node(article).isDisplayed()).isFalse();
            assertSelected(root);
            clickToggle(root);
            fit();

            clickNode(article);
            assertSelected(article);
            assertNoteShare(50, true);
            assertReadOnlyNote();
            WebElement canvas = driver.findElement(By.id("canvas"));
            Rectangle mapBounds = canvas.getRect();
            int headingY = heading.getLocation().getY();
            noteContent().sendKeys(Keys.END);
            waitFor().withMessage("Scrolling the article").until(browser ->
                    ((Number) js("return arguments[0].scrollTop;", noteContent())).doubleValue() > 0);
            assertThat(heading.getLocation().getY()).isEqualTo(headingY);
            assertThat(canvas.getRect()).isEqualTo(mapBounds);
            chooseNoteSize(100);
            assertThat(canvas.isDisplayed()).isFalse();
            driver.findElement(By.id("search")).sendKeys("x^{17}");
            assertSelected(formula);
            assertFormulaImage(latex);
            chooseNoteSize(25);
            assertThat(canvas.isDisplayed()).isTrue();
            assertSearchMatch(formula, "1/1 matches");
            assertNoteShare(25, true);
            chooseNoteSize(0);
            assertThat(noteContent().isDisplayed()).isFalse();
            assertLocalRendering();
        }
    }

    private void installNoteRenderers(DynamicSvgTestMap map) throws TransformationException {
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
    }

    private void assertFormulaImage(String latex) throws Exception {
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
    }

    private void assertReadOnlyNote() {
        WebElement note = noteContent();
        assertThat(note.getShadowRoot().findElement(By.cssSelector("strong")).getText()).isEqualTo("Formatted note");
        assertThat(note.getShadowRoot().findElement(By.cssSelector("a[href]")).getDomAttribute("href")).isEqualTo("linked.html");
        assertThat(note.getShadowRoot().findElements(By.cssSelector("script, form, input, img, [onerror], [href^='javascript:']"))).isEmpty();
        assertThat(note.getText()).contains("External image", "Disallowed link");
        assertThat(js("return Boolean(window.noteScriptRan)")).isEqualTo(false);
    }

    private void note(NodeModel node, String type, String content) {
        node.putExtension(new NoteModel(type, content, null));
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

    private void resizeViewport(int width) {
        int currentViewport = ((Number) js("return window.innerWidth")).intValue();
        int chromeWidth = driver.manage().window().getSize().width - currentViewport;
        driver.manage().window().setSize(new Dimension(width + chromeWidth, 900));
        waitFor().until(browser -> ((Number) js("return window.innerWidth")).intValue() == width);
    }

    private void assertNotePosition(String position) {
        assertThat(js("const panel = arguments[0].getBoundingClientRect(), map = document.querySelector('#canvas').getBoundingClientRect();"
                + "return panel.bottom <= map.top ? 'top' : panel.top >= map.bottom ? 'bottom' : "
                + "panel.right <= map.left ? 'left' : panel.left >= map.right ? 'right' : 'overlap';", notePanel()))
                .isEqualTo(position);
    }

    @Test
    public void redrawsConnectionsAfterFolding() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel branch = map.add(root, "branch", true);
            NodeModel leaf = map.add(branch, "endpoint", false);
            map.add(branch, "other child", false);
            map.add(branch, "last child", false);
            map.addFirstGroupNode(root, "");
            NodeModel member = map.add(root, "member", false);
            NodeModel marker = map.addSummaryNode(root, "summary label");
            NodeModel label = marker.getChildAt(0);
            NodeModel start = map.addFirstGroupNode(label, "group start");
            NodeModel nested = map.add(label, "nested member", false);
            NodeModel innerMarker = map.addSummaryNode(label, "nested summary");
            for (NodeModel right : Arrays.asList(branch, member, marker, label, start, nested, innerMarker))
                right.setSide(Side.BOTTOM_OR_RIGHT);
            map.setEdgeColor(branch, new Color(18, 52, 171, 102));
            map.setEdgeColor(leaf, Color.RED);
            map.setEdgeColor(marker, Color.RED);
            map.setEdgeColor(label, Color.GREEN);
            map.connect(root, member, ConnectorShape.LINE);
            map.connect(leaf, member, ConnectorShape.LINEAR_PATH);
            map.connect(branch, leaf, ConnectorShape.EDGE_LIKE);
            map.onEdt(() -> { map.attach(); return null; });
            exportAndOpen(map, "connections.html");

            fit();
            By line = connectorPath(root, member);
            By bent = connectorPath(leaf, member);
            By simulated = connectorPath(branch, leaf);
            String foldedPath = driver.findElement(line).getDomAttribute("d");
            assertThat(driver.findElements(bent)).isEmpty();
            assertThat(driver.findElements(simulated)).isEmpty();
            assertThat(summaryBrackets()).hasSize(2);
            assertBracketOutsideMembers(marker, member);
            assertBracketOutsideMembers(innerMarker, start, nested);
            assertSummaryHelperNotDrawn(marker);
            assertEdgeRunsFromBracketToLabel(marker, label);

            clickToggle(branch);
            assertThat(driver.findElement(line).getDomAttribute("d")).isNotEqualTo(foldedPath);
            assertThat(connectorArrows(driver.findElement(bent))).hasSize(2);
            assertSamePathAsParentChildEdge(branch, leaf);
            assertThat(stroke(simulated)).isEqualTo("rgb(178, 0, 0)");
            assertThat(stroke(edgeTo(branch))).isEqualTo("rgba(18, 52, 171, 0.4)");
            assertThat(stroke(summaryBracket(marker))).isEqualTo("rgb(255, 0, 0)");
            assertThat(stroke(edgeTo(label))).isEqualTo("rgb(0, 255, 0)");
            assertBracketOutsideMembers(marker, member);
            assertEdgeRunsFromBracketToLabel(marker, label);

            toggle(branch).sendKeys(Keys.SPACE);
            assertThat(driver.findElement(line).getDomAttribute("d")).isEqualTo(foldedPath);
            assertThat(driver.findElements(bent)).isEmpty();
            assertThat(driver.findElements(simulated)).isEmpty();
            assertThat(driver.findElements(By.cssSelector("polygon[data-arrow-end]"))).hasSize(2);
            clickToggle(label);
            assertThat(summaryBrackets()).singleElement().isEqualTo(driver.findElement(summaryBracket(marker)));
            assertThat(node(nested).isDisplayed()).isFalse();
            driver.findElement(By.id("search")).sendKeys("nested member");
            assertSearchMatch(nested, "1/1 matches");
            assertThat(summaryBrackets()).hasSize(2);
            assertBracketOutsideMembers(innerMarker, start, nested);
            assertLocalRendering();
        }
    }

    private String stroke(By path) {
        return (String) js("return getComputedStyle(arguments[0]).stroke", driver.findElement(path));
    }

    private By connectorPath(NodeModel source, NodeModel target) {
        return By.cssSelector(".crosslink[data-source-id='" + source.getID() + "'][data-target-id='" + target.getID() + "']");
    }

    private List<WebElement> connectorArrows(WebElement path) {
        String nextArrow = "following-sibling::*[1][local-name()='polygon']";
        return path.findElements(By.xpath(nextArrow + " | " + nextArrow + "/" + nextArrow));
    }

    private void assertSamePathAsParentChildEdge(NodeModel source, NodeModel target) {
        WebElement connector = driver.findElement(connectorPath(source, target));
        WebElement edge = driver.findElement(By.cssSelector("#edges .edge[data-target-id='" + target.getID() + "']"));
        assertThat(connector.getDomAttribute("d")).isEqualTo(edge.getDomAttribute("d"));
        assertThat(connector.getCssValue("stroke-width")).isEqualTo(edge.getCssValue("stroke-width"));
        assertThat(connectorArrows(connector)).isEmpty();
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
    public void readsTextAndSharedGlyphsLocally() throws Exception {
        byte[] fullFont = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(fullFont)).deriveFont(20f);
        Path file = Files.write(directory.resolve("gentium.ttf"), fullFont);
        Path svg = directory.resolve("fonts.svg");
        Path html = directory.resolve("fonts.html");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            root.setUserObject("alpha beta");
            NodeModel first = map.add(root, "zz", false);
            NodeModel second = map.add(root, "zz", false);
            map.onEdt(() -> {
                map.attach();
                map.placeNode(root, 0, 0, 350, 200);
                map.placeNode(first, 20, 60, 280, 60);
                map.placeNode(second, 20, 120, 280, 60);
                map.node(root).getMainView().setFont(font);
                return null;
            });
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
            exportArtwork(map, new ExportSvg(), svg, file.toUri());
            exportArtwork(map, new ExportDynamicSvg(), html, file.toUri());
        }

        driver.get(svg.toUri().toString());
        assertSelectableText(svg, font, false);
        open(html);
        assertSelectableText(html, font, true);
        assertLocalRendering();
        compareMultilineText(file, font, fullFont);
        compareClippedGlyphs();
    }

    private void compareMultilineText(Path file, Font font, byte[] fullFont) throws Exception {
        Path smaller = directory.resolve("subset.html");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            root.setUserObject("<html>alpha beta<br>beta alpha</html>");
            DynamicSvgDocument subset = map.onEdt(() -> {
                map.attach();
                map.configureLabel(root, font, 180);
                SvgExportText text = new SvgExportText(new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font)), font.getFamily());
                return new ExportDynamicSvg().capture(map.view, text, smaller);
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
            assertLocalRendering();

            open(smaller);
            assertThat(embeddedTextGeometry()).isEqualTo(fullGeometry);
            assertThat(embeddedTextSelection()).contains("pha be");
            assertLocalRendering();

            Path fallback = directory.resolve("fallback.html");
            subsetFace.addProperty("data", "AQIDBA==");
            subset.write(fallback);
            open(fallback);
            assertThat(driver.findElement(By.id("status")).getText()).contains("Font embedding incomplete");
            driver.findElement(By.id("zoom-in")).click();
            assertThat(driver.findElement(By.cssSelector("#nodes text")).getText()).contains("alpha beta");
            assertLocalRendering();
        }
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

    private void exportArtwork(DynamicSvgTestMap map, IExportEngine engine, Path exported, URI... files) throws Exception {
        List<String> errors = new ArrayList<>();
        map.onEdt(() -> {
            try (MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(files);
                    MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                engine.export(Collections.singletonList(map.model.getRootNode()), exported.toFile());
            }
            return null;
        });
        assertThat(errors).as(exported.getFileName().toString()).isEmpty();
        assertThat(exported).exists();
    }

    private void assertSelectableText(Path exported, Font font, boolean interactive) {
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

    private List<?> embeddedTextGeometry() {
        assertThat(js("return [...document.fonts].some(f=>f.status==='loaded' && f.family.includes('export-font-0'))"))
                .isEqualTo(true);
        return (List<?>) js("const point = p => [p.x,p.y]; const box = b => [b.x,b.y,b.width,b.height];"
                + "return [...document.querySelectorAll('#nodes .artwork text')].map(t=>{"
                + " const art = t.closest('.artwork');"
                + " const text = t.getBoundingClientRect(), node = art.getBoundingClientRect();"
                + " if (text.left < node.left || text.top < node.top || text.right > node.right || text.bottom > node.bottom)"
                + " throw Error('Text ' + JSON.stringify(t.textContent) + ' exceeds node bounds: '"
                + "     + JSON.stringify({text: box(text), node: box(node)}));"
                + " const glyphs = Array.from({length:t.getNumberOfChars()}, (_,i)=>["
                + " point(t.getStartPositionOfChar(i)),point(t.getEndPositionOfChar(i)),box(t.getExtentOfChar(i))]);"
                + " return [t.textContent,t.getComputedTextLength(),box(t.getBBox()),"
                + " art.getAttribute('viewBox'),art.getAttribute('width'),art.getAttribute('height'),glyphs]; });");
    }

    private void compareClippedGlyphs() throws Exception {
        Path svg = directory.resolve("clipped.svg");
        Path html = directory.resolve("clipped.html");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            NodeModel first = map.add(root, "first", false);
            NodeModel second = map.add(root, "second", false);
            map.onEdt(() -> {
                map.attach();
                Icon artwork = gradientIcon();
                map.icon(first, artwork);
                map.icon(second, artwork);
                map.placeNode(first, 0, 100, 160, 50);
                map.placeNode(second, 0, 160, 160, 50);
                installClippedGlyph(map, root);
                return null;
            });
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());
            exportArtwork(map, new ExportSvg(), svg);
            exportArtwork(map, new ExportDynamicSvg(), html);
        }
        driver.get(svg.toUri().toString());
        assertClippedGlyph(svg);
        addArtworkProbes(html);
        open(html);
        assertClippedGlyph(html);
        assertLocalArtwork();
        assertLocalRendering();
    }

    private Icon gradientIcon() {
        return new Icon() {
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
    }

    private void installClippedGlyph(DynamicSvgTestMap map, NodeModel root) {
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
    }

    private void assertClippedGlyph(Path exported) {
        WebElement glyph = (WebElement) js("return Array.from(document.querySelectorAll('use'))"
                + ".find(use => getComputedStyle(use).fill === 'rgb(255, 0, 255)')");
        assertThat(glyph).as("shared glyph in %s", exported.getFileName()).isNotNull();
        assertThat(js("const glyph = arguments[0];"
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

    private void addArtworkProbes(Path output) throws Exception {
        JsonObject manifest = DynamicSvgDocumentTest.manifest(new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
        DynamicSvgDocument document = new DynamicSvgDocument("Local artwork", manifest);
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
    }

    private void assertLocalArtwork() {
        assertThat(js("return Boolean(window.mapScriptRan)")).isEqualTo(false);
        assertThat(js("return [...document.querySelectorAll('#nodes [id]')].map(e=>e.id).length === new Set([...document.querySelectorAll('#nodes [id]')].map(e=>e.id)).size")).isEqualTo(true);
        assertThat(driver.findElements(By.cssSelector("#nodes linearGradient"))).hasSizeGreaterThanOrEqualTo(2);
        assertThat(js("return [...document.querySelectorAll('#nodes image')].every(e => (e.getAttribute('href') || e.getAttributeNS('http://www.w3.org/1999/xlink','href')).startsWith('data:image/'))")).isEqualTo(true);
        assertThat(driver.findElements(By.cssSelector("#nodes script, #nodes [onload]"))).isEmpty();
        assertThat(js("return document.querySelector('[data-reference=shared]').getAttribute('href')")).isEqualTo("#export-glyph-0");
        assertThat(driver.findElements(By.cssSelector("[data-reference=missing][href], [data-reference=wrong-element][href]"))).isEmpty();
        assertThat(js("return document.querySelector('[data-reference=wrong-attribute]').getAttribute('clip-path')")).isEqualTo("none");
    }

    private void exportAndOpen(DynamicSvgTestMap map, String name) throws Exception {
        Path file = directory.resolve(name);
        exportMap(map, file);
        open(file);
    }

    private void exportMap(DynamicSvgTestMap map, Path file) throws Exception {
        List<String> errors = new ArrayList<>();
        map.onEdt(() -> {
            try (MockedStatic<UITools> dialogs = SvgExportFontLayoutTest.errorMessages(errors)) {
                new ExportDynamicSvg().export(Collections.singletonList(map.model.getRootNode()), file.toFile());
            }
            return null;
        });
        assertThat(errors).as("Exporting %s", file).isEmpty();
        assertThat(file).isRegularFile();
    }

    private void open(Path file) throws Exception {
        capturePageErrors(file);
        driver.get(file.toUri().toString());
        awaitViewer();
    }

    private void awaitViewer() {
        waitFor().withMessage("Loading the exported map").until(browser -> {
            assertNoPageErrors();
            String status = browser.findElement(By.id("status")).getText();
            assertThat(status).doesNotContain("Dynamic SVG viewer failed:");
            return status.contains(" nodes");
        });
    }

    private void capturePageErrors(Path file) throws Exception {
        String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        Matcher script = Pattern.compile("<script>([\\s\\S]*?)</script>").matcher(html);
        assertThat(script.find()).isTrue();
        String body = "window.testPageErrors=[];"
                + "window.addEventListener('error',e=>window.testPageErrors.push(e.message));"
                + "window.addEventListener('unhandledrejection',e=>window.testPageErrors.push(String(e.reason)));\n"
                + script.group(1);
        String hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
        html = html.substring(0, script.start(1)) + body + html.substring(script.end(1));
        html = html.replaceFirst("script-src 'sha256-[^']+'", Matcher.quoteReplacement("script-src 'sha256-" + hash + "'"));
        Files.write(file, html.getBytes(StandardCharsets.UTF_8));
    }

    private void assertNoPageErrors() {
        assertThat((List<?>) js("return window.testPageErrors")).as("Page errors in %s", driver.getCurrentUrl()).isEmpty();
    }

    private void assertLocalRendering() {
        assertNoPageErrors();
        assertThat(driver.getCurrentUrl()).startsWith("file:");
        assertThat(js("return performance.getEntriesByType('resource').filter(e => /^https?:/.test(e.name)).map(e => e.name)"))
                .as("Unexpected network requests").isEqualTo(Collections.emptyList());
    }

    private void fit() {
        driver.findElement(By.id("fit")).click();
    }

    private WebElement toggle(NodeModel model) {
        return node(model).findElement(By.cssSelector(".toggle"));
    }

    private void clickToggle(NodeModel model) {
        toggle(model).findElement(By.cssSelector("circle")).click();
    }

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
        fit();
        assertThat(viewport.getDomAttribute("transform")).isEqualTo(transform);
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
}
