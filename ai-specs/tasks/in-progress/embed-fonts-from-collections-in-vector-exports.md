# Task: Embed fonts from collections in vector exports

- **Task Identifier:** 2026-12-28-font-collections
- **Scope:** Upgrade the vector export libraries, then assess the cost and
  coverage of discovering faces in TrueType and OpenType collections
  (`.ttc` and `.otc`) on macOS. The goal is to embed eligible faces in
  SVG, Dynamic SVG (HTML) and PDF and include eligible families in the
  shared replacement font list. Collection support itself is not part
  of the upgrade or investigation.
- **Motivation:** Java can display a font on macOS without exposing its
  file path. Directory discovery skips collections such as Helvetica
  and Menlo. A label can therefore lose selectable text in PDF even
  when the installed face permits embedding.
- **Scenario:** A map uses regular and bold faces from one collection.
  With shapes off, the intended PDF keeps both labels selectable in
  their original faces. In **Embed fonts** mode, both SVG formats
  display those faces without relying on the recipient's installed
  fonts. The replacement list offers the family if its regular face
  qualifies. Unused faces are not embedded.
- **Constraints:** Keep the Java 8 target. Update the existing libraries
  only in the dependency upgrade subtask.
  Limit collection support to static TrueType and OpenType/CFF faces
  that would qualify as standalone fonts. Defer CFF2 and variable fonts.
  Preserve discovery modes, embedding restrictions, ambiguity checks,
  replacement and outline behavior, and the shapes override. No
  cross-export cache or FOP font auto-detection. Keep directory lookup
  out of Java-only mode. Load only requested faces, recheck their
  identity and embedding rights and keep extraction separate from
  optional SVG subsetting.
  - For both baselines and the collection trial, keep the Mac, JDK,
    installed fonts, profile, map and discovery settings fixed. Measure
    the startup replacement list separately from cold and warm export
    discovery. Repeat each measurement and record elapsed time, sampled
    allocations, peak heap, eligible Java faces and replacement families.
- **Briefing:** The `freeplane_plugin_svg` module shares font discovery
  between the replacement list and all three exporters. They expect a
  standalone font program for each selected face. Finding a face does
  not establish that it can be extracted and embedded correctly.
- **Analysis:**
  - Measure discovery before and after upgrading the libraries so that
    the later trial can distinguish the cost of collection discovery
    from the effect of the upgrade.
  - Review the macOS measurements before deciding whether to implement
    collection support because the cost of scanning these files is unknown.
  - Defer the collection implementation breakdown until the findings
    are accepted so that each later change can deliver usable export
    behavior.

## Subtask: Upgrade the vector export libraries

- **Status:** review
- **Scope:** Record the current macOS discovery baseline. In
  `freeplane_plugin_svg`, upgrade FontBox, PDFBox IO and PDFBox together
  from 3.0.3 to 3.0.8, the FOP modules from 2.11 to 2.12 and the Batik
  modules from 1.19 to 1.20. Verify the packaged libraries and existing
  replacement list, SVG, Dynamic SVG (HTML) and PDF behavior. Repeat the
  baseline measurements with the upgraded libraries.
- **Motivation:** The exporters must work with the new versions even
  if collection support never ships. FOP 2.12 declares FontBox 3.0.3,
  so compatibility with 3.0.8 needs verification in Freeplane.
- **Constraints:** Keep collections excluded from both baselines. Do
  not introduce new export features or change font selection policy.
- **Research:**
  - The plugin declares three Batik modules and pins three FOP and three
    PDFBox modules without their transitive dependencies. The root build
    uses the plugin's `lib` configuration for both the OSGi bundle class
    path and the libraries copied to `BIN`.
  - The launcher opens `java.desktop/sun.font` to the unnamed modules.
    Startup enumerates replacement families; an export builds its own
    catalog. The two paths share the discovery code shown below.
  - No user preference, public API or documented build command changes.
- **Analysis:**
  - Use the same external probe for both versions and the later trial
    to separate font discovery from UI, rendering and output costs.
  - Use five fresh processes per version and Java Flight Recorder (JFR)
    to compare variation, sampled allocations and heap use. Keep the
    procedure here so Windows can run the same comparison.
  - Verify only the plugin package and the 97 selected tests to avoid
    rebuilding the distribution or launching separate test processes.
