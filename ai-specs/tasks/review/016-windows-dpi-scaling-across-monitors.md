# Task: Use native Windows DPI scaling across monitors

- **Task Identifier:** 2026-12-05-dpi-scaling
- **Scope:** Trial native Windows DPI scaling, make disabled button and
  menu icons DPI-aware wherever Java handles monitor scaling, and smooth
  the scaled splash artwork reported in
  [#393](https://github.com/freeplane/freeplane/issues/393). Keep map node
  text visible when moving between monitors with different scales. Decide
  the Windows release default separately after Windows verification and
  review of the rendering results.
- **Motivation:** Freeplane calculates its display scale once at startup.
  Moving the window between monitors with different Windows scale settings
  does not recalculate that scale. The override that disables native DPI
  scaling was added for two specific rendering problems, not because
  Windows monitor DPI should always be ignored.
- **Scenario:** Open Freeplane on a Windows monitor set to 100%, then move
  the open window to a monitor set to 125%. Freeplane follows the
  destination monitor's scale without restarting. Moving the window back
  restores the first monitor's scale. **Display scale (%)** remains the
  same when the window moves and still adjusts Freeplane's size after
  restarting.
- **Constraints:** Keep Java 8 support and preserve the macOS and Linux
  startup scaling policies. The disabled-icon follow-up also covers macOS
  with native scaling. A single Windows monitor can verify rendering at
  125%. Verifying that an open window switches scale requires two monitors.
- **Briefing:** The starting commit on `feature/windows-dpi-scaling` is
  `de32826854`. The `freeplane_framework` launcher sets the Java UI scale.
  The `freeplane` module owns Freeplane's display scale, the Swing toolbar
  icons, and the splash shown by Freeplane itself.

## Subtask: Trial native Windows DPI scaling

- **Status:** in-progress
- **Scope:** Let Java 11 and later handle monitor DPI on Windows. Keep
  **Display scale (%)** as a separate user adjustment. Check existing
  node SVG icons and enabled and disabled Undo at 125% Windows scaling.
  Do not change icon or splash rendering or the release default in this
  trial.
- **Motivation:** Check Windows DPI behavior without changing rendering
  paths, so the trial can isolate what enabling native Windows DPI
  scaling changes.
- **Briefing:** The trial code is implemented. Windows verification
  remains open. On the Windows checkout, use the trial changes on
  `feature/windows-dpi-scaling`, including the two new test classes and
  the `AGENTS.md` update. The baseline `de32826854` alone does not include
  them. The unrelated #3035 backlog file is not part of this task.

  All seven focused tests in the two classes below passed on headless
  Linux aarch64 with Zulu 21.0.13.0.3. They verify the launcher choice
  and Freeplane's startup calculation with controlled inputs. On Windows,
  use Java 21 and run the same focused tests from the repository root in
  PowerShell:

  ```powershell
  gradle '-Djava.net.preferIPv4Stack=true' '-Djava.awt.headless=true' '-PTestLoggingFull' `
    :freeplane_framework:test --tests org.freeplane.launcher.LauncherUiScalingTest `
    :freeplane:test --tests org.freeplane.core.ui.components.UIToolsDisplayScaleTest
  ```

  On 2026-12-06, the user built the trial branch on Windows and observed
  pixelated disabled icons while debugging in Eclipse. The Windows scale,
  launch configuration, runtime, Look and Feel, and enabled-icon comparison
  remain to be recorded. Verification with the standard launcher and a
  move between monitors with different DPI settings remains open.

  For the GUI checks, use a fresh build of the transferred trial. Run
  `freeplane.bat` from `BIN`; it uses `java` on `PATH`. Record the actual
  runtime, launcher, Windows scale, **Display scale (%)**, map zoom, and
  Look and Feel for each comparison. Test Java's default scaling, not a
  launch with an explicit `sun.java2d.uiScale` override. To distinguish
  launcher selection from painting, inspect
  `org.freeplane.windows.nativeDpiScaling`, the frame's
  `GraphicsConfiguration.getDefaultTransform()`, and
  `UITools.FONT_SCALE_FACTOR` separately. The frame transform can change
  with monitor DPI; the Freeplane factor should not.

  The reported Windows `MapViewReloadTest.prepareReload()` failure is
  separate: it was reported on unmodified `1.13.x` and occurs while
  InfoNode sizes a docking button with a null font, before reload
  assertions. All nine cases passed on headless Linux. A standalone
  InfoNode button without a font reproduced the Swing sizing exception,
  not the full Windows test failure. Do not treat it as a DPI trial
  regression or change that test as part of this task.
- **Research:**

  ```plantuml
  @startuml
  participant Launcher
  participant "Java 2D" as Java2D
  participant UITools
  Launcher -> Java2D : force sun.java2d.uiScale to 1 outside macOS
  UITools -> UITools : calculate FONT_SCALE_FACTOR once from screen resolution and display_scale
  @enduml
  ```

  `UITools` derives screen resolution from the configured monitor size
  or the toolkit, depending on platform, Java version, and preference
  visibility. It also applies the factor to `LengthUnit`. `AGENTS.md`
  documents the current launcher override and the display scaling rule
  for custom Swing controls. [JEP 263](https://openjdk.org/jeps/263)
  introduced native HiDPI scaling in Java 9. Current OpenJDK 21 Windows
  source handles `WM_DPICHANGED`; that source check is not a Freeplane
  test on Windows. The Windows packages use JetBrains Runtime 21 and
  Zulu 21, as described in `win.dist.gradle` and `freeplane/doc/history_en.txt`.

  ```plantuml
  @startuml
  participant ToolbarComponentProvider
  participant "Swing toolbar button" as Button
  participant "Swing Look and Feel" as Laf
  participant SVGIcon
  participant FreeplaneSplashModern
  ToolbarComponentProvider -> Button : set SVGIcon as the enabled icon
  alt enabled toolbar icon
    Button -> SVGIcon : paint SVG at the graphics scale
  else disabled toolbar icon
    Button -> Laf : getDisabledIcon(button, SVGIcon)
    Laf -> SVGIcon : getImage()
    SVGIcon --> Laf : bitmap at the icon's logical size
    Laf --> Button : disabled icon from the filtered bitmap
    Button -> Button : paint disabled icon at the graphics scale
  end
  FreeplaneSplashModern -> FreeplaneSplashModern : paint the splash PNG and version text separately
  @enduml
  ```

  [#393](https://github.com/freeplane/freeplane/issues/393) reported
  jagged disabled toolbar icons and a jagged splash at 125% on Windows
  11. Enabled icons looked normal. The reporter confirmed that forcing
  the Java UI scale to `1` removed both symptoms; `b424189089` added the
  launcher override. The report reproduced the symptoms with every Look
  and Feel tried. A headless check with Zulu 21.0.13.0.3, FlatLaf 3.7.2,
  SVG Salamander 1.1.4, and `freeplane/src/viewer/resources/images/undo.svg`
  confirmed that enabled Undo paints from SVG and disabled Undo uses a
  single-resolution 16×16 bitmap. Comparing alpha with enabled Undo
  gave 0/256 differing pixels at 100%, 86/400 at 125%, and 113/576 at
  150%. That distinguishes the rendering paths; it is not a visual
  check on Windows.

  `FreeplaneSplashModern` draws the 804×210 PNG at
  `freeplane/src/editor/resources/images/Freeplane_splash.png` and then
  paints the version text separately. Those dimensions describe the
  asset, not a required splash size. No higher-resolution original was
  found in the repository. The 416×249 image at
  `freeplane_framework/portableApps/Splash.png` is a different asset.

  ```plantuml
  @startuml
  participant MapView
  participant MultipleImageIcon
  participant CachingIcon
  participant SVGIcon
  MapView -> MapView : enable icon caching for normal map painting
  MapView -> MultipleImageIcon : paint node icon row
  MultipleImageIcon -> CachingIcon : paint icon with current Graphics2D
  CachingIcon -> CachingIcon : read effective scale from graphics transform
  opt effective scale changed or bitmap missing
    CachingIcon -> SVGIcon : render into bitmap at effective scale
  end
  CachingIcon -> CachingIcon : draw bitmap at device size
  @enduml
  ```

  A headless probe painted the same 16×16 logical flag SVG repeatedly
  through `MultipleImageIcon` and `CachingIcon`. The cache measured 16×16,
  20×20, 24×24 and 32×32 at simulated paint scales of 100%, 125%, 150% and
  200%. It reused the bitmap on a repeated 125% paint and rebuilt it
  on returning to 100%. In this probe, after warming up SVG rendering,
  the painted alpha matched direct SVG painting at those scales. Java
  supplies the monitor scale in the paint transform. Any map zoom already
  applied to the graphics is included, so `CachingIcon` does not need to
  query Windows or distinguish monitor scale from map zoom. It paints the
  bitmap at device size rather than stretching an older bitmap. It keeps
  only the last scale: if the same cached icon is shared by windows
  painted at different scales, it can rerender repeatedly. That is a
  possible performance cost, not evidence of blurred node icons. The
  probe does not verify how Windows updates the transform on a real move.

  The standalone launcher sets its override in `Launcher.main(...)`;
  the embedded launch methods do not call it. The Windows packaging and
  batch script launch `freeplanelauncher.jar` through its main class.
  The launcher and the app use separate modules. `UITools` uses 72
  points per inch and a default screen resolution of 96 DPI, matching
  the Windows baseline at 100%.
  The existing Java 15+ Windows path hides **Monitor size (inches)** by
  default; `OptionPanel` respects the stored visibility override. The
  Java 15 cutoff was added by `0f8dc4c9dd` for [#887](https://github.com/freeplane/freeplane/issues/887)
  to control Freeplane's use of Toolkit DPI. It is not the start of Java's
  native DPI support. Java 11 is the first Freeplane-supported runtime
  after Java 8. Before this trial, no launcher or `UITools` test covered
  their startup DPI decisions.
  `StylesPanelDisplayScaleTest` exercises an injected Freeplane scale,
  not either startup decision. `AGENTS.md` is the current display scaling
  guidance; `README.md` has no display scaling rule, and there is no
  project glossary.
- **Analysis:**
  - Let Java 11 and later handle monitor DPI on Windows so that changes
    in monitor DPI can apply without restarting Freeplane. Omit
    Freeplane's startup monitor DPI compensation on that path because
    applying both factors can scale the UI twice.
  - Keep **Display scale (%)** separate from monitor DPI so that it
    remains a user adjustment.
  - Check node SVG icons and enabled and disabled Undo at 125% without
    changing icon rendering so that the trial measures the existing
    rendering paths. Leave splash rendering unchanged.
- **Design:**

  ```plantuml
  @startuml
  participant Launcher
  participant "Java 2D" as Java2D
  participant UITools
  participant LengthUnit
  alt standalone Windows startup on Java 11 or later
    Launcher -> Java2D : leave sun.java2d.uiScale untouched
    Launcher -> UITools : org.freeplane.windows.nativeDpiScaling=true
    UITools -> UITools : convert at 96 logical pixels per inch × Display scale (%) / 100
  else previous startup paths
    Launcher -> Java2D : keep existing standalone launcher behavior
    UITools -> UITools : keep existing scale calculation
  end
  UITools -> LengthUnit : apply the calculated factor to point-based lengths
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package launcher {
      class "<plain>**±**</plain> Launcher" as Launcher {
        {static} + <plain>**±**</plain> main(String[] args): void
        {static} ~ <plain>**+**</plain> configureUiScaling(Properties properties): void
        {static} - <plain>**-**</plain> disableUiScalingIfNotMacOs(): void
      }
    }
    package core.ui.components {
      class "<plain>**±**</plain> UITools" as UITools {
        {static} + <plain>**=**</plain> FONT_SCALE_FACTOR: float
        {static} ~ <plain>**±**</plain> getScaleFactor(ResourceController resourceController): float
      }
    }
  }
  Launcher ..> UITools : startup choice via system property
  @enduml
  ```

  `Launcher.main(...)` calls `configureUiScaling(...)` with the JVM
  system properties before launching the GUI. Select the Windows path
  using `os.name` and the numeric Java feature version from
  `java.specification.version` (`1.8` on Java 8, `11` on Java 11).
  On the Windows path set `org.freeplane.windows.nativeDpiScaling` to
  `true` without clearing or setting `sun.java2d.uiScale`; direct JVM
  overrides still apply. In other standalone launches remove the marker
  and retain the prior Java UI scale rule: force `1` outside macOS.
  The marker passes the launcher choice to `UITools`; it is not a
  preference. Do not change the embedded launcher entry points.

  When the marker is `true`, `UITools.getScaleFactor(...)` returns
  `96f / 72f × display_scale / 100f` without reading graphics device
  geometry or using saved monitor size or screen resolution values. The
  `96 / 72` converts points to logical pixels and does not vary by
  monitor. Keep the existing application of the result to `LengthUnit`
  and `FONT_SCALE_FACTOR`. Move the resource-controller lookup to the
  `getScaleFactor(...)` caller; do not retain the old signature.
  Preserve the existing default visibility of **Monitor size (inches)**
  on Windows Java 15 and later by initializing the existing visibility
  default without using its value for the trial scale. Do not add,
  remove, or rename a preference or rewrite saved monitor size or screen
  resolution on that path. Without the marker, retain the existing scale
  calculation and its preference handling. Leave node SVG icon, toolbar
  icon, and splash painting code unchanged.

  - **Living documents:**
    - `AGENTS.md` — contributors sizing custom Swing UI elements;
      update: describe the trial launcher rule and distinguish the
      existing Freeplane sizing factor from Java's monitor DPI scale.
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.launcher.LauncherUiScalingTest`
      - **+** `leavesJavaUiScalingToJavaOnWindowsFromJava11`: Java 11 and
        Java 21 select the trial path without forcing a Java UI scale.
      - **+** `preservesExplicitJavaUiScaleOnWindowsFromJava11`: an
        explicit `sun.java2d.uiScale` is not overwritten.
      - **+** `keepsTheScaleOverrideOnWindowsJava8AndLinux`: Windows Java
        8 and Linux retain scale `1` and do not select the trial path.
      - **+** `keepsJavaUiScalingUnchangedOnMacOs`: standalone macOS
        neither changes the Java UI scale nor selects the trial path.
    - **+** `org.freeplane.core.ui.components.UIToolsDisplayScaleTest`
      - **+** `usesDisplayScaleWithoutMonitorDpiOnTheNativeWindowsPath`:
        changing **Display scale (%)** from 100% to 125% changes the
        factor from `96 / 72` to `(96 / 72) × 1.25` without requiring a
        graphics device or reading or writing saved monitor DPI values.
      - **+** `keepsMonitorSizeHiddenByDefaultOnWindowsJava21`: trial
        startup on Java 21 initializes the existing visibility default
        and still honors an explicit visibility override.
      - **+** `usesStartupMonitorDpiWithoutTheNativeWindowsPath`: without
        the launcher marker, saved monitor size and startup graphics
        bounds still determine the scale on the configured-monitor path.
  - **Manual tests:**
    - **One monitor, Windows DPI:** Set **Display scale (%)** to 100%.
      Start Freeplane at 100% Windows scaling, then exit and start it at
      125% Windows scaling, using the same map, map zoom, and Look and
      Feel. Compare the size and sharpness of the UI, map text, a node
      SVG icon such as a flag, and toolbar Undo. For Undo, compare an
      enabled button after one undoable edit with the disabled button
      after undoing the only edit. At 125%, distinguish a single increase
      in device-pixel size from DPI being applied twice. Record screenshots
      if a difference needs review. A reproduced disabled Undo rendering
      difference is a finding, not permission to change icon rendering
      in the trial. A splash difference is not a trial acceptance check.
    - **One monitor, Display scale (%):** Keep Windows scaling at 125%.
      Change Freeplane's **Display scale (%)** from 100% to 125% and
      restart. Compare with the preceding 125% Windows run to verify the
      separate size adjustment. Restore the original scale settings
      after the comparison.
    - **Two monitors, not available on the handoff machine:** Set the
      monitors to 100% and 125%. Move the open window in both directions.
      Check that the UI and map follow the destination monitor's scale
      without restarting, stretching the old node icon bitmap, or
      applying DPI twice. Changing one monitor's scale or restarting on
      it does not verify this move. Check the Windows packages with Zulu
      21 and JetBrains Runtime 21 separately before deciding whether to
      ship the change.
- **Implementation notes:**
  - **Rendering options for the splash assessment:**
    - Bicubic interpolation could keep the current logical window size
      and improve resampling without adding artwork detail. A true 2×
      export would be 1608×420 for the current asset; upscaling the
      existing PNG would not recover detail.
      Alternatively, paint the PNG on a copy of `Graphics2D` with the
      inverse of the DPI scale (for example `1 / 1.25` at 125%), preserving
      translation and aligning the origin to device pixels. This makes
      one PNG pixel occupy one device pixel but does not shrink the
      `JWindow`: the bitmap would fill only part of the scaled window
      unless the window is also sized inversely. That would make the
      splash smaller relative to the rest of the UI at high DPI. The
      version text can retain the original transform, but its placement
      must then be checked against the unscaled bitmap. Swing has no
      per-window `sun.java2d.uiScale` switch. No splash approach is
      approved for implementation.

## Subtask: Render disabled button and menu icons at the current monitor scale

- **Status:** review
- **Scope:** Use one disabled-icon mechanism for `AbstractButton` controls
  created by Freeplane's factories. Cover the main and auxiliary toolbars,
  including toggles and dropdown buttons, and icon-bearing menu entries,
  including popup, translated, check box and radio items and submenus.
  Derive the disabled image from the component's current icon at paint
  time and cache it by device scale. Apply this wherever Java handles
  monitor scaling, including Windows and macOS.
- **Motivation:** The Windows Eclipse trial showed pixelated disabled icons,
  consistent with the earlier Undo probe and the symptoms in
  [#393](https://github.com/freeplane/freeplane/issues/393). Rendering from
  the current icon at the paint scale lets Swing use the available source
  detail and keeps the disabled image current when the icon or DPI changes.
- **Scenario:** Disable a toolbar action on a 100% Windows monitor and
  move the open window to a 125% monitor. Its toolbar and menu icons keep
  their logical size and use the Look and Feel's disabled appearance at
  the destination monitor's resolution. If the action changes its icon
  while disabled, the next repaint shows the new artwork. The same
  behavior applies to Swing controls on a macOS Retina display.
- **Constraints:** Preserve logical icon dimensions, the active Look and
  Feel's disabled styling, and component-specific disabled artwork. Use
  the selected icon where Swing uses it for the disabled-selected state.
  Invalidate cached artwork when its source or Look and Feel changes. The
  mechanism must still work when a window starts on a 100% monitor and
  moves to a scaled monitor. Preserve menu entries configured to hide icons.
- **Briefing:** The `freeplane` module owns the Swing factories and icon
  rendering. The Windows trial already supplies the launcher behavior.
  The disabled rendering path can use Java's paint scale on each platform
  without changing the launcher, **Display scale (%)**, or splash policy.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package Swing {
    abstract class AbstractButton {
      + getIcon(): Icon
      + getSelectedIcon(): Icon
      + getDisabledIcon(): Icon
      + getDisabledSelectedIcon(): Icon
    }
    class JButton
    class JToggleButton
    class JMenuItem
    abstract class LookAndFeel {
      + getDisabledIcon(component: JComponent, icon: Icon): Icon
      + getDisabledSelectedIcon(\ncomponent: JComponent,\nicon: Icon\n)\n: Icon
    }
    AbstractButton <|-- JButton
    AbstractButton <|-- JToggleButton
    AbstractButton <|-- JMenuItem
    AbstractButton ..> LookAndFeel : generates missing disabled icons
  }
  @enduml
  ```

  Swing's disabled getters may generate an icon on first access, before
  a paint scale is available. The disabled-selected getter uses the
  selected icon if present and otherwise delegates to the disabled icon.
  FlatLaf filters the image returned by `ImageIcon.getImage()`. For Undo,
  the trial probe found a single-resolution SVG raster at that boundary.
  `CachingIcon` already uses the graphics transform for map painting.
  It caches the latest scale of a fixed source icon and has no disabled
  state or Look and Feel dependency. [Swing API](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/javax/swing/LookAndFeel.html)
  [FlatLaf 3.7.2](https://github.com/JFormDesigner/FlatLaf/blob/3.7.2/flatlaf-core/src/main/java/com/formdev/flatlaf/FlatLaf.java)

  ```plantuml
  @startuml
  participant ToolbarComponentProvider
  participant FreeplaneToolBar
  participant JButtonWithDropdownMenu
  participant MenuActionComponentProvider
  participant MenuRadioActionComponentProvider
  participant JMenuItemBuilder
  participant EntryPopupMenuFactory
  participant TranslatedElementFactory
  participant AbstractButton
  ToolbarComponentProvider -> AbstractButton : create normal, big, toggle, or dropdown button
  FreeplaneToolBar -> AbstractButton : create auxiliary toolbar button
  JButtonWithDropdownMenu -> AbstractButton : add popup action item
  MenuActionComponentProvider -> AbstractButton : create action or check box menu item
  MenuRadioActionComponentProvider -> AbstractButton : create radio menu item
  JMenuItemBuilder -> AbstractButton : create submenu
  EntryPopupMenuFactory -> AbstractButton : create popup action item
  TranslatedElementFactory -> AbstractButton : create translated button or menu item
  @enduml
  ```

  `JMenuItemBuilder` delegates action items to one of the action
  providers. `ToolbarComponentProvider` can return a component it did
  not create. `TranslatedElementFactory.addIcon(...)` can receive a button
  owned by another caller. The repository has no production calls to
  `setDisabledIcon(...)` or `setDisabledSelectedIcon(...)` in these factory
  paths. Existing toolbar and menu builder tests cover construction and
  menu behavior. `EntryPopupMenuFactoryTest` covers entry lookup. None
  exercise disabled painting at a scaled transform.

  `AGENTS.md` documents the distinction between monitor DPI and Freeplane
  display scaling. `README.md` and the existing architecture decisions
  have no icon rendering contract. The project has no glossary.
- **Analysis:**
  - Share disabled rendering across Swing buttons and menu items because
    `AbstractButton` exposes both disabled icon slots and the current
    enabled and selected icons.
  - Choose the raster size at paint time because the monitor can change
    after the factory creates the control. Use the existing Look and
    Feel policy for the disabled appearance.
  - Cache the styled result by source and scale because repainting or
    returning to a previous monitor should reuse the available raster.
  - Share rasterization and device placement with `CachingIcon`. Reuse
    its source raster when it matches the disabled paint requirements.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.core.ui {
    package components {
      class "<plain>**±**</plain> FreeplaneToolBar" as FreeplaneToolBar {
        {static} + <plain>**±**</plain> createButton(action: AFreeplaneAction): AbstractButton
      }
    }
    package menubuilders.menu {
      class "<plain>**±**</plain> ToolbarComponentProvider" as ToolbarComponentProvider {
        + <plain>**±**</plain> createComponent(entry: Entry): Component
      }
      class "<plain>**±**</plain> JButtonWithDropdownMenu" as JButtonWithDropdownMenu {
        + <plain>**±**</plain> addMenuAction(action: Action): JMenuItem
      }
      class "<plain>**±**</plain> MenuActionComponentProvider" as MenuActionComponentProvider {
        + <plain>**±**</plain> createComponent(entry: Entry): Component
      }
      class "<plain>**±**</plain> MenuRadioActionComponentProvider" as MenuRadioActionComponentProvider {
        + <plain>**±**</plain> createComponent(entry: Entry): Component
      }
      class "<plain>**±**</plain> JMenuItemBuilder" as JMenuItemBuilder {
        + <plain>**=**</plain> visit(entry: Entry): void
      }
      class "<plain>**±**</plain> EntryPopupMenuFactory" as EntryPopupMenuFactory {
        + <plain>**=**</plain> createPopupMenu(entry: Entry): JPopupMenu
      }
    }
    package textchanger {
      class "<plain>**±**</plain> TranslatedElementFactory" as TranslatedElementFactory {
        {static} + <plain>**±**</plain> createButton(action: Action, labelKey: String): JButton
        {static} + <plain>**±**</plain> createButtonWithIcon(\naction: Action,\niconKey: String,\ntooltipKey: String\n)\n: JButton
        {static} + <plain>**±**</plain> createToggleButton(labelKey: String): JToggleButton
        {static} + <plain>**±**</plain> createToggleButtonWithIcon(\niconKey: String,\ntooltipKey: String\n)\n: JToggleButton
        {static} + <plain>**±**</plain> createCheckBox(labelKey: String): JCheckBox
        {static} + <plain>**±**</plain> createRadioButton(labelKey: String): JRadioButton
        {static} + <plain>**±**</plain> createMenu(labelKey: String): JMenu
        {static} + <plain>**±**</plain> createMenuItem(labelKey: String): JMenuItem
        {static} + <plain>**±**</plain> createMenuItem(action: Action, labelKey: String): JMenuItem
        {static} + <plain>**±**</plain> createCheckboxMenuItem(labelKey: String): JCheckBoxMenuItem
      }
    }
    package svgicons {
      class "<plain>**+**</plain> DisabledButtonIcon" as DisabledButtonIcon {
        {static} + <plain>**+**</plain> install(button: AbstractButton): void
        + <plain>**+**</plain> getIconWidth(): int
        + <plain>**+**</plain> getIconHeight(): int
        + <plain>**+**</plain> paintIcon(c: Component, g: Graphics, x: int, y: int): void
      }
      class "<plain>**±**</plain> CachingIcon" as CachingIcon {
        ~ <plain>**+**</plain> getCachedImage(scaleX: double, scaleY: double): BufferedImage
      }
      class "<plain>**+**</plain> IconRaster" as IconRaster {
        {static} ~ <plain>**+**</plain> render(\nicon: Icon,\ncomponent: Component,\nscaleX: double,\nscaleY: double,\nwidth: int,\nheight: int\n)\n: BufferedImage
        {static} ~ <plain>**+**</plain> setDeviceOrigin(\ngraphics: Graphics2D,\nx: int,\ny: int,\nalignToPixels: boolean\n)\n: void
      }
    }
    FreeplaneToolBar ..> DisabledButtonIcon : install on new button
    ToolbarComponentProvider ..> DisabledButtonIcon : install after icon setup
    JButtonWithDropdownMenu ..> DisabledButtonIcon : install on new action item
    MenuActionComponentProvider ..> DisabledButtonIcon : install on action item
    MenuRadioActionComponentProvider ..> DisabledButtonIcon : install on radio item
    JMenuItemBuilder ..> DisabledButtonIcon : install on submenu
    EntryPopupMenuFactory ..> DisabledButtonIcon : install on popup action item
    TranslatedElementFactory ..> DisabledButtonIcon : install on new control
    DisabledButtonIcon ..> CachingIcon : reuse a matching source raster
    DisabledButtonIcon ..> IconRaster : render and place the icon
    CachingIcon ..> IconRaster : render and place the icon
  }
  @enduml
  ```

  Install on factory-owned controls while Swing creates them. Cover the
  normal, large, toggle and dropdown branches of `ToolbarComponentProvider`.
  Leave caller-owned controls passed to `addIcon(...)` or returned from a
  populated toolbar entry under their owner's control. Text-only popup
  submenus created by `EntryPopupMenuFactory` need no installation.

  The installer sets the two disabled icon slots once before the factory
  returns the component. Install even if a factory-created control can
  receive its icon later. Honor existing menu icon visibility checks.
  When callers supply specific disabled artwork through Swing's setters,
  that artwork takes precedence in the corresponding slot.

  ```plantuml
  @startuml
  participant "Swing button or menu item" as Button
  participant DisabledButtonIcon as Disabled
  participant "Current icon" as Source
  participant "Look and Feel" as Laf
  Button -> Disabled : paint disabled or disabled-selected icon
  Disabled -> Button : read current icon for that state
  alt cached result for this source, style, and scale
    Disabled -> Disabled : reuse result
  else scaled paint with an axis-aligned transform
    Disabled -> Source : reuse matching raster or paint at device resolution
    Disabled -> Laf : derive disabled appearance from device-size image
    Disabled -> Disabled : cache styled raster
  else unit scale or non-axis-aligned paint
    Disabled -> Laf : derive disabled appearance from original icon
  end
  Disabled -> Button : paint in the existing logical bounds
  @enduml
  ```

  The ordinary disabled slot reads `getIcon()`. The disabled-selected
  slot reads `getSelectedIcon()` and delegates to the current ordinary
  disabled slot when there is no distinct selected icon. An absent source
  occupies zero size and paints nothing. Report the source's logical
  dimensions, including when a replacement icon has a different size.

  For a positive, axis-aligned scale other than 1×, paint the source into
  a transparent raster with each logical dimension multiplied by its
  graphics scale and rounded up. Give the active Look and Feel an
  `ImageIcon` for that raster and pass the actual component to
  `getDisabledIcon(...)` or `getDisabledSelectedIcon(...)`. Draw the result
  at device resolution within the logical icon bounds using a graphics
  copy. Preserve the clip and translated position and avoid a second
  scaling pass. Unit-scale and non-axis-aligned painting ask the Look and
  Feel to style the original icon. When the Look and Feel supplies no
  disabled variant, keep the standard Swing behavior for that control and
  state, including a menu item leaving an unsupported icon blank and a
  button falling back to its source icon. The selected fallback still
  uses the selected source when one exists.

  When the source is a `CachingIcon`, reuse its existing raster only if
  both scales and device dimensions match. The map cache rounds its
  dimensions down, so a fractional extent can require a new raster to
  cover the disabled icon's full bounds. A miss renders directly from the
  source artwork and leaves the map cache available to its current caller.
  Both paths use `IconRaster` for rendering and device placement. The map
  path retains its existing sizing, placement and cache hint rules.

  Read the scale from the actual paint transform. The same install call
  works on Windows and macOS and covers a control created at 100% before
  a move to a scaled monitor. In-window menus and popups on macOS use the
  Swing path. The OS draws the optional macOS screen menu bar.

  Keep a bounded, per-slot cache tied to the source icon identity, logical
  width and height, and active Look and Feel. Keep the four most recently
  used transform scale pairs for the current source and Look and Feel.
  Clear the slot cache when the source or its dimensions change, or when
  the Look and Feel changes. Allocate raster storage only when needed.
  Limit the wrapper to the two disabled icon slots. Use Java 8-compatible
  APIs.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.core.ui.svgicons.DisabledButtonIconTest`
      - **+** `reusesTheDisabledImageWhenReturningToAMonitorScale`: paint
        the same disabled button in Swing at 1×, 1.25×, 2×, and 1.25×.
        Verify logical dimensions stay constant and a 16×16 source is
        filtered at 20×20 and 32×32. Confirm the second 1.25× paint reuses
        the filtered result and lands at the translated device origin.
      - **+** `repaintsDisabledArtworkAfterTheSourceOrLookAndFeelChanges`:
        change the disabled button's source to an icon of different size
        and then change the Look and Feel. At the same scale, confirm
        each repaint uses the new artwork, dimensions, or filter.
      - **+** `usesTheSelectedIconAndRespectsExplicitDisabledArtwork`:
        paint with and without a distinct selected icon. Verify the
        selected source and the ordinary disabled-slot fallback. Set
        explicit disabled and disabled-selected icons and verify that
        Swing paints the correct one for each state.
      - **+** `preservesTheExistingRenderingAtUnitScale`: compare normal
        Swing output and factory-installed output for a button and menu
        item at 1×, including a Look and Feel that returns no disabled
        icon. Verify the standard fallback and a control with no source.
      - **+** `reusesTheSourceRasterAtTheSameScale`: warm the source cache
        with its existing paint hint, then paint a disabled button at the
        same scale and verify the Look and Feel receives the cached image
        without repainting the source.
      - **+** `rendersTheSourceWhenTheCachedRasterDoesNotMatch`: exercise
        both a different scale and a fractional size that requires an extra
        pixel. Verify the filter receives the full requested device size
        and that the source cache entry remains available.
    - **±** `org.freeplane.core.ui.menubuilders.menu.ToolbarComponentProviderTest`
      - **+** `rendersDisabledUndoFromTheSvgAt125Percent`: create a normal
        toolbar Undo button through the provider with `undo.svg` at
        16×16 logical pixels. Paint it enabled and disabled using
        FlatLaf at 125%. Compare the disabled artwork with the same
        filter applied to a direct 20×20 raster of the SVG at the same
        position. This catches the previous logical-size raster stretch.
      - **+** `paintsDisabledIconsAcrossToolbarFactories`: paint disabled
        big, toggle, dropdown and auxiliary toolbar buttons, plus a
        dropdown action item, at 125%. Use a filter that records input
        size to verify the configured icon's scaled dimensions.
    - **±** `org.freeplane.core.ui.menubuilders.menu.JMenuItemBuilderTest`
      - **+** `paintsDisabledIconsAcrossMenuBuilders`: paint a disabled
        action, check box and radio menu item and an icon-bearing submenu
        at 125%. Verify the Look and Feel receives device-size artwork
        and an item configured to hide icons still has no icon to paint.
    - **±** `org.freeplane.core.ui.menubuilders.menu.EntryPopupMenuFactoryTest`
      - **+** `paintsDisabledPopupIconsAtTheCurrentScale`: build and paint
        an action entry through `createPopupMenu(...)` at 125%. Verify
        the disabled style uses the device-size source image.
    - **+** `org.freeplane.core.ui.textchanger.TranslatedElementFactoryTest`
      - **+** `paintsIconsAssignedBeforeAndAfterCreatingTranslatedControls`:
        paint a disabled translated button and menu item at 125% using
        icons supplied at construction and icons assigned afterwards.
        Verify disabled styling uses the current device-size artwork.
  - **Manual tests:**
    - On Windows, compare enabled and disabled Undo and an icon-bearing
      menu item at 100% and 125%. Use Undo to confirm the same hit target
      and transition to disabled. Move the open window in both directions
      between differently scaled monitors where available. Confirm that
      icon sharpness follows the scale and layout stays consistent.
    - On macOS Retina, compare enabled and disabled icons in the toolbar
      and a Swing popup menu with the active Look and Feel. If the native
      screen menu bar is in use, check that it still draws and disables
      menu items normally. Offscreen tests cannot exercise either OS's
      monitor transition or macOS's native menu rendering.
- **Implementation notes:**
  - **Interpretations:** At fractional scales, the cached raster starts at
    the nearest device pixel. The logical icon clip still bounds the draw.

## Subtask: Smooth scaled splash artwork

- **Status:** review
- **Scope:** Use bicubic interpolation to paint the existing splash PNG.
  Preserve the logical splash size and version label placement.
- **Motivation:** [#393](https://github.com/freeplane/freeplane/issues/393)
  reported a jagged splash at 125%. In the Windows Eclipse screenshot,
  a 150% nearest-neighbor render of the existing 804×210 PNG matched the
  sampled banner region pixel for pixel. The sample excluded the mouse
  pointer and separately drawn version label.
- **Scenario:** Start Freeplane at 125% or 150% display scaling. The splash
  artwork fills the same window and its lettering has smoother edges.
  At 100%, the artwork draws at its original resolution.
- **Constraints:** Use the existing 804×210 PNG and Java 8-compatible
  APIs. Keep the Windows release-default decision separate.
- **Briefing:** `FreeplaneSplashModern` loads the PNG as a Swing `ImageIcon`
  and paints the version label separately in `paint(...)`.
- **Research:** The current splash painter sets a text antialiasing hint
  after drawing the PNG. The artwork draw uses the incoming graphics
  context's default image interpolation. The rendering flow is shown in
  the trial research. The current tests lack splash paint coverage.
  `AGENTS.md` documents the distinction between monitor and Freeplane
  scaling. There is no splash rendering guidance in `README.md`.
- **Design:** `FreeplaneSplashModern.paint(...)` calls its package-private
  static `paintSplashImage(Component, Graphics2D, ImageIcon)` for the PNG.
  The method copies the supplied graphics, sets `KEY_INTERPOLATION` to
  `VALUE_INTERPOLATION_BICUBIC`, draws the icon at its existing logical
  origin, and disposes the copy. The version label uses the incoming
  graphics and its existing antialiasing and font metrics.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.main.application.FreeplaneSplashModernTest`
      - **+** `smoothsTheSplashArtworkWhenScaled`: paint the actual PNG
        at 125% and 150%. Compare the output to bicubic and nearest-neighbor
        reference draws and verify the caller's interpolation hint survives.
      - **+** `preservesTheOriginalArtworkAtUnitScale`: compare a 100%
        paint with the original PNG pixel for pixel.
  - **Manual tests:** Start Freeplane on Windows at 100%, 125%, and 150%.
    Check artwork edges and verify the splash size and version label
    placement against the previous rendering at the same scale.

## Subtask: Keep map node text visible when moving between monitors

- **Status:** review
- **Scope:** Resize map node labels to fit the destination monitor's text
  measurements when the monitor scale changes. Cover the root and child
  nodes, including a child with an icon. Exclude outline titles, which
  use a separate text icon and layout path.
- **Motivation:** Moving an open map from 125% to 100% on Windows cut off
  the last letter of `DPI scaling test` and part of `Map text and flag icon`
  on JetBrains Runtime 21. The stored node text was intact.
- **Scenario:** Open a map at 125% Windows scaling and move the window to
  a 100% monitor and back. The root and its children show their complete
  titles on each monitor without editing, zooming or reopening the map.
- **Constraints:** Preserve map zoom, **Display scale (%)**, node width
  limits and the layout held during inline editing. Keep the existing
  launcher and platform scaling policies.
- **Briefing:** In `org.freeplane.view.swing.map`, `MainView` and
  `DetailsView` share `ZoomableLabelUI`. At 100% map zoom, plain text uses
  the component's font metrics. A monitor change can alter the logical
  text width even though the font and map zoom stay the same.
- **Research:** On Windows 11 x64, Freeplane 1.13.6 (`86b1ac1094`) moved
  from a 125% physical monitor to a 100% virtual monitor at 100% map zoom
  and 100% **Display scale (%)**. Each label received a
  `graphicsConfiguration` event. `ZoomableLabelUI.propertyChange` updated
  the renderer, but Swing still considered the plain text labels valid.
  The table shows actual / preferred widths in logical pixels after moving.

  | Runtime | Root | Child with flag | Second child |
  | --- | ---: | ---: | ---: |
  | JetBrains Runtime 21 | 90 / 96 | 144 / 151 | 78 / 80 |
  | Zulu 21 | 95 / 96 | 150 / 151 | 82 / 80 |

  Revalidating the map left all widths unchanged. Revalidating just the
  root label corrected only the root. A temporary listener on each label
  restored all three preferred widths in both directions on both runtimes.
  The outline still clipped text after its text icons were rebuilt.

  The handler is unchanged in `86be85200f`. `NodeHtmlLayoutTest` sets
  content sizes explicitly before painting, so it cannot detect a missing
  layout request on a monitor change. `AGENTS.md` covers scaling and
  hit testing. `README.md` has no monitor-specific instructions.
- **Analysis:**
  - Use the existing label event because each affected label receives it
    and refreshing the map alone leaves child sizes stale.
  - Keep outline rendering separate because it uses `NodeButton` and
    `TextIcon` and needs a different correction.
- **Design:** In `ZoomableLabelUI.propertyChange(PropertyChangeEvent)`,
  separate `graphicsConfiguration` from the grouped renderer updates.
  Leave the non-null check on `ancestor`. Import
  `java.awt.GraphicsConfiguration` and insert this branch immediately
  after the font resolver branch, before the text and font checks.

  ```java
  else if ("graphicsConfiguration".equals(propertyName)
          && e.getNewValue() != null) {
      updateRendererOnPropertyChange(lbl, propertyName);
      GraphicsConfiguration previous = (GraphicsConfiguration) e.getOldValue();
      GraphicsConfiguration current = (GraphicsConfiguration) e.getNewValue();
      if (previous != null) {
          AffineTransform from = previous.getDefaultTransform();
          AffineTransform to = current.getDefaultTransform();
          if (from.getScaleX() != to.getScaleX()
                  || from.getScaleY() != to.getScaleY()) {
              lbl.revalidate();
              lbl.repaint();
          }
      }
  }
  ```

  The next Swing layout pass must size each affected label using the
  destination metrics, subject to its existing size constraints. Leave
  `preferredLayoutData` under the editor's control. Initial attachment
  and same-scale moves retain their existing renderer update. Detachment
  keeps the existing fallback. No extra listener or map traversal is needed.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.view.swing.map.ZoomableLabelUITest`
      - **+** `requestsNewLayoutWhenMonitorScaleChanges` — On the Swing
        event thread, deliver a `graphicsConfiguration` change to a plain
        text label through its installed UI. Observe layout and repaint
        requests after setup. Require both for 125% to 100%, the reverse
        move and a change on either axis alone. The regression must fail
        on the original handler even if the preferred width is correct.
      - **+** `keepsLayoutWhenMonitorScaleIsUnchanged` — With distinct
        configurations at the same scale, including different screen
        origins, a plain label requests no additional layout or repaint.
      - **+** `handlesAttachmentAndDetachmentWithoutAScaleChange` — Send
        null-to-screen and screen-to-null events. Initial attachment
        still refreshes HTML rendering. Neither event requires a previous
        and a current transform or forces a plain label to resize.
      - **+** `keepsTheEditorLayoutDuringAMonitorMove` — Preserve a label's
        layout, change scale, and check its fixed size and text bounds
        until the editor releases them.
  - **Manual tests:** Use a fresh Windows build with JetBrains Runtime 21
    and Zulu 21 separately. At 100% map zoom and **Display scale (%)**,
    move the same open window from 125% to 100% and back twice. A virtual
    second display in extended mode is sufficient. Use the two titles
    above, a flag on the first child and `Second node` on the other side.
    After each move, verify the full text, compare actual and preferred
    widths for these unconstrained nodes, and click near the final letter
    to select each node. Confirm zoom and display scale stay unchanged.
    Synthetic events cannot verify Windows font metrics or hit testing
    across displays. Restore the original Windows display settings.
