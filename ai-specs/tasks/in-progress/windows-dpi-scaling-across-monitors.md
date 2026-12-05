# Task: Use native Windows DPI scaling across monitors

- **Task Identifier:** 2026-12-05-dpi-scaling
- **Scope:** Trial native Windows DPI scaling, then use Windows evidence
  to assess the disabled toolbar icon and splash risks reported in
  [#393](https://github.com/freeplane/freeplane/issues/393). Keep the
  release-default decision separate from the trial and make it after
  Windows verification and the rendering assessments.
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
- **Constraints:** Keep Java 8 support. Leave macOS and Linux behavior
  unchanged. A single Windows monitor can verify rendering at 125%, but
  cannot verify that an open window switches scale between monitors.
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
  and Freeplane's startup calculation with controlled inputs, not native
  Windows rendering. No Windows GUI check or mixed-DPI monitor move has
  been performed. On Windows, use Java 21 and run the same focused tests
  from the repository root in PowerShell:

  ```powershell
  gradle '-Djava.net.preferIPv4Stack=true' '-Djava.awt.headless=true' '-PTestLoggingFull' `
    :freeplane_framework:test --tests org.freeplane.launcher.LauncherUiScalingTest `
    :freeplane:test --tests org.freeplane.core.ui.components.UIToolsDisplayScaleTest
  ```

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
  - **Rendering options for the follow-up assessments:**
    - The discussed disabled-icon fix is local to
      `ToolbarComponentProvider`: supply an explicit disabled icon for
      SVG toolbar buttons, preserve logical dimensions, render at the
      current graphics transform, then apply the active Look and Feel's
      disabled appearance. Do not change enabled or non-SVG toolbar
      icons or alter `FreeplaneIconFactory.toImageIcon(...)` globally.
      No icon fix is approved or implemented in this trial.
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

## Subtask: Assess disabled SVG toolbar icons under native Windows DPI scaling

- **Status:** backlog
- **Scope:** Produce Windows rendering evidence for enabled and disabled
  SVG toolbar icons at 125%, using the Undo comparison from the trial.
  Determine whether a reproduced disabled-icon difference warrants a fix
  before changing the release default.
- **Motivation:** [#393](https://github.com/freeplane/freeplane/issues/393)
  reported jagged disabled icons but not enabled icons. The headless
  probe identified different rendering paths but did not establish the
  result on Windows.
- **Constraints:** Reuse the trial evidence where it answers the
  question. Do not change icon rendering in this investigation.

## Subtask: Assess splash size and sharpness under native Windows DPI scaling

- **Status:** backlog
- **Scope:** Compare the existing splash under native Windows DPI scaling
  at 100% and 125%. Document whether a change is needed and the effect
  of the discussed approaches on image sharpness, window size, and
  version text placement.
- **Motivation:** [#393](https://github.com/freeplane/freeplane/issues/393)
  reported a jagged splash at 125%. The trial leaves splash rendering
  unchanged and does not choose a splash size policy.
- **Constraints:** A single monitor is sufficient for the comparison.
  Do not change splash rendering or choose a release default in this
  investigation.