- **Design:**
  - Measure the standalone-only catalog at `a88e4e84c0` first. Change only
    the nine dependency versions in `freeplane_plugin_svg/build.gradle`
    as specified in Scope. Keep the existing dependency exclusions.
  - Repeat the measurements with identical settings. Each process runs
    startup discovery, then the first and second export lookups, with
    a new catalog for each. Count eligible faces and families after the
    timed work. Record the workload, results and Windows commands here.
  - **Living documents:** None affected.
- **Test specification:**
  - **Automated tests:**
    - **=** `SvgExportFontsTest`
      - **=** `doesNotOpenCollectionFilesDuringDiscovery`: keep collections
        excluded.
      - **=** `readsFullBytesOnlyForTheRequestedFace`: keep loading lazy.
      - **=** `appliesEmbeddingRestrictionsInEveryMode`: retain embedding
        checks.
    - **=** `SvgReplacementFontPropertyTest`
      - **=** `opensPreferencesWhileReplacementFontsAreBeingDiscovered`:
        keep discovery off the preferences UI thread.
    - **=** `SvgExportFontLayoutTest`
      - **=** `embedsUserFontsInBothSvgFormats`: embed user fonts in SVG
        and Dynamic SVG.
      - **=** `laysOutAttributeTablesWithTheExportFonts`: measure attribute
        columns with the selected fonts.
    - **=** `ExportPdfTest`
      - **=** `embedsTheOriginalFaceAndKeepsTextSelectable`: retain the
        embedded face and selectable text.
      - **=** `laysOutTheReplacementBeforeWritingSelectableText`: use the
        replacement during layout.
  - **Manual tests:**
    - Check the packaged plugin's JARs against its OSGi class path and
      the target versions. Compare coverage and timings on the same host.
- **Implementation notes:**
  - **Tradeoffs:** An external benchmark keeps the comparison independent
    of application startup, map painting, output and dialogs. The fixed
    workload represents a map by its eight font requests, not a loaded
    map file. Only discovery and loading of selected faces are timed.
    The baseline measurements and reproduction steps are in the
    collection trial's Research section below.

## Subtask: Measure discovery cost and coverage on macOS

- **Status:** backlog
- **Scope:** After the upgrade, compare its standalone-only baseline
  with a metadata-only trial using the same version of FontBox. Report
  absolute and relative changes and run-to-run variation for each
  baseline measurement. Count collections opened and faces inspected.
  Identify additional eligible faces and families, and formats absent
  from the machine. Record the comparison and its limits in Findings.
- **Motivation:** The decision to support collections depends on how
  many more faces Freeplane can find and how much time and memory
  discovery adds.
- **Constraints:** Do not ship product, test, build, configuration,
  runtime or related documentation changes. Do not extract fonts or
  change the exporters. Keep trial code and recordings outside the
  repository.
- **Briefing:** The preference worker asks for all replacement families.
  An export looks up only the faces requested by the map. The two paths
  can incur different costs even with the same installed fonts.
- **Research:**

  ```plantuml
  @startuml
  participant SvgReplacementFontProperty as Preferences
  participant SvgExportText as Export
  participant SvgExportFonts as Fonts
  participant JavaFontFileLocator as Java
  participant DirectoryFontFileLocator as Directory
  alt Startup
    Preferences -> Fonts : discover().replacementFamilies()
  else Export with no replacement
    Export -> Fonts : discover()
    Export -> Fonts : findOriginal(requested)
  end
  loop Each uncached physical face in AUTO
    Fonts -> Java : locate(font)
    opt Java supplies no path
      Fonts -> Directory : locate(font)
      opt First directory lookup
        Directory -> Fonts : inspect candidate files
        Fonts --> Directory : standalone names only
      end
    end
  end
  @enduml
  ```

  - The task Reduce SVG font discovery time and memory traced most startup
    worker allocations to FOP auto-detection. FOP reopened collections
    for individual faces. Those historical measurements are not the
    baseline for this comparison.
  - The task Discover user fonts and embed map text in PDF made automatic
    lookup the default. On macOS, `CFont` can leave `PhysicalFont.platName`
    null.
  - Before the upgrade, FontBox 3.0.3 provides
    `TrueTypeCollection.processAllFontHeaders`.
    It opens a collection once and selects a parser for each face.
    FOP 2.11's `FontFileFinder` lists `.ttc` but not `.otc` files.
  - Each face has its own table directory and may share tables with
    other faces in an [OpenType collection][collections].
  - Neither the README nor the build guide specifies a discovery budget.
    No project glossary or relevant architecture decision was found.

  **Standalone baselines for the collection trial**

  The reference Mac ran macOS 26.7.5 (25G450), arm64, Zulu
  21.0.13+9, Gradle 9.5.1 and AUTO discovery without a replacement.
  The original checkout (`a88e4e84c0`) used Batik 1.19, FOP 2.11
  and PDFBox 3.0.3. The upgraded checkout used 1.20, 2.12 and 3.0.8
  respectively. Neither included collections.

  **Median / minimum–maximum** across five runs per version:

  | Version | Phase | ms | Allocated MiB | Heap peak MiB |
  |---|---|---:|---:|---:|
  | before | startup | 799.367 / 780.035–1162.682 | 15.88 / 15.88–16.07 | 22.55 / 22.55–25.12 |
  | before | cold | 85.014 / 83.455–100.999 | 24.58 / 24.58–24.76 | 37.03 / 37.03–37.60 |
  | before | warm | 55.681 / 53.893–72.373 | 23.06 / 22.72–23.06 | 35.61 / 35.60–38.06 |
  | after | startup | 786.791 / 767.175–854.959 | 15.88 / 15.86–15.88 | 22.56 / 22.56–22.56 |
  | after | cold | 81.895 / 78.631–89.211 | 24.58 / 24.57–24.59 | 37.04 / 37.04–37.04 |
  | after | warm | 53.291 / 52.087–57.975 | 23.06 / 23.06–23.10 | 35.61 / 35.61–38.18 |

  All ten runs found **86 eligible faces** and **50 replacement
  families**. Both export phases matched **4 of 8** requests: regular
  and bold Arial and Times New Roman. Neither style of Helvetica or
  Menlo matched. These are discovery results, not proof of embedding.

  Compared with the original versions, the upgraded medians were
  12.576 ms lower at startup (1.6%), 3.119 ms lower on the first export
  (3.7%) and 2.390 ms lower on the second (4.3%). The ranges overlap;
  five runs do not establish a speedup. Median sampled allocation and
  peak heap each changed by less than 0.01 MiB in every phase.

  <details>
  <summary>Raw macOS readings (bytes, not MiB)</summary>

  ```text
  version run phase ms allocated_bytes samples peak_heap_bytes
  before 1 startup 1162.682 16854024 43 26339248
  before 1 cold 100.999 25896744 60 39426408
  before 1 warm 72.373 24167720 55 37328256
  before 2 startup 840.160 16662456 45 23647992
  before 2 cold 85.569 25966392 64 38835456
  before 2 warm 55.681 23820136 51 39908272
  before 3 startup 794.591 16647392 45 23648392
  before 3 cold 84.457 25772680 59 38829072
  before 3 warm 53.893 24184408 55 37340936
  before 4 startup 780.035 16647232 45 23648304
  before 4 cold 85.014 25772760 59 38828864
  before 4 warm 55.181 24184232 55 37341272
  before 5 startup 799.367 16647648 46 23648320
  before 5 cold 83.455 25772872 59 38828792
  before 5 warm 56.772 24184328 54 37338008
  after 1 startup 854.959 16649904 46 23652248
  after 1 cold 89.211 25767480 59 38835544
  after 1 warm 57.975 24223120 52 40029664
  after 2 startup 786.791 16632312 45 23656552
  after 2 cold 81.895 25780896 59 38835288
  after 2 warm 53.291 24181104 55 37344384
  after 3 startup 773.378 16632248 45 23656544
  after 3 cold 81.074 25770648 59 38835264
  after 3 warm 52.176 24181752 55 37344592
  after 4 startup 787.579 16649800 45 23652656
  after 4 cold 84.871 25770272 59 38835560
  after 4 warm 54.234 24181576 55 37344088
  after 5 startup 767.175 16650000 45 23652312
  after 5 cold 78.631 25770600 59 38835480
  after 5 warm 52.087 24178832 55 37344616
  ```

  </details>

  **What the benchmark measures**

  Each fresh JVM starts JFR and requests GC before each timed phase.
  Startup is the first call to `discover().replacementFamilies()`,
  not desktop launch time. Cold means the first export after startup;
  warm repeats the same requests. Each export calls `discover()` once
  and `findOriginal` for each face. OS disk caches are not cleared.
  No Freeplane profile is read. All fonts are 18 pt. The launcher's
  access to Java font internals is enabled.

  JFR allocation weights estimate bytes allocated on the calling thread,
  not retained memory. Peak is the largest sample of JVM-wide used heap
  (1 ms target plus an end sample); brief spikes can be missed. The
  probe counts nonempty candidates by PostScript name after timing.
  Startup counts all eligible candidates and distinct replacement
  families; export counts only requested candidates and loaded faces.

  <details>
  <summary>Repeat the comparison on Windows (PowerShell, JDK 21)</summary>

  Use the same account, JDK and installed fonts throughout. Keep this
  task open from the upgraded checkout. Use a separate working tree at
  `a88e4e84c0` for **before** and the upgraded checkout for **after**.
  The old commit does not contain these instructions. Do not copy its
  classpath to the upgraded checkout. Compare within each OS, not
  Windows times against Mac times.

  1. From the upgraded checkout, create a fresh probe directory outside
     the repository. Confirm that Gradle, Java and javac use JDK 21.

     ```powershell
     $d = Join-Path $env:TEMP ("font-probe-" + [guid]::NewGuid())
     New-Item -ItemType Directory -Path $d
     java -version
     javac -version
     gradle --version
     ```

  2. Save the two source blocks below as `probe.gradle` and
     `FontBaseline.java` under `$d` (UTF-8 without BOM). The probe uses
     Java 21; it is not part of the Java 8 plugin.
  3. In the same PowerShell session, run the block from each checkout
     root. Enter `before` in the old checkout and `after` in the upgraded
     one. Gradle builds the plugin runtime classpath, then javac compiles
     the external probe against it. Stop on any nonzero exit.

     ```powershell
     $label = Read-Host 'Version (before or after)'
     gradle -I "$d\probe.gradle" "-PprobeDir=$d" `
         :freeplane_plugin_svg:fontProbePath
     if ($LASTEXITCODE) { throw 'Gradle failed' }
     javac "@$d\cp.args" -d $d "$d\FontBaseline.java"
     if ($LASTEXITCODE) { throw 'Compilation failed' }
     Push-Location $d
     try {
         foreach ($i in 1..5) {
             java '@cp.args' -Xms256m -Xmx1g `
                 '--add-opens=java.desktop/sun.font=ALL-UNNAMED' `
                 '-Dorg.freeplane.export.fontDiscovery=AUTO' `
                 org.freeplane.plugin.svg.FontBaseline "$label-$i.jfr" |
                 Tee-Object "$label-$i.txt"
             if ($LASTEXITCODE) { throw "Probe $i failed" }
         }
     } finally { Pop-Location }
     ```

  4. Each phase prints, in order: name, elapsed ms, sampled allocation
     bytes, allocation sample count, peak used heap bytes, eligible
     candidates and matches. Divide bytes by 1,048,576 for MiB. Sort each
     column's five values separately: the third is the median, the first
     and last give the range. Keep all five runs. Compare `requests` and
     `hits` between versions; missing fonts can resolve to logical Java
     fonts on Windows. Do not substitute fonts between runs.

  **probe.gradle**

  ```groovy
  gradle.projectsEvaluated {
      def svg = gradle.rootProject.project(':freeplane_plugin_svg')
      def dir = new File(svg.property('probeDir'))
      def cp = svg.sourceSets.main.runtimeClasspath
      svg.tasks.register('fontProbePath') {
          dependsOn cp
          doLast {
              def paths = dir.absolutePath + File.pathSeparator + cp.asPath
              new File(dir, 'cp.args').setText(
                  '-classpath "' + paths.replace('\\', '/') + '"', 'UTF-8')
          }
      }
  }
  ```

  **FontBaseline.java**

  ```java
  package org.freeplane.plugin.svg;

  import java.awt.Font;
  import java.nio.file.Path;
  import java.time.Instant;
  import java.util.ArrayList;
  import java.util.List;
  import java.util.Locale;
  import java.util.Map;
  import java.util.Optional;
  import java.util.concurrent.Executors;
  import java.util.concurrent.TimeUnit;
  import jdk.jfr.Event;
  import jdk.jfr.Name;
  import jdk.jfr.Recording;
  import jdk.jfr.consumer.RecordingFile;

  public class FontBaseline {
      @Name("probe.Heap")
      static class Heap extends Event {
          long bytes;
      }

      static void sample() {
          var runtime = Runtime.getRuntime();
          var event = new Heap();
          event.bytes = runtime.totalMemory() - runtime.freeMemory();
          event.commit();
      }

      record Phase(String name, Instant start, Instant end, long nanos,
                   long eligible, List<String> matches) {}

      static Phase measure(String name, List<Font> requests)
              throws ReflectiveOperationException {
          System.gc();
          sample();
          var start = Instant.now();
          long before = System.nanoTime();
          var catalog = SvgExportFonts.discover();
          var matches = new ArrayList<String>();
          if (requests.isEmpty()) {
              matches.addAll(catalog.replacementFamilies());
          } else {
              for (var font : requests) {
                  var face = catalog.findOriginal(font);
                  if (face != null) matches.add(face.javaFont.getPSName());
              }
          }
          long nanos = System.nanoTime() - before;
          sample();
          var end = Instant.now();
          var field = SvgExportFonts.class.getDeclaredField("candidates");
          field.setAccessible(true);
          var candidates = (Map<?, ?>) field.get(catalog);
          long eligible = candidates.values().stream()
              .filter(value -> ((Optional<?>) value).isPresent()).count();
          return new Phase(name, start, end, nanos, eligible, matches);
      }

      public static void main(String[] args) throws Exception {
          var file = Path.of(args[0]);
          long worker = Thread.currentThread().threadId();
          SvgExportFonts.configureLogging();
          List<Phase> phases = new ArrayList<>();
          try (var recording = new Recording();
               var timer = Executors.newSingleThreadScheduledExecutor()) {
              recording.enable("jdk.ObjectAllocationSample")
                       .with("throttle", "1000/s");
              recording.enable(Heap.class).withoutStackTrace();
              recording.start();
              timer.scheduleAtFixedRate(FontBaseline::sample, 0, 1,
                                        TimeUnit.MILLISECONDS);
              phases.add(measure("startup", List.of()));
              var requests = new ArrayList<Font>();
              for (var name : List.of("Arial", "Times New Roman",
                                      "Helvetica", "Menlo")) {
                  for (int style : List.of(Font.PLAIN, Font.BOLD))
                      requests.add(new Font(name, style, 18));
              }
              System.out.println("requests=" + requests.stream()
                  .map(Font::getPSName).toList());
              phases.add(measure("cold", requests));
              phases.add(measure("warm", requests));
              recording.stop();
              recording.dump(file);
          }
          var events = RecordingFile.readAllEvents(file);
          for (var phase : phases) {
              long allocated = 0, peak = 0;
              int samples = 0;
              for (var event : events) {
                  var time = event.getStartTime();
                  if (time.isBefore(phase.start) || time.isAfter(phase.end))
                      continue;
                  switch (event.getEventType().getName()) {
                      case "probe.Heap" ->
                          peak = Math.max(peak, event.getLong("bytes"));
                      case "jdk.ObjectAllocationSample" -> {
                          if (event.getThread().getJavaThreadId() == worker) {
                              allocated += event.getLong("weight");
                              samples++;
                          }
                      }
                  }
              }
              System.out.printf(Locale.ROOT,
                  "%s %.3f %d %d %d %d %d%n", phase.name,
                  phase.nanos / 1e6, allocated, samples, peak, phase.eligible,
                  phase.matches.size());
              if (!phase.name.equals("startup"))
                  System.out.println("hits=" + phase.matches);
          }
      }
  }
  ```

  </details>

- **Analysis:**
  - Compare absolute and relative differences without a fixed pass
    threshold because cost must be weighed against added coverage
    and run-to-run variation.

[collections]: https://learn.microsoft.com/en-us/typography/opentype/spec/otff#font-collections
