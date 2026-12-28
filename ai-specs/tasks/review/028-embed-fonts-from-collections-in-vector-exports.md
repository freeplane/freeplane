# Task: Embed fonts from collections in vector exports

- **Task Identifier:** 2026-12-28-font-collections
- **Status:** in-progress
- **Scope:** After the library upgrade and macOS discovery measurements,
  support eligible static TrueType and CFF faces in both `.ttc` and
  `.otc` collections. Offer eligible families in the shared replacement
  list. Embed only the faces used by SVG, Dynamic SVG (HTML) and PDF,
  never the collection file. Move FOP binding checks and verification
  of the finished PDF from production to integration tests. Also
  preserve the physical face selected by Java for standalone fonts
  such as Bradley Hand on macOS. Support synthetic bold and italic
  in all three exports when the selected face lacks a requested style.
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
  fallback for ineligible faces and the shapes override. No
  cross-export cache or FOP font auto-detection. Keep directory lookup
  out of Java-only mode. Load only requested faces, recheck their
  identity and embedding rights and keep extraction separate from
  subsetting. Keep complete faces for layout. Leave the choice of
  embedded bytes to each exporter. Dynamic SVG keeps its optional
  TrueType subsetting. “Subset embedded fonts in static SVG exports”
  can enable the same policy for static SVG before or after this task.
  - Keep catalog lookup metadata-only. Identify a collection member by
    its source file, member index and expected OpenType PostScript name.
    A shared internal CFF name is not proof of a shared source face.
  - Supply one complete, validated standalone program per used physical
    face to the PDF worker, after any compatibility corrections. Preserve
    its OS/2 permissions. Never pass a collection or an SVG
    subset to FOP. The separate task “Subset embedded fonts in PDF
    exports” determines how much of each face goes into the PDF.
    Do not require that change or override the embedding mode here.
  - Keep explicit aliases, normal export error handling, temporary
    file cleanup and atomic publication.
    Remove `PdfExportFonts.verifyBindings` and `verifyEmbeddedFaces`
    from production. Do not reopen the generated PDF to verify fonts.
  - In integration tests, check each alias's FOP binding, staged URI,
    complete program and expected embedding mode. Check the actual
    resource used by each selectable run and its text against the
    source label. Require exact decoded bytes for full embedding. For
    subsets, compare rendered glyphs and placement with full embedding.
    Names or a set of programs alone cannot detect swaps.
  - For both baselines and the collection trial, keep the Mac, JDK,
    installed fonts, profile, map and discovery settings fixed. Measure
    the startup replacement list separately from cold and warm export
    discovery. Repeat each measurement and record elapsed time, sampled
    allocations, peak heap, eligible Java faces and replacement families.
- **Briefing:** The `freeplane_plugin_svg` module shares font discovery
  between the replacement list and all three exporters. They expect a
  standalone font program for each selected face. Finding a face does
  not establish that it can be extracted and embedded correctly.
- **Research:**

  **Extracting one member.** A separate macOS experiment used the
  upgraded libraries and the 373 additional candidates from the
  discovery trial. Extraction was not part of the discovery timings.

  - FontBox's `TrueTypeCollection.processAllFontHeaders` supplied the
    member order and PostScript names. `TrueTypeCollection(File)` buffers
    the collection, and a member's `getOriginalData()` still starts with
    `ttcf`. It is not a standalone font stream.
  - The experiment used PDFBox IO's `RandomAccessReadBufferedFile` to
    read the selected member's table directory. Offsets refer to the
    start of the collection, including for shared tables. It copied
    only referenced tables, omitting the invalidated `DSIG` signature.
    For Helvetica-Bold and KohinoorDevanagari-Regular, repacking tables
    read with FontBox's `getTableBytes` produced identical bytes.
  - A version of `SvgTrueTypeSubset.writeFont` that also accepts `OTTO`
    instead of always writing the TrueType signature rebuilt the sorted
    directory, padding, offsets, checksums and `head.checkSumAdjustment`.
    No glyphs were removed or renumbered.
  - For 122 faces, Java returned a different PostScript name after a
    plain table copy, e.g. `Menlo Bold` instead of `Menlo-Bold`. Adding
    the missing Windows English `name` ID 6 record (3, 1, 0x0409) in
    UTF-16BE from the existing Mac Roman ID 6 (1, 0, 0) preserved the
    original identity without guessing from a display name.
  - 100 TrueType faces lacked a Microsoft `cmap` record needed by FOP.
    The experiment pointed a missing (3, 1) or (3, 10) record at the
    existing Unicode format 4 or 12 subtable respectively. It preserved
    the mappings. The two compatibility groups overlap.
  - After these adjustments, all 313 TrueType and 60 CFF faces passed
    the structural and checksum checks. FontBox confirmed the expected
    PostScript name, weight, italic flag and embedding rights. Java's
    `Font.createFont` returned the expected PostScript name for all 373.

  **Single-face export results.** Each row used a separate export.
  Sizes are bytes before optional SVG subsetting or PDF compression.

  | OpenType PostScript name | Collection | Standalone |
  |---|---:|---:|
  | Helvetica | 2,369,592 | 421,732 |
  | Helvetica-Bold | 2,369,592 | 443,248 |
  | Menlo-Regular | 2,156,036 | 630,468 |
  | Menlo-Bold | 2,156,036 | 605,364 |
  | KohinoorDevanagari-Regular | 1,400,200 | 279,308 |
  | KohinoorDevanagari-Bold | 1,400,200 | 288,260 |
  | AppleSDGothicNeo-Bold | 55,373,848 | 3,155,712 |
  | HiraMinProN-W3 | 19,409,608 | 9,578,592 |

  - SVG CSS and the Dynamic SVG manifest contained the exact standalone
    bytes in all eight cases. Seven passed the existing PDF verifier.
    For `AppleSDGothicNeo-Bold`, FOP reported `AppleSDGothicNeoB`, the
    internal name in the CFF Name INDEX.
  - An experimental verifier checked the OpenType name against Java and
    read the expected CFF name with FontBox for FOP and PDF. It retained
    the alias, URI, full embedding and byte checks. All eight passed;
    PDFBox extracted `Map42` from each PDF.
  - These checks did not cover two faces in one PDF, full map export,
    visual rendering, Windows or actual `.otc` files. Both outline
    formats occurred in `.ttc` files on this Mac.

  **CFF names in PDF.** Of the 60 additional CFF faces, 31 had an
  internal name different from their OpenType PostScript name. Eight
  internal names each identified two distinct OpenType faces:

  | CFF Name INDEX | OpenType PostScript names |
  |---|---|
  | TamilGranthaBrahmiSangamMN-Bold | GranthaSangamMN-Bold, TamilSangamMN-Bold |
  | TamilGranthaBrahmiSangamMN-Regular | GranthaSangamMN-Regular, TamilSangamMN |
  | ITFDevanagari-Bold | ITFDevanagari-Bold, ITFDevanagariMarathi-Bold |
  | ITFDevanagari-Regular | ITFDevanagari-Book, ITFDevanagariMarathi-Book |
  | ITFDevanagari-Semibold | ITFDevanagari-Demi, ITFDevanagariMarathi-Demi |
  | ITFDevanagari-Light | ITFDevanagari-Light, ITFDevanagariMarathi-Light |
  | ITFDevanagari-Medium | ITFDevanagari-Medium, ITFDevanagariMarathi-Medium |
  | SignPainter-HouseScript | SignPainter-HouseScript, SignPainter-HouseScriptSemibold |

  The [OpenType naming specification](https://learn.microsoft.com/en-us/typography/opentype/spec/name)
  permits multiple faces to share a CFF table. Both Sangam pairs and
  all five Devanagari pairs reference the same CFF offset and length
  within each pair. The Devanagari faces have separate `cmap` tables.
  The SignPainter faces instead have distinct CFF programs (94,924
  and 116,448 bytes) with the same internal name.

  `SvgExportText` assigns a distinct alias to each used face. FOP 2.12's
  `PDFResources.addFonts` passes the used-font key and the embedding
  name separately to `PDFFactory.makeFont`. The factory looks up the
  resource by key. In contrast, `PdfExportFonts.verifyEmbeddedFaces`
  looks up one expected face per name. Simply switching that map to
  CFF names would overwrite one face of a pair.

  **Two faces with the same CFF name in one PDF.** A separate probe
  used Freeplane's `PdfExportFonts.configuration()` with the unmodified
  FOP 2.12 `PDFTranscoder`, without either Freeplane verification hook.
  Automatic font lookup and text stroking were off. Each extracted
  face had its own alias and full embedding enabled.

  - For each pair above, vary registration order and first use
    independently. Alternate the two aliases across four SVG text runs
    on one page. Use `A1`, `B2`, `C3`, `D4` for SignPainter and Sangam,
    and `०१`, `२३`, `४५`, `६७` for Devanagari.
  - In all 32 PDFs, FOP assigned two distinct resources (`F15`, `F16`)
    with the same base font name. PDFBox 3.0.8 extracted all labels.
    For every character in all 128 runs, its PDF font resource contained
    the exact standalone bytes for the requested face. Reversing either
    order produced no swaps. This included SignPainter's two different
    outline programs as well as the seven pairs sharing outlines.
  - The probe checked resource selection and text extraction, not
    visual rendering, complex script shaping or a full Freeplane map.
    No renaming, exclusion or conversion to outlines was needed.
- **Analysis:**
  - Measure discovery before and after upgrading the libraries so that
    the later trial can distinguish the cost of collection discovery
    from the effect of the upgrade.
  - Include both collection suffixes because the member's tables, not
    the filename, distinguish TrueType from CFF outlines.
  - Keep extraction on demand because the measured discovery cost
    covered headers only, not loading hundreds of complete programs.
  - Keep full-face extraction independent of subsetting so that a face
    that permits embedding but forbids subsetting remains usable.
  - Keep synthesis independent of static SVG subsetting because
    capture determines which characters use each face, not how the
    exporter packages its bytes.
  - Separate the complete input to FOP from the final PDF program
    because a subset can change glyph numbers, names and encoding
    without changing which physical face the reader sees.
  - Distinguish the OpenType face name from the internal CFF name
    because Java and FOP can report different names for the same bytes.
  - Verify FOP bindings and embedded programs in integration tests
    because the production name check can reject valid faces and
    rereading every PDF duplicates work. A silent substitution on an
    untested system font will no longer be detected at runtime.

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

- **Status:** review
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
- **Design:**
  - Run the external baseline harness on the same Mac, JDK and plugin
    classpath. Alternate five fresh control processes and five trial
    processes. Keep the eight requests, AUTO, heap sizes, JFR settings
    and startup, cold and warm phases unchanged. Compare the trial with
    both the recorded upgraded baseline and the new control.
  - Use temporary copies of the discovery classes outside the repository.
    Inspect each distinct collection path once per catalog. Read the
    table directories to distinguish static TrueType and CFF outlines
    from variable, CFF2 and other faces. Use FontBox 3.0.8 to read the
    headers and keep the existing Java name, ambiguity, embedding and
    style checks. Count files separately from file opens.
  - Check the font roots independently for OTC files because FOP 2.12
    lists TTC but does not include OTC in its filename filter. Separate
    file suffix from outline format. Report absent inputs as unmeasured.
  - Keep standalone loading as in the control. Stop at matching metadata
    for collection faces. Compare candidate and family names outside
    the timed windows. No collection extraction or font registration.
- **Test specification:**
  - **Manual tests:**
    - Verify the control reproduces the reference face and family counts
      and requested PostScript names. Check each phase's files and faces
      against the inventory and report unsupported or unreadable data.
    - Report time, allocation and peak heap ranges and median differences.
      Distinguish metadata matches from tested embedding.
- **Findings:**
  **Coverage.** With the upgraded libraries at `420b88f8df`, counting
  collection headers raised the number of eligible Java faces from
  86 to 459 (+373, +434%) and replacement families from 50 to 151
  (+101, +202%). No standalone candidate or family was lost. All five
  runs per variant agreed. Both export phases matched 8/8 requests
  instead of 4/8: the additional metadata matches were `Helvetica`,
  `Helvetica-Bold`, `Menlo-Regular` and `Menlo-Bold`.

  **Cost.** The same Mac ran the five control/trial pairs in that order.
  The control reran the original upgraded probe. The trial used the
  same settings and workload from Research. Figures are medians, with
  differences calculated before rounding. Δ control compares the trial
  to the new control. Δ prior compares it to the earlier upgraded
  standalone baseline, not to the old libraries.

  | Phase | Metric | Control | Trial | Δ control | Δ prior |
  |---|---|---:|---:|---:|---:|
  | startup | ms | 831.85 | 876.55 | +44.71 (+5.4%) | +89.76 (+11.4%) |
  | startup | alloc. MiB | 15.86 | 29.49 | +13.63 (+85.9%) | +13.61 (+85.7%) |
  | startup | heap MiB | 22.56 | 27.99 | +5.43 (+24.1%) | +5.44 (+24.1%) |
  | cold | ms | 87.50 | 106.06 | +18.56 (+21.2%) | +24.16 (+29.5%) |
  | cold | alloc. MiB | 24.58 | 37.76 | +13.19 (+53.7%) | +13.19 (+53.7%) |
  | cold | heap MiB | 37.04 | 53.50 | +16.46 (+44.4%) | +16.46 (+44.5%) |
  | warm | ms | 54.17 | 75.66 | +21.49 (+39.7%) | +22.37 (+42.0%) |
  | warm | alloc. MiB | 22.82 | 35.78 | +12.96 (+56.8%) | +12.71 (+55.1%) |
  | warm | heap MiB | 38.09 | 49.69 | +11.59 (+30.4%) | +14.07 (+39.5%) |

  The trial added about 13 MiB of sampled allocation per catalog, not
  13 MiB of retained memory. Peak heap includes the entire JVM. The
  first export had the largest median heap increase. Warm means a
  second independent catalog, not a cache hit. The startup control
  itself moved from 786.8 to 831.8 ms between series. Prefer the
  contemporaneous comparison, but do not assume these five pairs
  predict other installations.

  **Run-to-run variation (minimum–maximum)**

  | Version | Phase | ms | Allocated MiB | Heap peak MiB |
  |---|---|---:|---:|---:|
  | control | startup | 814.42–855.47 | 15.86–15.88 | 22.56–22.56 |
  | control | cold | 84.47–90.97 | 24.57–24.59 | 37.04–37.04 |
  | control | warm | 47.42–57.96 | 22.74–23.06 | 35.61–38.15 |
  | trial | startup | 856.10–906.62 | 29.27–29.49 | 27.99–28.12 |
  | trial | cold | 93.63–109.82 | 37.76–37.77 | 50.50–53.50 |
  | trial | warm | 63.80–97.21 | 35.77–35.85 | 49.19–52.69 |

  **Files and eligibility.** Each timed trial phase scanned the same
  128 unique `.ttc` files and all 545 member headers. The control
  opened no collections. An independent inventory of the Mac system,
  local, user, network and JDK font roots found no `.otc` files.
  FOP 2.12's finder lists `.ttc` but not `.otc`. Neither the incremental
  cost of looking for that suffix nor its file coverage was measured.
  The file extension alone does not identify the outlines:

  | Inside the 128 TTCs | Inspected | Eligible | New families |
  |---|---:|---:|---:|
  | Static TrueType | 422 | 313 | 89 |
  | Static CFF | 90 | 60 | 12 |
  | Variable TrueType | 24 | excluded | — |
  | Variable CFF2 | 9 | excluded | — |

  Of 512 static faces, 127 had no matching Java PostScript name.
  Another 12 Java-visible faces failed the embedding or metrics
  filter. Across all static faces, 13 had the restricted bit set and
  four lacked OS/2 metrics; five of those 17 were also absent from
  Java. No collection read failed. The 373 additions came from 114
  files and 112 families. Only 101 added a qualifying regular face
  to the replacement list.

  **Method and limits.** The external copy of the directory index
  associated each member name with its collection, preserving duplicate
  rejection. It cached metadata by normalized path and PostScript name
  only within each catalog. Each file was opened twice (256 opens per
  phase), never once per face:

  1. Read the member offsets and table tags with buffered random access.
     Distinguish `glyf` and `CFF ` and exclude `fvar` and `CFF2`.
  2. Run `TrueTypeCollection.processAllFontHeaders` once for all members.
     Join by index and apply the existing eligibility, regular-face and
     requested-style checks.

  Across the three phases per trial JVM, the median JFR sample weight
  under the FontBox collection header call was 39.0 MiB, versus
  2.5 MiB under the table-tag pass. These are stack-based estimates,
  not separate timings. Inventory comparisons took place outside the
  timed runs. The trial still loaded standalone hits but stopped at
  metadata for collection matches. It did not extract, validate the
  resulting standalone programs, render or embed collection faces.
  These results do not establish end-to-end export cost or fidelity.

  <details>
  <summary>Control and trial readings (bytes, not MiB)</summary>

  ```text
  version run phase ms allocated_bytes samples peak_heap_bytes
  control 1 startup 831.847 16649904 45 23652464
  control 1 cold 84.473 25769576 59 38836312
  control 1 warm 47.417 24066632 54 39944720
  control 2 startup 855.471 16649872 45 23652856
  control 2 cold 89.678 25770280 59 38836352
  control 2 warm 57.959 23840608 53 39943528
  control 3 startup 826.301 16632360 45 23656200
  control 3 cold 87.499 25768168 59 38834808
  control 3 warm 54.173 23927200 53 40003680
  control 4 startup 852.330 16632312 46 23656848
  control 4 cold 90.972 25779728 58 38835832
  control 4 warm 57.776 23870864 52 39902976
  control 5 startup 814.417 16632120 45 23656752
  control 5 cold 85.184 25781008 59 38835200
  control 5 warm 52.814 24180928 55 37344608
  trial 1 startup 865.180 30694744 85 29490016
  trial 1 cold 109.824 39600320 70 56097992
  trial 1 warm 71.678 37513352 67 51576256
  trial 2 startup 883.863 30921016 87 29354888
  trial 2 cold 109.156 39599816 70 56098424
  trial 2 warm 88.091 37508624 65 52100528
  trial 3 startup 876.553 30921512 87 29354608
  trial 3 cold 93.627 39599104 70 56098544
  trial 3 warm 63.798 37513352 67 51575816
  trial 4 startup 906.623 30879656 88 29354480
  trial 4 cold 106.056 39598712 70 56098232
  trial 4 warm 75.663 37514840 67 52113288
  trial 5 startup 856.100 30921416 86 29354400
  trial 5 cold 102.082 39598360 71 52952480
  trial 5 warm 97.206 37590920 67 55245072
  ```

  </details>

  <details>
  <summary>All additional faces by Java family and outline type</summary>

  `+` means the replacement list gained the family. `-` means a face
  qualified but the family did not join the list. Values after the
  colon are the exact PostScript names.

  **TrueType (313 faces)**

  ```text
  + Al Bayan: AlBayan AlBayan-Bold
  + Al Nile: AlNile AlNile-Bold
  + Al Tarikh: AlTarikh
  + American Typewriter: AmericanTypewriter AmericanTypewriter-Bold
      AmericanTypewriter-Condensed AmericanTypewriter-CondensedBold
      AmericanTypewriter-CondensedLight AmericanTypewriter-Light
      AmericanTypewriter-Semibold
  + Apple Color Emoji: AppleColorEmoji
  + Arial Hebrew: ArialHebrew ArialHebrew-Bold ArialHebrew-Light
  + Arial Hebrew Scholar: ArialHebrewScholar ArialHebrewScholar-Bold
      ArialHebrewScholar-Light
  + Avenir: Avenir-Black Avenir-BlackOblique Avenir-Book Avenir-BookOblique
      Avenir-Heavy Avenir-HeavyOblique Avenir-Light Avenir-LightOblique
      Avenir-Medium Avenir-MediumOblique Avenir-Oblique Avenir-Roman
  + Avenir Next: AvenirNext-Bold AvenirNext-BoldItalic AvenirNext-DemiBold
      AvenirNext-DemiBoldItalic AvenirNext-Heavy AvenirNext-HeavyItalic
      AvenirNext-Italic AvenirNext-Medium AvenirNext-MediumItalic
      AvenirNext-Regular AvenirNext-UltraLight AvenirNext-UltraLightItalic
  + Avenir Next Condensed: AvenirNextCondensed-Bold
      AvenirNextCondensed-BoldItalic AvenirNextCondensed-DemiBold
      AvenirNextCondensed-DemiBoldItalic AvenirNextCondensed-Heavy
      AvenirNextCondensed-HeavyItalic AvenirNextCondensed-Italic
      AvenirNextCondensed-Medium AvenirNextCondensed-MediumItalic
      AvenirNextCondensed-Regular AvenirNextCondensed-UltraLight
      AvenirNextCondensed-UltraLightItalic
  + Baghdad: Baghdad
  + Bangla MN: BanglaMN BanglaMN-Bold
  + Bangla Sangam MN: BanglaSangamMN BanglaSangamMN-Bold
  + Baskerville: Baskerville Baskerville-Bold Baskerville-BoldItalic
      Baskerville-Italic Baskerville-SemiBold Baskerville-SemiBoldItalic
  - Beirut: Beirut
  + Bodoni 72: BodoniSvtyTwoITCTT-Bold BodoniSvtyTwoITCTT-Book
      BodoniSvtyTwoITCTT-BookIta
  + Bodoni 72 Oldstyle: BodoniSvtyTwoOSITCTT-Bold BodoniSvtyTwoOSITCTT-Book
      BodoniSvtyTwoOSITCTT-BookIt
  + Chalkboard: Chalkboard Chalkboard-Bold
  + Chalkboard SE: ChalkboardSE-Bold ChalkboardSE-Light ChalkboardSE-Regular
  + Charter: Charter-Black Charter-BlackItalic Charter-Bold
      Charter-BoldItalic Charter-Italic Charter-Roman
  - Cochin: Cochin Cochin-Bold Cochin-BoldItalic Cochin-Italic
  + Copperplate: Copperplate Copperplate-Bold Copperplate-Light
  + Corsiva Hebrew: CorsivaHebrew CorsivaHebrew-Bold
  + Damascus: Damascus DamascusBold DamascusLight DamascusMedium
      DamascusSemiBold
  + DecoType Naskh: DecoTypeNaskh
  + Devanagari MT: DevanagariMT DevanagariMT-Bold
  + Devanagari Sangam MN: DevanagariSangamMN DevanagariSangamMN-Bold
  + Didot: Didot Didot-Bold Didot-Italic
  + Diwan Kufi: DiwanKufi
  + Euphemia UCAS: EuphemiaUCAS EuphemiaUCAS-Bold EuphemiaUCAS-Italic
  + Farah: Farah
  - Futura: Futura-Bold
  + Galvji: Galvji Galvji-Bold Galvji-BoldOblique Galvji-Oblique
  + Geeza Pro: GeezaPro GeezaPro-Bold
  - Gill Sans: GillSans-SemiBold GillSans-SemiBoldItalic GillSans-UltraBold
  + Gujarati MT: GujaratiMT GujaratiMT-Bold
  + Gujarati Sangam MN: GujaratiSangamMN GujaratiSangamMN-Bold
  + Gurmukhi MN: GurmukhiMN GurmukhiMN-Bold
  + Gurmukhi Sangam MN: GurmukhiSangamMN GurmukhiSangamMN-Bold
  + Heiti SC: STHeitiSC-Light STHeitiSC-Medium
  + Heiti TC: STHeitiTC-Light STHeitiTC-Medium
  + Helvetica: Helvetica Helvetica-Bold Helvetica-BoldOblique Helvetica-Light
      Helvetica-LightOblique Helvetica-Oblique
  + Helvetica Neue: HelveticaNeue HelveticaNeue-Bold HelveticaNeue-BoldItalic
      HelveticaNeue-CondensedBlack HelveticaNeue-CondensedBold
      HelveticaNeue-Italic HelveticaNeue-Light HelveticaNeue-LightItalic
      HelveticaNeue-Medium HelveticaNeue-MediumItalic HelveticaNeue-Thin
      HelveticaNeue-ThinItalic HelveticaNeue-UltraLight
      HelveticaNeue-UltraLightItalic
  - Hoefler Text: HoeflerText-Black HoeflerText-BlackItalic
      HoeflerText-Italic HoeflerText-Regular
  + InaiMathi: InaiMathi InaiMathi-Bold
  + Kailasa: Kailasa Kailasa-Bold
  + Kannada MN: KannadaMN KannadaMN-Bold
  + Kannada Sangam MN: KannadaSangamMN KannadaSangamMN-Bold
  + Khmer MN: KhmerMN KhmerMN-Bold
  + KufiStandardGK: KufiStandardGK
  + Lao MN: LaoMN LaoMN-Bold
  - Lucida Grande: LucidaGrande-Bold
  + Malayalam MN: MalayalamMN MalayalamMN-Bold
  + Malayalam Sangam MN: MalayalamSangamMN MalayalamSangamMN-Bold
  + Marker Felt: MarkerFelt-Thin MarkerFelt-Wide
  + Menlo: Menlo-Bold Menlo-BoldItalic Menlo-Italic Menlo-Regular
  + Mshtakan: Mshtakan MshtakanBold MshtakanBoldOblique MshtakanOblique
  + Mukta Mahee: MuktaMahee-Bold MuktaMahee-ExtraBold MuktaMahee-ExtraLight
      MuktaMahee-Light MuktaMahee-Medium MuktaMahee-Regular
      MuktaMahee-SemiBold
  + Muna: Muna MunaBlack MunaBold
  + Myanmar MN: MyanmarMN MyanmarMN-Bold
  + Myanmar Sangam MN: MyanmarSangamMN MyanmarSangamMN-Bold
  + Nadeem: Nadeem
  + New Peninim MT: NewPeninimMT NewPeninimMT-Bold NewPeninimMT-BoldInclined
      NewPeninimMT-Inclined
  - Noteworthy: Noteworthy-Bold Noteworthy-Light
  + Noto Nastaliq Urdu: NotoNastaliqUrdu NotoNastaliqUrdu-Bold
  + Noto Sans Kannada: NotoSansKannada-Black NotoSansKannada-Bold
      NotoSansKannada-ExtraBold NotoSansKannada-ExtraLight
      NotoSansKannada-Light NotoSansKannada-Medium NotoSansKannada-Regular
      NotoSansKannada-SemiBold NotoSansKannada-Thin
  + Noto Sans Myanmar: NotoSansMyanmar-Black NotoSansMyanmar-Bold
      NotoSansMyanmar-ExtraBold NotoSansMyanmar-ExtraLight
      NotoSansMyanmar-Light NotoSansMyanmar-Medium NotoSansMyanmar-Regular
      NotoSansMyanmar-SemiBold NotoSansMyanmar-Thin
  + Noto Sans Oriya: NotoSansOriya NotoSansOriya-Bold
  + Noto Serif Myanmar: NotoSerifMyanmar-Black NotoSerifMyanmar-Bold
      NotoSerifMyanmar-ExtraBold NotoSerifMyanmar-ExtraLight
      NotoSerifMyanmar-Light NotoSerifMyanmar-Medium NotoSerifMyanmar-Regular
      NotoSerifMyanmar-SemiBold NotoSerifMyanmar-Thin
  + Optima: Optima-Bold Optima-BoldItalic Optima-ExtraBlack Optima-Italic
      Optima-Regular
  + Oriya MN: OriyaMN OriyaMN-Bold
  + Oriya Sangam MN: OriyaSangamMN OriyaSangamMN-Bold
  + PT Mono: PTMono-Bold PTMono-Regular
  + PT Sans: PTSans-Bold PTSans-BoldItalic PTSans-Italic PTSans-Regular
  + PT Sans Caption: PTSans-Caption PTSans-CaptionBold
  + PT Sans Narrow: PTSans-Narrow PTSans-NarrowBold
  + PT Serif: PTSerif-Bold PTSerif-BoldItalic PTSerif-Italic PTSerif-Regular
  + PT Serif Caption: PTSerif-Caption PTSerif-CaptionItalic
  + Palatino: Palatino-Bold Palatino-BoldItalic Palatino-Italic
      Palatino-Roman
  + Papyrus: Papyrus Papyrus-Condensed
  + Phosphate: Phosphate-Inline Phosphate-Solid
  + Raanana: Raanana RaananaBold
  + Rockwell: Rockwell-Bold Rockwell-BoldItalic Rockwell-Italic
      Rockwell-Regular
  - STSong: STSong
  + Sana: Sana
  + Savoye LET: SavoyeLetPlain
  + Shree Devanagari 714: ShreeDev0714 ShreeDev0714-Bold
      ShreeDev0714-BoldItalic ShreeDev0714-Italic
  + Sinhala MN: SinhalaMN SinhalaMN-Bold
  + Sinhala Sangam MN: SinhalaSangamMN SinhalaSangamMN-Bold
  - Snell Roundhand: SnellRoundhand SnellRoundhand-Black SnellRoundhand-Bold
  + Songti SC: STSongti-SC-Bold STSongti-SC-Light STSongti-SC-Regular
  + Songti TC: STSongti-TC-Bold STSongti-TC-Light STSongti-TC-Regular
  + Sukhumvit Set: SukhumvitSet-Bold SukhumvitSet-Light SukhumvitSet-Medium
      SukhumvitSet-SemiBold SukhumvitSet-Text SukhumvitSet-Thin
  + Tamil MN: TamilMN TamilMN-Bold
  + Telugu MN: TeluguMN TeluguMN-Bold
  + Telugu Sangam MN: TeluguSangamMN TeluguSangamMN-Bold
  + Thonburi: Thonburi Thonburi-Bold Thonburi-Light
  + Waseem: Waseem WaseemLight
  ```

  **CFF (60 faces)**

  ```text
  + Apple SD Gothic Neo: AppleSDGothicNeo-Bold AppleSDGothicNeo-ExtraBold
      AppleSDGothicNeo-Heavy AppleSDGothicNeo-Light AppleSDGothicNeo-Medium
      AppleSDGothicNeo-Regular AppleSDGothicNeo-SemiBold
      AppleSDGothicNeo-Thin AppleSDGothicNeo-UltraLight
  + Grantha Sangam MN: GranthaSangamMN-Bold GranthaSangamMN-Regular
  + Hiragino Maru Gothic ProN: HiraMaruProN-W4
  - Hiragino Mincho ProN: HiraMinProN-W3 HiraMinProN-W6
  + Hiragino Sans: HiraginoSans-W0 HiraginoSans-W1 HiraginoSans-W2
      HiraginoSans-W3 HiraginoSans-W4 HiraginoSans-W5 HiraginoSans-W6
      HiraginoSans-W7 HiraginoSans-W8 HiraginoSans-W9
  - Hiragino Sans GB: HiraginoSansGB-W3 HiraginoSansGB-W6
  + ITF Devanagari: ITFDevanagari-Bold ITFDevanagari-Book ITFDevanagari-Demi
      ITFDevanagari-Light ITFDevanagari-Medium
  + ITF Devanagari Marathi: ITFDevanagariMarathi-Bold
      ITFDevanagariMarathi-Book ITFDevanagariMarathi-Demi
      ITFDevanagariMarathi-Light ITFDevanagariMarathi-Medium
  + Kohinoor Bangla: KohinoorBangla-Bold KohinoorBangla-Light
      KohinoorBangla-Medium KohinoorBangla-Regular KohinoorBangla-Semibold
  + Kohinoor Devanagari: KohinoorDevanagari-Bold KohinoorDevanagari-Light
      KohinoorDevanagari-Medium KohinoorDevanagari-Regular
      KohinoorDevanagari-Semibold
  + Kohinoor Gujarati: KohinoorGujarati-Bold KohinoorGujarati-Light
      KohinoorGujarati-Medium KohinoorGujarati-Regular
      KohinoorGujarati-Semibold
  + Kohinoor Telugu: KohinoorTelugu-Bold KohinoorTelugu-Light
      KohinoorTelugu-Medium KohinoorTelugu-Regular KohinoorTelugu-Semibold
  + SignPainter: SignPainter-HouseScript SignPainter-HouseScriptSemibold
  + Tamil Sangam MN: TamilSangamMN TamilSangamMN-Bold
  ```

  </details>

## Subtask: Simplify PDF font embedding

- **Status:** review
- **Scope:** Export standalone fonts through FOP without production
  binding or output verification. Cover binding, selectable text and
  correct embedding in integration tests, including two distinct CFF
  faces with the same internal name.
- **Motivation:** The runtime checks can reject valid OpenType faces
  and require a second pass over every PDF with embedded fonts.
- **Scenario:** Two labels use different standalone OpenType faces
  with the same internal CFF name. With shapes off, the PDF keeps
  both labels selectable in their respective faces. If writing a
  temporary font fails, the existing PDF remains untouched.
- **Constraints:** Keep discovery and extraction unchanged. Use
  deterministic test fonts, independent of the host's installed fonts.
- **Briefing:** The PDF worker receives captured SVG artwork and the
  faces used by its text runs. It configures FOP from those faces only.
  The paired PDFs in the task research used this configuration without
  Freeplane's two verification hooks.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org {
    package freeplane.plugin.svg {
      class ExportPdf {
        ~ publish(\n  destination: Path,\n  artwork: Document,\n  faces: Map<String, Face>,\n  shapes: boolean\n)\n: void
      }
      class PdfExportFonts {
        ~ PdfExportFonts(faces: Map<String, Face>, directory: Path)
        ~ configuration(): Configuration
        ~ verifyBindings(info: FontInfo): void
        ~ verifyEmbeddedFaces(pdf: Path): void
      }
      class PdfFontTranscoder {
        ~ PdfFontTranscoder(fonts: PdfExportFonts)
        + createBridgeContext(version: String): BridgeContext
      }
    }
    package apache.fop.svg {
      class PDFTranscoder
    }
  }
  ExportPdf ..> PdfExportFonts : configures fonts
  ExportPdf ..> PdfFontTranscoder : transcodes artwork
  PdfFontTranscoder --|> PDFTranscoder
  PdfFontTranscoder --> PdfExportFonts : checks bindings
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf as Export
  participant PdfExportFonts as Fonts
  participant PdfFontTranscoder as FOP
  participant Files
  Export -> Files : stage PDF and create font directory
  Export -> Fonts : configuration()
  Fonts -> Files : write each used face
  Export -> FOP : configure and transcode to staged PDF
  FOP -> Fonts : verifyBindings(fontInfo)
  FOP --> Export : finish writing
  Export -> Fonts : verifyEmbeddedFaces(staged)
  Export -> Files : clean up temporary fonts
  Export -> Files : replace destination atomically
  @enduml
  ```

  - The subclass exists only to inspect FOP's font bindings. A binding
    fails if FOP reports a different name from Java, even for the right
    file. The output check looks up a single face per name. Neither
    check establishes which program painted each text run.
  - `ExportPdfTest.Labels.assertUses` already follows a label to its
    PDF font and compares the embedded bytes with the fixture. It also
    assumes the PDF name equals Java's PostScript name. Two other
    tests intercept file writes or PDFBox reads to trigger the runtime
    checks. They do not test how FOP routes text between faces.
  - The bundled `Inter-Regular.otf` has a CFF table and separate
    OpenType family, full name and PostScript name records. These can
    identify two standalone test faces without editing the CFF table.
  - The README, build guide and project architecture decisions do not
    specify runtime PDF verification. No document list or project
    glossary was found.
- **Analysis:**
  - Keep a distinct alias for each used face because FOP assigned
    separate resources even when both faces had the same CFF name.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org {
    package freeplane.plugin.svg {
      class "<plain>**±**</plain> ExportPdf" as ExportPdf {
        ~ <plain>**±**</plain> publish(\n  destination: Path,\n  artwork: Document,\n  faces: Map<String, Face>,\n  shapes: boolean\n)\n: void
      }
      class "<plain>**±**</plain> PdfExportFonts" as PdfExportFonts {
        ~ <plain>**=**</plain> PdfExportFonts(faces: Map<String, Face>, directory: Path)
        ~ <plain>**=**</plain> configuration(): Configuration
        ~ <plain>**-**</plain> verifyBindings(info: FontInfo): void
        ~ <plain>**-**</plain> verifyEmbeddedFaces(pdf: Path): void
      }
      class "<plain>**-**</plain> PdfFontTranscoder" as PdfFontTranscoder {
        ~ <plain>**-**</plain> PdfFontTranscoder(fonts: PdfExportFonts)
        + <plain>**-**</plain> createBridgeContext(version: String): BridgeContext
      }
    }
    package apache.fop.svg {
      class "<plain>**=**</plain> PDFTranscoder" as PDFTranscoder
    }
  }
  ExportPdf ..> PdfExportFonts : configures fonts
  ExportPdf ..> PDFTranscoder : transcodes artwork
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf as Export
  participant PdfExportFonts as Fonts
  participant PDFTranscoder as FOP
  participant Files
  Export -> Files : stage PDF and create font directory
  Export -> Fonts : configuration()
  Fonts -> Files : write each used face
  Export -> FOP : configure and transcode to staged PDF
  FOP --> Export : finish writing
  Export -> Files : clean up temporary fonts
  Export -> Files : replace destination atomically
  @enduml
  ```

  - Use the same path for TrueType and CFF. Keep the existing size and
    scaling hints, disable automatic fonts and honor the shapes setting.
    Give each alias its own temporary file and normal, weight 400 font
    triplet with full embedding. Do not require FOP's name to match
    Java's, rename programs, exclude faces or force outlines because
    of an internal CFF name.
  - Publish after the output stream closes and font cleanup succeeds.
    Do not inspect FOP's bindings or read the PDF back in production.
    Preserve the existing source face, style and embedding permission
    checks when resolving fonts for capture.
  - Keep the face-specific `pdf_font_embedding_failed` error for font
    staging failures. On failure, clean up temporary files, report the
    exception on the event thread and leave the destination unchanged.
    Keep the existing dependencies and packaging.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `ExportPdfTest`
      - **+** `bindsEachAliasToItsOwnFullFont`: use the real font
        configuration with a test-only FOP transcoder that observes
        the bindings at bridge creation. Each alias must resolve to
        its own font key, exact file URI and full embedding mode.
      - **+** `keepsBothFacesSelectableWhenTheirCffNamesMatch`:
        publish alternating, distinct labels with both faces through
        `ExportPdf.publish`. Reverse first use and registration order
        independently. Check the extracted labels and each character's
        actual font resource against the expected standalone bytes.
        Require distinct resources with the same PDF name, not specific
        resource keys. No missing, substituted or swapped runs.
      - **+** `preservesDestinationWhenStagingAFontFails`: fail the
        temporary font write with an I/O error. Check that the error
        identifies the face, the previous PDF remains intact and no
        staged file or temporary font directory remains.
      - **-** `rejectsAnUnusableFopFontBinding`: remove simulated
        substitution rejection. The binding and staging cases above
        cover the intended configuration and real write failures.
      - **-** `rejectsAnUnembeddedFaceAfterFopAcceptsItsBinding`:
        remove rejection of a PDF altered during readback. The paired
        label case verifies actual output without mocking PDFBox.
      - **=** `embedsTheOriginalFaceAndKeepsTextSelectable`: retain
        the regular, italic and no-subsetting font checks, including
        their expected names, full programs and rendered ink.
      - **=** `outlinesAllTextWhenShapesAreEnabled`: keep shapes
        independent of font embedding.
      - **=** `keepsTheViewAndDestinationWhenPdfExportFails`: preserve
        the view and destination on capture, output or move failure.

  For both alias and label cases, use the bundled Inter Regular and
  a temporary copy with distinct, equal-length family, full name and
  PostScript name records. Update the name table checksum and font
  checksum adjustment. Keep the CFF table identical. Check the fixture
  preconditions: different Java PostScript names, different standalone
  bytes and one internal CFF name. Load from byte streams; never register
  fonts globally. Keep fixture preparation separate from assertions.
  Reuse `Labels` for per-run byte checks without imposing the existing
  same-name assertion on this pair.

## Subtask: Embed individual faces from font collections

- **Status:** review
- **Scope:** Discover and embed eligible static TrueType and CFF faces
  from both `.ttc` and `.otc` files in SVG, Dynamic SVG and PDF. Include
  qualifying families in the replacement list. Cover both suffixes,
  discovery modes, replacement and the exported programs in tests.
- **Motivation:** A map using a face such as Helvetica or Menlo should
  retain its text without requiring the recipient to install the font
  or embedding every other face in the collection.
- **Scenario:** The regular and italic faces in a collection are
  available to Java. The replacement list offers the family once.
  An export using italic alone embeds only italic. If another label
  uses regular, both labels retain their own faces. A restricted face
  still uses the configured replacement or outlines.
- **Constraints:** Include `.otc` in directory searches despite FOP's
  filename filter. Extract only requested members. Share font writing
  with SVG subsetting without making extraction depend on subsetting.
- **Briefing:** The preference worker lists replacement families without
  loading fonts. For export, the catalog resolves an original or
  replacement face before layout. The exporters consume its standalone
  bytes and use one alias per face. The task research records the macOS
  extraction and paired PDF experiments.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportFonts {
      ~ findOriginal(requested: Font): Face
      ~ findReplacement(family: String, style: int): Face
      ~ replacementFamilies(): List<String>
    }
    class "SvgExportFonts.FontMetadata" as Metadata {
      ~ path: Path
      ~ postScriptName: String
      ~ family: String
      ~ weight: int
      ~ italic: boolean
      ~ openType: boolean
      ~ eligible: boolean
    }
    class DirectoryFontFileLocator {
      ~ DirectoryFontFileLocator(\n  files: Supplier<Collection<URI>>,\n  postScriptName: Function<Path, String>\n)
      {static} ~ installedFiles(): Collection<URI>
      {static} ~ addDirectories(\n  files: List<URI>,\n  os: String,\n  runtime: String,\n  home: String,\n  env: Function<String, String>\n)\n: void
      + locate(font: Font): Optional<Path>
    }
    class SvgTrueTypeSubset {
      {static} ~ smallerFont(original: byte[], characters: BitSet): byte[]
    }
    class JavaFontFileLocator {
      + locate(font: Font): Optional<Path>
    }
  }
  SvgExportFonts --> Metadata : at most one per path
  SvgExportFonts --> DirectoryFontFileLocator : lazy name index
  SvgExportFonts --> JavaFontFileLocator : direct path
  @enduml
  ```

  - The directory index treats repeated names as ambiguous. Two
    different members of one collection need separate identities even
    when the Java locator gives them the same path.
  - FOP 2.12's file walker calls a static filter that excludes `.otc`.
    Its platform directory finders are available separately. Freeplane
    adds JDK, Windows and Linux user directories and classpath resources.

  ```plantuml
  @startuml
  participant SvgExportText as Text
  participant SvgExportFonts as Catalog
  participant DirectoryFontFileLocator as Directory
  participant FontFileFinder as Finder
  participant Files
  participant SvgTrueTypeSubset as Subset
  Text -> Catalog : findOriginal(requested)
  opt Directory lookup needed for the first time
    Catalog -> Directory : locate(font)
    Directory -> Finder : find system and additional font files
    loop Each distinct file
      Directory -> Catalog : request one PostScript name
      alt Collection suffix
        Catalog --> Directory : no name
      else Standalone
        Catalog --> Directory : name from header if available
      end
    end
  end
  opt Eligible standalone face
    Catalog -> Files : readAllBytes(path)
    Catalog --> Text : validated face
    opt Dynamic SVG with tracked TrueType text
      Text -> Subset : smallerFont(bytes, characters)
    end
  end
  @enduml
  ```

  - The discovery trial used two file opens per collection, not per
    member. FontBox 3.0.8 allows 1–1,024 members. Its header callback
    has no member index, and the headers alone do not rule out variable
    outlines. A failed traversal can leave an incomplete callback list.
  - Dynamic SVG can subset a TrueType face after capture. Its writer
    assumes TrueType and its subsetter limits the tables it accepts.
    Neither limitation applies to full standalone CFF extraction.
  - `SvgExportFontsTest` requires collections to stay unopened.
    Its other cases cover standalone byte loading, mode selection,
    ambiguity and file changes. The SVG and PDF test catalogs normally
    create Java fonts from single files, not selected members.
  - The README, build guide and project architecture decisions contain
    no further collection rules. No project glossary or document list
    was found. The task Discover user fonts and embed map text in PDF
    distinguishes a lookup miss from a rejected face and requires at
    most one directory pass.
- **Analysis:**
  - Keep FOP's platform directory finders and enumerate font files once
    because a second scan just for `.otc` would repeat directory work.
  - Match the header callback order to the table directories so that
    unsupported members do not shift the index of a later valid face.
  - Share only the standalone writer because extraction must preserve
    every glyph even when subsetting is forbidden.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as SvgExportFonts {
      ~ <plain>**=**</plain> findOriginal(requested: Font): Face
      ~ <plain>**=**</plain> findReplacement(family: String, style: int): Face
      ~ <plain>**=**</plain> replacementFamilies(): List<String>
    }
    class "<plain>**±**</plain> SvgExportFonts.FontMetadata" as Metadata {
      ~ <plain>**=**</plain> path: Path
      ~ <plain>**+**</plain> memberIndex: OptionalInt
      ~ <plain>**=**</plain> postScriptName: String
      ~ <plain>**=**</plain> family: String
      ~ <plain>**=**</plain> weight: int
      ~ <plain>**=**</plain> italic: boolean
      ~ <plain>**=**</plain> openType: boolean
      ~ <plain>**±**</plain> eligible: boolean
    }
    class "<plain>**±**</plain> DirectoryFontFileLocator" as DirectoryFontFileLocator {
      ~ <plain>**±**</plain> DirectoryFontFileLocator(\n  files: Supplier<Collection<URI>>,\n  postScriptNames: Function<Path, List<String>>\n)
      {static} ~ <plain>**±**</plain> installedFiles(): Collection<URI>
      {static} ~ <plain>**=**</plain> addDirectories(\n  files: List<URI>,\n  os: String,\n  runtime: String,\n  home: String,\n  env: Function<String, String>\n)\n: void
      + <plain>**=**</plain> locate(font: Font): Optional<Path>
    }
    class "<plain>**=**</plain> JavaFontFileLocator" as JavaFontFileLocator {
      + <plain>**=**</plain> locate(font: Font): Optional<Path>
    }
  }
  SvgExportFonts --> Metadata : per member or standalone face
  SvgExportFonts --> DirectoryFontFileLocator : lazy name index
  SvgExportFonts --> JavaFontFileLocator : direct path
  @enduml
  ```

  **Lookup.** Keep one lazy index per catalog. Use FOP's
  `WindowsFontDirFinder`, `MacFontDirFinder` or `UnixFontDirFinder`
  for the same platform roots. Replace the `FontFileFinder` traversal
  in Freeplane's locator with one recursive walk for system and added
  roots. Retain classpath resources, the existing JDK and user paths,
  and their access checks. Match `.ttf`, `.otf`, `.ttc` and `.otc`
  case-insensitively. Skip dot-prefixed subdirectories, break link
  cycles, isolate unreadable entries and deduplicate normalized paths.
  Do not enable FOP font auto-detection.

  - Cache compact metadata, including negative results, by normalized
    path. A standalone face has no member index; a collection index is
    zero-based. Retain the expected OpenType PostScript name, not the
    internal CFF name. Discard parser state after inspection.
  - Index every identified name, including repeats. Two occurrences
    within a file or across distinct directory candidates make that
    name ambiguous, not the other names. Never pick the first match
    or resolve ambiguity by filtering out a restricted copy.
  - `DIRECTORY` skips Java path lookup. `JAVA` never scans directories.
    `AUTO` tries Java first. No path or a readable font with other
    names only is a miss. An exact Java path needs a unique match
    within that file, not across the directory. Keep that result even
    if another request later builds the index. Do not retry an invalid
    file, ambiguous match, rejected face or failed load via another path.
  - Retain Java visibility, logical-font exclusions, style matching,
    valid weight (1–1,000) and embedding rights. A regular replacement
    must be upright at weight 400. List families once in sorted order
    from metadata only. Retain the existing replacement style choice,
    regular fallback and outline rules.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as SvgExportFonts
    class "<plain>**+**</plain> FontCollection" as FontCollection {
      {static} ~ <plain>**+**</plain> inspect(path: Path): List<Member>
      {static} ~ <plain>**+**</plain> extract(path: Path, memberIndex: int): byte[]
    }
    class "<plain>**+**</plain> FontCollection.Member" as Member {
      ~ <plain>**+**</plain> index: int
      ~ <plain>**+**</plain> headers: FontHeaders
      ~ <plain>**+**</plain> hasCffOutlines: boolean
      ~ <plain>**+**</plain> isSupported: boolean
    }
    class "<plain>**+**</plain> CollectionFontCompatibility" as Compatibility {
      {static} ~ <plain>**+**</plain> completeRecords(tables: Map<String, ByteBuffer>): void
    }
    class "<plain>**±**</plain> SvgTrueTypeSubset" as Subset {
      {static} ~ <plain>**±**</plain> smallerFont(original: byte[], characters: BitSet): byte[]
    }
    class "<plain>**+**</plain> OpenTypeFontWriter" as Writer {
      {static} ~ <plain>**+**</plain> write(\n  signature: int,\n  tables: Map<String, ByteBuffer>\n)\n: byte[]
    }
  }
  SvgExportFonts ..> FontCollection : inspects and loads
  FontCollection ..> Member : reports headers in file order
  FontCollection ..> Compatibility : completes missing records
  FontCollection ..> Writer : all glyphs
  Subset ..> Writer : reduced TrueType tables
  @enduml
  ```

  ```plantuml
  @startuml
  participant SvgExportFonts as Catalog
  participant FontCollection as Collection
  participant TrueTypeCollection as FontBox
  participant CollectionFontCompatibility as Records
  participant OpenTypeFontWriter as Writer
  opt First inspection of this collection in the catalog
    Catalog -> Collection : inspect(path)
    Collection -> Collection : classify member table directories
    Collection -> FontBox : processAllFontHeaders(file, processor)
    FontBox --> Collection : headers in member order
    Collection --> Catalog : members for metadata and name lookup
  end
  opt First load of a selected collection face
    Catalog -> Collection : extract(path, memberIndex)
    Collection -> Collection : reread selected directory and referenced tables
    Collection -> Records : completeRecords(tables)
    Collection -> Writer : write(signature, tables)
    Writer --> Collection : standalone bytes
    Collection --> Catalog : standalone bytes
    Catalog -> Catalog : validate as standalone and cache result
  end
  @enduml
  ```

  **Collection reads.** Use PDFBox IO buffered random access for the
  directory pass and FontBox once for all headers. Never read a whole
  collection into a byte array or retain an open file in the catalog.
  Treat both suffixes identically. Require `ttcf` version 1 or 2,
  a count within FontBox's limit and a complete offset array. Check
  unsigned offsets, sizes, counts and sums against file and output
  bounds before seeking or allocating. Reject duplicate table tags,
  truncated directories and out-of-range references.

  - Pair every callback with its original index. An ineligible member
    does not disqualify other unambiguous faces.
    Require `0x00010000` with `glyf` and `loca`, or `OTTO` with `CFF `.
    Reject conflicting outlines, `fvar`, CFF2 and unsupported signatures.
    Keep standalone format handling unchanged.
  - Derive metadata only from matching headers. Do not select by
    family or index alone. Treat an absent header name, a header error
    or absent OS/2 metrics as ineligible. Only a complete header pass
    with one result per member can populate the cache.
  - On demand, check the collection and selected member again. Copy
    only that directory's tables using file-relative offsets, including
    shared tables. Omit the invalidated `DSIG`. Preserve the glyph IDs,
    layout tables, metrics and embedding flags. Do not apply the SVG
    subsetter's table allowlist or remove unused glyphs here.

  **Compatibility records.** Modify only extracted copies. Preserve
  existing records and mappings; never guess names or glyphs.

  - For a format 0 `name` table lacking Windows English PostScript
    name ID 6, copy the unambiguous Mac Roman ID 6 (1, 0, 0) as a
    Windows (3, 1, 0x0409) UTF-16BE record. Require a valid PostScript
    name. Do not replace a conflicting name or use a display name.
  - If neither Microsoft Unicode `cmap` record exists, reference an
    existing compatible Unicode subtable. Prefer format 12 (0, 4)
    as (3, 10), otherwise format 4 (0, 1 or 3) as (3, 1). Do not
    duplicate mapping data. Keep records sorted and update offsets
    and counts. Reject invalid bounds or overflow.

  **Writing and export.** Move the existing table writer and checksum
  calculation out of the subsetter. Write the selected signature,
  sorted directory, search fields, aligned offsets and zero padding.
  Compute table checksums with `head.checkSumAdjustment` zero, then
  set the whole-font adjustment. Leave the input buffers unchanged.

  - Feed the result through the existing standalone validation path.
    Recheck signature, FontBox and Java PostScript names, weight,
    posture and OS/2 rights. Reject restricted and bitmap-only faces.
    Cache success or failure for this catalog only. On failure, return
    no face, not another member or the original collection bytes.
  - Keep the existing exporter contracts. Static SVG and PDF embed
    full selected faces. Dynamic SVG may subset TrueType only where
    already permitted and otherwise uses the full face. Keep CFF
    intact and honor the no-subsetting bit. Use distinct aliases even
    for shared CFF names. Do not embed unused faces. Preserve shapes
    and installed-font modes, saved preferences and PDF publication.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SvgExportFontsTest`
      - **-** `doesNotOpenCollectionFilesDuringDiscovery`: replace the
        prohibition on opening collections with the metadata-only and
        malformed input cases below.
      - **+** `listsCollectionFamiliesWithoutExtractingFaces`: request
        the list twice with duplicate paths, multiple members and a
        Java-invisible face. Require one metadata inspection per path,
        no extraction or whole-file read, and only sorted, distinct
        families with eligible regular faces.
      - **+** `loadsOnlyTheRequestedMemberOnce`: request a non-first
        member at two sizes and as a replacement. Reuse the same face;
        do not extract its unused siblings or read the entire file.
      - **+** `resolvesCollectionMembersInEachDiscoveryMode`: for both
        suffixes, check direct Java hits, no path, other names only and
        the directory-only route. Verify one lazy fallback index in
        AUTO, no scan in JAVA and no Java probe in DIRECTORY. A later
        directory conflict must not invalidate an exact Java hit.
      - **+** `rejectsAmbiguousMemberNames`: duplicate PostScript names
        within a collection and across a collection and another file
        cannot win by order or eligibility. Unique siblings still work.
      - **+** `neverBypassesCollectionEmbeddingRestrictions`: restricted,
        bitmap-only, missing metrics, invalid weight and synthetic style
        remain ineligible. An AUTO direct rejection cannot select an
        unrestricted duplicate through the directory.
      - **+** `rechecksTheSelectedMemberBeforeEmbedding`: change the
        index contents, format, identity, style or rights after listing.
        Reject the changed face, cache failure locally and allow a fresh
        catalog to load the restored file.
      - **+** `selectsTheMatchingCollectionStyleOrRegular`: use regular
        and italic members for their respective styles. An unavailable
        style falls back to regular, not another member by file order.
      - **+** `findsBothCollectionSuffixesInFontDirectories`: exercise
        mixed-case suffixes, nested and dot-prefixed directories and
        unrelated files in temporary JDK and user roots.
      - **=** `discoversFacesInTheCurrentUsersFontDirectory`: retain
        the Windows and Linux paths and limits on where to search.
      - **=** `keepsSystemFontsWhenUserFontsAreInaccessible`: retain
        system results and normalized path deduplication.
      - **=** `readsFullBytesOnlyForTheRequestedFace`: keep standalone
        loading lazy even after listing families.
    - **+** `FontCollectionTest`
      - **+** `preservesMemberIndicesAcrossUnsupportedFaces`: include
        static TrueType and CFF with variable and CFF2 siblings. Reject
        unsupported outlines without shifting the later valid members.
      - **+** `extractsOnlyTheSelectedMembersTables`: check versions
        1 and 2, both signatures, a nonzero index, shared offsets and
        an unused sibling-only table. Check table contents, no `DSIG`,
        padding, search fields, offsets and checksums independently.
        Compare names, rights, glyph IDs, outlines and advances with
        the source fixture. The input file stays unchanged.
      - **+** `rejectsMalformedCollectionsWithoutPartialResults`:
        cover bad magic or version, zero or excessive counts, truncated
        offsets, duplicate tags and invalid table ranges. No partial
        catalog or program escapes; unrelated files remain available.
      - **+** `preservesTheMacPostScriptNameInJava`: with only Mac
        ID 6, require the original exact name after Java and FontBox
        reload. Never invent a missing name or override a conflict.
      - **+** `sharesUnicodeMappingsWithFop`: exercise Unicode formats
        4 and 12, preference for 12 and existing Microsoft records.
        Verify the shared subtable range and unchanged glyph mappings.
      - **+** `rejectsInvalidCompatibilityRecords`: truncated strings,
        invalid mapping offsets or overflowing record fields must not
        yield an embeddable program.
    - **=** `SvgTrueTypeSubsetTest`
      - **=** `removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics`:
        check the shared writer on both location formats.
      - **=** `keepsTheFullFontWhenSubsettingIsForbidden`: preserve
        the entire program when subsetting is not permitted.
    - **±** `SvgExportFontLayoutTest`
      - **+** `embedsSelectedCollectionFacesInBothSvgFormats`: export
        a map using collection TrueType and CFF text. Decode the CSS
        and HTML manifest; check used aliases, format, full programs
        when subsetting is forbidden, unchanged layout and no unused
        member or collection. Verify a replacement from the collection.
      - **+** `subsetsAnExtractedTrueTypeFaceOnlyInDynamicSvg`: compare
        the full SVG program with the smaller HTML program, retained
        glyph IDs and rendered text metrics for a supported label.
      - **=** `exportsOriginalTextAsShapesWithoutDiscoveringFonts`:
        bypass lookup for shapes.
      - **=** `keepsExistingExportsWhenFontEmbeddingIsDisabled`:
        keep the installed-font behavior.
    - **±** `ExportPdfTest`
      - **+** `embedsOnlyTheCollectionMembersUsedByTheMap`: use
        TrueType with missing Windows records and CFF in one PDF.
        Assert selectable labels and each run's exact full standalone
        program, with no sibling or collection embedded.
      - **+** `keepsCollectionFacesWithSharedCffNamesDistinct`: use
        two different OpenType faces sharing the same CFF table.
        Check per-label resource selection and exact bytes.
      - **=** `loadsOnlyTheFacesNeededByTheMap`: retain the one
        directory pass and no FOP search during publication.
      - **=** `outlinesAllTextWhenShapesAreEnabled`: keep the override.

  Build temporary collections from the repository's Gentium and Inter
  fixtures, including a renamed Inter face for shared tables. Construct
  the test directories independently of the production writer. Keep
  expected standalone programs independent of the extraction under test;
  compare table contents where valid directory layouts can differ.
  Supply the corresponding Java faces from byte streams and inject
  paths rather than registering fonts or depending on host fonts. Use
  the existing map and PDF label helpers. Keep binary edge cases out
  of map tests. No new JVM, timing threshold or system-font dependency.

## Subtask: Preserve physical font faces selected by Java

- **Status:** in-progress
- **Scope:** Preserve the physical face Java selects when a plain
  request resolves to a heavier face or reloading a standalone font
  changes its reported PostScript name. Support synthetic bold,
  synthetic italic and their combination in SVG, Dynamic SVG and PDF
  for original and replacement faces, standalone or from a collection.
  Keep Java's shaped outlines when positioning synthetic styles as
  selectable text would break shaping. Cover face selection,
  layout and exported text with regression tests. Keep Bradley Hand
  labels selectable even with Arial configured as the replacement.
  Verify the embedded face for plain and bold in PDF and check the
  reported map, `18. Enfermedades diarreicas agudas.mm`, on macOS.
- **Motivation:** Java selects `Bradley Hand Bold.ttf` for both styles.
  Freeplane rejects the regular request because the face has weight
  700. For bold, FontBox and the installed Java font report
  `BradleyHandITCTT-Bold`, but Java reports `Bradley Hand Bold` when
  reloading the same bytes. The PDF therefore uses Arial and Arial
  Bold even though the original face permits embedding. Conversely,
  when Java adds a style to a regular face, embedding that face alone
  loses the emphasis the reader sees in the map.
- **Scenario:** A map uses plain and bold Bradley Hand. Java displays
  both with the same bold physical face. Both labels keep that face
  without further thickening. In another label Java uses the same
  regular face for four words: plain, synthetic bold, synthetic
  italic and both. The exported words stay selectable, keep their
  emphasis and start at the positions used in the map. A replacement
  with only a regular face keeps the same distinctions. Where a
  letter and its accent must stay together, the reader sees the
  shaped word even if it cannot be selected.
- **Glossary:**
  - **Synthetic bold:** extra thickness drawn on a physical face.
    - Do not add it when the face is already bold.
  - **Synthetic italic:** a slant applied to a physical face.
    - It can accompany synthetic bold. It is not a designed italic face.

  ```mermaid
  flowchart LR
    bold["Synthetic bold"] ---|can combine with| italic["Synthetic italic"]
  ```

- **Constraints:** Do not special-case a font name. Preserve identity
  and embedding-rights checks. Prefer the selected physical face.
  Add only a missing style, never a second stroke or slant. Retain
  replacement and outline fallback for ineligible faces, installed
  font mode and the shapes override. Keep automated tests independent
  of installed fonts and the user's map.
  - Keep synthetic styles and character positions on the captured
    text runs. Plain and synthetic runs using the same physical face
    share one alias and one embedding permission. Keep the PDF alias
    at normal style and weight 400. Do not request FOP style simulation
    or select an embedding mode to implement a style.
  - Preserve the no-subsetting bit through standalone name correction
    and collection extraction. Derive permissions from the validated
    bytes, not discovery metadata, the requested style or a replaced face.
  - Do not enable or disable character tracking, change either SVG
    encoder or replace the static SVG task's payload tests. Synthesis
    must work with complete faces and with permitted subsets.
- **Briefing:** The three exporters in `freeplane_plugin_svg` share
  `SvgExportText` during layout and Batik capture. The font measured
  by Swing determines wrapping. The captured SVG determines what
  the reader sees. Dynamic SVG stores artwork per node and fonts in
  the HTML manifest. PDF passes the artwork and complete faces to FOP.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportFonts {
      ~ findOriginal(Font): Face
      ~ findReplacement(String, int): Face
    }
    class "SvgExportFonts.Face" as Face {
      ~ javaFont: Font
      ~ weight: int
      ~ style: String
      ~ bytes: byte[]
      ~ allowsSubsetting: boolean
      ~ derive(Font): Font
    }
    class FontCollection {
      {static} ~ extract(Path, int): byte[]
    }
    class CollectionFontCompatibility {
      {static} ~ completeRecords(Map<String, ByteBuffer>): void
    }
    class OpenTypeFontWriter {
      {static} ~ write(int, Map<String, ByteBuffer>): byte[]
    }
    SvgExportFonts --> Face : loads and caches
    SvgExportFonts --> FontCollection : reads selected member
    FontCollection --> CollectionFontCompatibility : completes name and cmap
    FontCollection --> OpenTypeFontWriter : rebuilds tables
  }
  @enduml
  ```

  At `471cd75fbc`, only collections use the compatibility code.
  It adds a Windows English PostScript name from a valid Mac Roman
  name and can supply missing Windows character mappings. Standalone
  files go directly to FontBox and Java. FontBox exposes the parsed
  tables and their bytes. FOP now subsets each permitted physical
  face independently. The earlier measurements below predate that
  change.

  ```plantuml
  @startuml
  participant SvgExportText as Text
  participant SvgExportFonts as Catalog
  participant "java.awt.Font" as Font
  Text -> Catalog : findOriginal(requested)
  alt Plain request, upright face with weight at least 600
    Catalog --> Text : no face, before loading
  else Style matches and source checks pass
    Catalog -> Font : createFont from standalone bytes
    Font --> Catalog : reloaded font
    alt PostScript name differs
      Catalog --> Text : no face, after loading
    else Same PostScript name
      Catalog --> Text : original face
    end
  end
  @enduml
  ```

  **Family requests.** At `1ea155889d` on macOS 26.7.5, Java 21.0.13,
  run `SvgExportFonts.discover()` in AUTO mode. For each non-logical
  family from `GraphicsEnvironment.getAvailableFontFamilyNames()`, call
  `findOriginal` with a 12-point plain, bold, italic and bold italic
  font. Of 1,264 requests across 316 families, 384 matched an eligible
  candidate. The two rejection paths affected 18 requests across 17
  families. Bradley Hand was the only family affected by both.

  - Plain requests selected heavy faces in Arial Black (900), Beirut,
    Bradley Hand, DIN Alternate and DIN Condensed (700). Beirut came
    from a collection; the other four were standalone.
  - Twelve plain requests and one bold request (Bradley Hand) passed
    style matching but failed the PostScript name check.
  - In the opposite direction, 80 bold and three bold italic requests
    matched posture but selected a face below weight 600. These are
    separate from the five plain requests. The check measures style
    mismatches, not whether Java actually thickened the glyphs.

  **Independent face check.** Load each eligible PostScript name once
  regardless of which styles selected it. Of 459 faces, 441 loaded
  successfully. All 373 collection faces passed. Of 86 standalone
  faces, 18 in 14 families failed only the Java PostScript name check.
  Five of those 18 did not reach that check in the family requests:
  four other Apple Braille faces and Hoefler Text Ornaments. These
  counts measure font resolution, not PDF rendering.

  **Italic requests on macOS.** In the same inventory, 526 italic
  or bold italic requests returned PostScript names ending in
  `-Derived`. None of those names appeared in the catalog's Java
  inventory. For each request, clear only the italic bit using
  `Font.deriveFont`, then restore it. All 526 returned to the
  requested PostScript name within the same family. For both italic
  styles of Bradley Hand the result was
  `BradleyHandITCTT-BoldItalic-Derived` → `BradleyHandITCTT-Bold` →
  `BradleyHandITCTT-BoldItalic-Derived`.

  The intermediate face was upright and metadata-eligible for 270
  requests across 140 families. The other 256 failed that check.
  The round trip verifies Java's selection, not the underlying bytes,
  embedding permissions or visual equivalence.

  **Where the style is lost.**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportText {
      ~ resolve(Font): Font
      ~ face(Font): Face
      ~ canExportAsText(Font, String): boolean
      ~ embeddedFamily(Font): String
      ~ recordSelectableText(Face, Element): void
    }
    class "SvgExportFonts.Face" as Face {
      ~ derive(Font): Font
    }
    class "ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + drawString(String, float, float): void
      + drawString(AttributedCharacterIterator, float, float): void
    }
    Graphics --> SvgExportText : checks runs and assigns aliases
    SvgExportText --> Face : associates layout font by identity
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant SvgExportText as Text
  participant SvgExportFonts as Catalog
  participant "SvgExportFonts.Face" as Face
  participant "ExportVectorGraphic.SVGExportGraphics2D" as Graphics
  Text -> Catalog : findOriginal(requested)
  opt No matching original and replacement configured
    Text -> Catalog : findReplacement(family, style)
  end
  opt Face selected
    Text -> Face : derive(requested)
    Face --> Text : layout font without requested weight or posture
    Text -> Text : associate layout font identity with face
    Graphics -> Text : face(font), embeddedFamily(font)
    Graphics -> Graphics : applyEmbeddedFace to text and spans
  end
  @enduml
  ```

  `SvgExportText` caches aliases per face. A regular word and a
  synthetically styled word can share that face, so the alias alone
  cannot identify the style of a run. `ExportVectorGraphic` already
  uses a whole-line `TextLayout` to position separate runs when some
  text needs outlines. Fully selectable lines normally use a single
  text element with spans.

  `SvgExportFontsTest` currently expects synthetic bold to fail in
  `rejectsUnembeddableFaces`, `appliesEmbeddingRestrictionsInEveryMode`
  and `neverBypassesCollectionEmbeddingRestrictions`. The same tests
  also guard genuine embedding restrictions. In contrast,
  `usesMatchingReplacementFaceOrRegular` checks the regular fallback
  when the configured replacement lacks the requested style.
  `ExportPdfTest.outlinesIneligibleFontsWhenNoReplacementIsSelected`
  currently expects both a logical font and synthetic bold on Gentium
  to be outlines. Only the latter expectation changes for synthesis.

  `ExportVectorGraphicTest` compares captured outlines with Java's
  layout. `SvgExportFontLayoutTest` exercises both SVG exporters,
  including wrapped HTML. `DynamicSvgBrowserTest` opens local exports
  and checks font loading, selection and geometry. `ExportPdfTest`
  now checks full and subset programs by label. Its positioned text
  test supplies finished SVG without exercising selection or capture.

  `SvgExportText.recordSelectableText` reads only direct text nodes
  when tracking is enabled. Batik may put text inside a `tspan`.
  The existing per-face character sets accumulate across runs.
  At `471cd75fbc`, Dynamic SVG enables tracking and static SVG does
  not. Neither recorder nor encoder needs to know how a run acquired
  its emphasis.

  **Synthetic bold and oblique: export experiment.** Both effects
  survived static SVG, Dynamic SVG and PDF as selectable text. A stroke
  alone did not reproduce Java's bold spacing. This was an isolated
  experiment at `1ea155889d`, not a change to the style rejection rule.

  - Use the repository fixtures `gentium-subset.ttf` (TrueType) and
    `Inter-Regular.otf` (CFF), one regular face per document. Load
    each from bytes. For the Java reference, derive plain, bold,
    italic and bold italic from that face, with fractional metrics
    and antialiasing. Draw `l alpha beta 18` at size 40, all four
    styles side by side at sizes 40 and 16, and the mixed line
    `alpha beta help 18` at size 32, one style per word.
  - Capture the regular face via `ExportVectorGraphic.createSVGGraphics2D`.
    In the temporary probe only, style separate SVG `text` elements
    before publishing. For bold, stroke with the fill color, round
    joins and width `fontSize / 35`. For oblique, apply
    `matrix(1 0 -s 1 s*y 0)`, where `y` is the run's baseline.
    Apply both for bold italic. Keep the original font alias.
  - Write static SVG with `SvgExportText.addToSvg`, a one-node HTML
    document with `addToManifest` and `DynamicSvgDocument.write`, and
    PDF with `ExportPdf.publish` (FOP 2.12, shapes off). No FOP style
    simulation or browser font synthesis was enabled. Each pass
    produced six outputs. Check both SVG formats in Chromium 159 via
    Playwright and render the PDFs with Poppler at 144 dpi.

  **Spacing and slant.** In the first pass, position only the start
  of each run and use `s = 0.2`. At size 40, Java's bold advance grew
  from 236.54 to 251.54 for Gentium and 274.32 to 289.32 for Inter.
  Neither SVG format increased the advance. In the second pass, put
  the Java `TextLayout` leading caret positions plus the run origin
  in the SVG `x` list for styled runs. Use `s = 0.2125` to match the
  Java reference's slant. These values describe this sample only.

  Rightmost painted edge of the size-40 bold line starting at x = 24,
  in artwork units (over 25% black, normalized for raster scale):

  | Face | Java | Both SVGs, first → second | PDF, first → second |
  |---|---:|---:|---:|
  | Gentium Basic | 274 | 259 → 273 | 259 → 273 |
  | Inter Regular | 311 | 297 → 310 | 296.5 → 310.5 |

  - In both SVG formats, the styled size-40 character origins matched
    the supplied positions within 0.001 units. The initial `l` leaned
    about 2.4 units over 12 vertical units in the first pass and
    2.55–2.57 in the second, compared with 2.55 in Java. Bold was
    visible but not identical across renderers: summed darkness rose
    by 14–17% in Chromium, 38–48% in Poppler and 39–51% in Java,
    relative to each renderer's own plain line in the second pass.
  - Both browser formats loaded the embedded face and allowed DOM
    selection of all 16 runs per output. Dynamic SVG reduced Gentium
    from 19,232 to 16,308 bytes and kept all 258,992 Inter bytes.
    Each PDF embedded exactly one font matching the original bytes.
    FOP emitted fill-and-stroke text (`2 Tr`) and shear transforms.
    PDFBox and Poppler extracted all labels, including the mixed line.
  - Explicit positions preserved the visible spacing, not the
    browser's reported total text advance. The experiment used simple
    left-to-right Latin runs, not a full map, wrapped HTML, ligatures,
    combining marks or bidirectional text. It does not establish that
    per-character positioning is safe for shaped text or that a shear
    reproduces a designed italic face.

  `README.md` points to external user documentation. No project
  glossary, living document list or architecture decision covering
  font synthesis was found.
- **Analysis:**
  - Keep the physical face even when Java selects a heavy face for a
    plain request because a difference in weight does not by itself
    mean the displayed glyphs are synthetic.
  - Apply synthetic bold and italic to SVG text because the same
    artwork can preserve emphasis and selectability in all three
    formats without a second implementation in FOP.
  - Preserve Java's layout positions because a stroke thickens the
    visible glyphs without increasing their advances.
  - Recognize synthetic italic by reversing and restoring Java's
    requested style because a name suffix does not prove which
    physical face Java used.
  - Prefer a matching replacement face and synthesize missing styles
    so that replacing a font does not discard emphasis.
  - Position simple text explicitly. Keep Java's shaped outlines
    when that positioning is unsafe because preserving the visible
    text takes precedence over selection in those cases.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      ~ <plain>**±**</plain> findOriginal(Font): Face
      ~ <plain>**±**</plain> findReplacement(String, int): Face
    }
    class "<plain>**±**</plain> SvgExportFonts.Face" as Face {
      ~ <plain>**=**</plain> javaFont: Font
      ~ <plain>**=**</plain> weight: int
      ~ <plain>**=**</plain> style: String
      ~ <plain>**=**</plain> bytes: byte[]
      ~ <plain>**=**</plain> allowsSubsetting: boolean
      ~ <plain>**+**</plain> syntheticStyle(Font): int
      ~ <plain>**±**</plain> derive(Font): Font
    }
    class "<plain>**±**</plain> FontCollection" as Collection {
      {static} ~ <plain>**±**</plain> extract(Path, int): byte[]
    }
    class "<plain>**-**</plain> CollectionFontCompatibility" as Old {
      {static} ~ <plain>**-**</plain> completeRecords(Map<String, ByteBuffer>): void
    }
    class "<plain>**+**</plain> OpenTypeFontCompatibility" as Compatibility {
      {static} ~ <plain>**+**</plain> completeRecords(Map<String, ByteBuffer>): void
      {static} ~ <plain>**+**</plain> correctStandaloneName(TrueTypeFont, int): byte[]
    }
    class "<plain>**=**</plain> OpenTypeFontWriter" as Writer {
      {static} ~ <plain>**=**</plain> write(int, Map<String, ByteBuffer>): byte[]
    }
    Fonts --> Face : validates final bytes
    Fonts --> Collection : extracts one member
    Fonts --> Compatibility : standalone name mismatch
    Collection --> Compatibility : completes member records
    Collection --> Writer : extracted face
    Compatibility --> Writer : corrected standalone face
  }
  @enduml
  ```

  - **Standalone names.** Reuse the collection compatibility code under
    its new name. Only attempt correction when the selected standalone
    bytes pass the signature, FontBox identity, style and rights checks
    but Java reports a different PostScript name. Keep matching files
    byte-for-byte unchanged. Never modify an installed file.
  - From the already parsed static face, add only a missing Windows
    English name ID 6 (3, 1, 0x0409) in UTF-16BE. Require an unambiguous,
    valid Mac Roman ID 6 (1, 0, 0) equal to the expected PostScript
    name. Do not infer identity from a family or display name, overwrite
    a conflicting name, or repair unrelated tables. Use the same name
    validation as for collections. Leave collection mapping corrections
    unchanged.
  - Rebuild the standalone program once with its original signature,
    dropping the invalidated `DSIG`. Preserve the other tables including
    OS/2 and character mappings. Recheck the final bytes with FontBox
    and Java against the original candidate before caching. Require the
    same permissions as the bytes just read. Invalid data, no applicable
    correction or a remaining mismatch rejects that face without retry.

  ```plantuml
  @startuml
  participant SvgExportText as Text
  participant SvgExportFonts as Fonts
  participant "java.awt.Font" as Java
  participant "SvgExportFonts.Face" as Face
  Text -> Fonts : findOriginal(requested)
  alt Physical PostScript name in Java inventory
    Fonts -> Fonts : validate the exact candidate
  else Italic request absent from inventory
    Fonts -> Java : clear italic, then restore it
    Java --> Fonts : base and restored fonts
    opt Same family and reversible selection
      Fonts -> Fonts : validate upright base
    end
  end
  Fonts --> Text : original or none
  opt No eligible original and replacement configured
    Text -> Fonts : findReplacement(family, style)
    Fonts --> Text : matching face, partial match, regular or none
  end
  alt Physical face selected
    Text -> Face : derive(requested)
    Face -> Face : determine synthetic bold and synthetic italic
    Face --> Text : layout font
  else No face
    Text -> Text : leave font for outlines
  end
  @enduml
  ```

  - **Original.** Logical fonts remain ineligible. Keep the physical
    face Java selected, including an upright heavy face for a plain
    request. Do not search for a different weight in its family. An
    exact italic face takes precedence. An upright face returned under
    its own name for an italic request needs synthetic italic. Keep
    rejecting an italic face for an upright request.
  - Try the italic round trip only for a missing inventory name, never
    for a known but ambiguous, restricted, unreadable or rejected face.
    Clear only `Font.ITALIC`, retaining bold and size. Require the base
    and restored fonts to stay in the requested family, the restored
    style and PostScript name to match the request, and the base name
    to identify an eligible upright inventory face in that family.
    Use the configured lookup mode without recursion or suffix parsing.
  - **Replacement.** Keep the existing requirement for an eligible
    upright weight-400 face. Prefer an eligible exact style, then a
    face providing one requested style for bold italic, then regular.
    Never introduce an unrequested style. Use existing weight rules
    (bold at least 600, otherwise 400), distance from 700 and PostScript
    name for deterministic ordering within a rank. Do not add a family
    to the replacement list just because an original is usable.
  - **Layout.** Represent the missing styles as AWT style bits. Bold
    is missing only for a bold request below weight 600; italic only
    for an italic request on an upright face. Derive the layout font
    from the loaded face with only those bits, preserving the requested
    size, transform and other non-family, non-style attributes. Keep
    the existing identity association through layout. A second resolution
    of the layout font must not select or style it again.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> ExportVectorGraphic" as Export
    class "<plain>**±**</plain> ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + <plain>**=**</plain> drawString(String, float, float): void
      + <plain>**±**</plain> drawString(AttributedCharacterIterator, float, float): void
    }
    class "<plain>**=**</plain> SvgExportText" as Text {
      ~ <plain>**=**</plain> resolve(Font): Font
      ~ <plain>**=**</plain> face(Font): Face
      ~ <plain>**=**</plain> canExportAsText(Font, String): boolean
      ~ <plain>**=**</plain> embeddedFamily(Font): String
      ~ <plain>**=**</plain> recordSelectableText(Face, Element): void
    }
    class "<plain>**±**</plain> SvgExportFonts.Face" as Face {
      ~ <plain>**+**</plain> syntheticStyle(Font): int
    }
    class "<plain>**+**</plain> SvgSyntheticText" as Synthetic {
      ~ <plain>**+**</plain> SvgSyntheticText(Font, int, Paint)
      ~ <plain>**+**</plain> canPosition(String, FontRenderContext): boolean
      ~ <plain>**+**</plain> apply(Element, float[], float): void
    }
    Export +-- Graphics : creates
    Graphics --> Text : resolves face and alias
    Text --> Face : remembers layout font
    Graphics --> Face : checks missing styles
    Graphics --> Synthetic : styles one text element
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "ExportVectorGraphic.SVGExportGraphics2D" as Graphics
  participant "java.awt.font.TextLayout" as Layout
  participant SvgSyntheticText as Synthetic
  participant SvgExportText as Text
  Graphics -> Layout : measure the attributed line with resolved fonts
  alt Unsafe to separate runs
    Graphics -> Layout : draw whole line as shaped outlines
  else Independent left-to-right runs
    loop Each run in source order
      Graphics -> Layout : leading caret positions
      opt Synthetic bold or synthetic italic
        Graphics -> Synthetic : canPosition(characters, context)
      end
      alt Unsafe synthetic run or ineligible text
        Graphics -> Layout : draw shaped run at its line origin
      else Selectable run
        Graphics -> Graphics : capture single run with Batik
        Graphics -> Text : embeddedFamily(font)
        opt Missing styles
          Graphics -> Synthetic : apply(text, positions, baseline)
        end
        loop Each text or tspan with its own face
          Graphics -> Text : recordSelectableText(face, element)
        end
      end
    end
  end
  @enduml
  ```

  - **Capture.** Use this flow only for lines with synthetic styles
    in embedded SVG, embedded Dynamic SVG or selectable PDF. Keep
    installed-font mode, shapes, unsupported attributes, missing
    glyph handling and lines without synthesis on their existing paths.
    A plain string and an attributed string share the run logic.
    Read the physical face associated with the layout font, or the
    direct original for a font painted without prior resolution.
    Never substitute a different family during painting.
  - Use the same render context, attributes and baseline as Java.
    For each independently drawable run take its start from the whole
    line, not the preceding SVG advance. For a synthetic run set the
    SVG `x` list to the line origin plus each leading caret offset,
    including spaces. Keep one selectable `text` element per run,
    not one per character. Preserve whitespace, foreground, opacity,
    decorations, clipping and existing transforms. Do not apply a
    second position list or effect on child spans.
  - **Safe placement.** Require left-to-right, independently positioned
    characters. Compare Java's shaped glyphs with the simple mapping
    in the same font and context: one glyph per character in order,
    the same glyph codes and no vertical offsets or glyph transforms.
    Reject combining sequences, surrogate pairs, joining controls,
    variation selectors, enabled ligatures and non-increasing caret
    positions. Do not split a cluster or a bidirectional line. When
    a boundary is unsafe, draw the whole affected line using Java's
    layout. Otherwise outline only the unsafe run and keep neighboring
    selectable text. Reuse existing glyph paths and image fallback.
  - **Synthetic bold.** Stroke in the actual run's fill color with
    matching opacity, round joins and width `fontSize / 35` in local
    artwork units. Resolve inherited foreground as well as an explicit
    run color. If the paint cannot be reproduced, use Java's outlines.
  - **Synthetic italic.** Compose a local horizontal shear
    `matrix(1 0 -s 1 s*y 0)`, with `s = 0.2125` and baseline `y`.
    Do not move the baseline or shear neighboring runs. Combine with
    the stroke on the same element when both styles are missing.
  - **SVG output.** Keep the physical style and weight in SVG and the
    Dynamic SVG manifest. Use the existing recording hook for every
    selectable `text` and `tspan` with its actual face. Accumulate all
    plain and styled characters under that face, even across child
    graphics. Never register faces or characters for outlines or
    images. Leave tracking and byte selection to `ExportSvg`,
    `ExportDynamicSvg` and `SvgExportText`. Neither merge order changes
    the alias, text, positions or set of glyphs needed for display.
  - **PDF output.** Pass positioned artwork with normal/400 aliases
    and complete faces. Keep the per-face embedding policy from
    “Subset embedded fonts in PDF exports”. Do not change preferences,
    browser synthesis, FOP configuration or publication.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **±** `rejectsUnembeddableFaces` — Replace the synthetic bold
        rejection with a check that a restricted face stays ineligible
        when bold is requested. Keep the other rejection cases.
      - **±** `appliesEmbeddingRestrictionsInEveryMode` — For a bold
        request, distinguish an eligible regular face from a restricted
        one in JAVA, DIRECTORY and AUTO. Do not retry a rejected face.
      - **±** `neverBypassesCollectionEmbeddingRestrictions` — Allow
        synthetic bold on the eligible regular member without relaxing
        the checks on missing or invalid metrics and embedding rights.
      - **+** `preservesEmbeddingFlagsWhenCorrectingStandaloneNames` —
        Use `FontFixture` to omit only Windows name ID 6, keeping
        Windows character mappings. Vary bit 8 and compare the result
        with an independently prepared face. Check Java identity,
        checksums, glyphs, OS/2 flags and unchanged source bytes.
      - **+** `rejectsUnprovenStandaloneNames` — Refuse conflicting
        Mac names, a different FontBox identity, a malformed record
        or a mismatch that survives correction. A valid matching
        original must not be rewritten.
      - **+** `keepsHeavyFacesWithoutAddingBold` — For a standalone
        face and a collection member at weights 600 and 700, plain
        and bold use the same face without extra thickness. Below
        600 only a bold request adds synthetic bold.
      - **+** `recoversUprightFacesForReversibleItalicRequests` —
        Control Java's derivation with test fonts whose reported
        names do not follow a suffix convention. Preserve the bold
        bit, family and size. Check the upright candidate, actual
        italic precedence and same-name synthetic italic.
      - **+** `rejectsUnverifiedItalicDerivations` — Reject family
        changes, failed round trips and ineligible bases. A rejected
        known name must not trigger a retry via another physical face.
      - **±** `usesMatchingReplacementFaceOrRegular` — Replace the
        plain-layout expectation. A regular-only replacement for
        bold italic keeps the requested size and both synthetic
        styles. Resolving the layout font again is idempotent.
      - **±** `selectsTheMatchingCollectionStyleOrRegular` — Prefer
        an exact style, then a matching partial style, then regular.
        For bold italic with only regular and italic available use
        the italic face and synthesize only bold. Keep the existing
        plain, italic and bold checks.
      - **=** `rechecksTheSelectedMemberBeforeEmbedding` — Reject
        changes to the chosen member's identity, style or eligibility.
    - **=** `org.freeplane.plugin.svg.FontCollectionTest`
      - **=** `preservesTheMacPostScriptNameInJava` — The shared name
        correction still yields the expected standalone member.
      - **=** `sharesUnicodeMappingsWithFop` — Preserve collection
        character mappings.
      - **=** `rejectsInvalidCompatibilityRecords` — Invalid records
        still prevent extraction.
    - **±** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **+** `positionsSyntheticStylesFromTheWholeLine` — Draw a
        single string and a mixed attributed line using fixture fonts.
        Compare character origins including spaces and the following
        plain run with Java's styled layout. Check one alias, emphasis
        only on the intended runs, inherited and explicit stroke color,
        width, opacity, baseline shear and existing clip and transform.
        Include a real italic face with no added slant.
      - **+** `outlinesUnsafeSyntheticRunsWithoutSplittingClusters` —
        Compare the captured paths with Java for a combining sequence
        and ligature-enabled text. A separable plain neighbor stays
        selectable. An inseparable or bidirectional line uses the
        whole shaped layout. No outline-only face is embedded.
      - **+** `keepsSyntheticBoldOutOfUnsupportedPaints` — A paint
        that cannot supply a matching stroke uses Java's styled
        outlines instead of a different text color.
      - **=** `capturesEmbeddedFontsAcrossChildGraphics` — Keep face
        sharing with ordinary attributed text.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **+** `keepsStyledCharactersInBothSvgExports` — Use distinct
        letters in plain, bold, italic and combined runs of one face
        across child graphics. Use a sparse Gentium sample that yields
        a smaller Dynamic SVG font. Decode CSS and manifest bytes by
        alias. Verify glyphs, advances and outlines for characters
        unique to each style, including a character only in a span.
        Accept full or subset bytes in static SVG when permitted;
        require the complete face in both formats when prohibited.
        Check that an unused digit outline is absent from the subset.
        Check selectable text and no duplicate or outline-only faces.
      - **+** `wrapsSyntheticReplacementTextBeforeCapture` — Export
        narrow mixed-style HTML with a regular-only replacement.
        Choose a width where Java's synthetic bold advance changes
        wrapping. Compare breaks, placement and fit in both formats
        with styled Java layout and check the original view is restored.
      - **=** `exportsOriginalTextAsShapesWithoutDiscoveringFonts` —
        No lookup, synthesis or embedding for shapes.
      - **=** `keepsExistingExportsWhenFontEmbeddingIsDisabled` —
        Installed-font mode retains its original references.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **+** `keepsSyntheticEmphasisSelectableInBothSvgExports` —
        Open both local exports and wait for the embedded face to
        load. Check selection, character origins, baseline and
        visible thickening and slant against a plain control.
        Compare within each browser, not across rasterizers.
    - **±** `org.freeplane.plugin.svg.ExportPdfTest`
      - **±** `outlinesIneligibleFontsWhenNoReplacementIsSelected` —
        Keep the logical label outlined. Check that plain and synthetic
        bold Gentium labels are selectable and use one physical font.
      - **+** `preservesThePhysicalFaceForPlainAndBoldRequests` —
        Use a standalone heavy fixture with only a Mac PostScript name
        and a different eligible replacement. Check both labels use
        the corrected original, without another stroke. Include a
        no-subsetting case and compare the full embedded bytes with
        the independently prepared corrected face.
      - **+** `keepsSyntheticStylesSelectableWithOneEmbeddedFace` —
        Capture plain, synthetic bold, synthetic italic and combined
        runs through the exporter, not hand-authored SVG. Use Gentium
        and Inter separately. Check extracted text, distinct visual
        effects, run positions and resource reuse with and without
        the no-subsetting flag. Compare the rendered subset with
        its full control and use the existing PDF label checks.
      - **=** `preservesPositionedAndStyledTextWhenSubsetting` —
        Publication preserves pre-positioned strokes and shears.
      - **=** `outlinesAllTextWhenShapesAreEnabled` — No selectable
        labels or embedded map fonts when shapes override embedding.
  - **Manual tests:**
    - On macOS, export `18. Enfermedades diarreicas agudas.mm` with
      shapes off and Arial as replacement. Check the plain and bold
      Bradley Hand labels remain selectable in the intended face.
      A subset prefix or rewritten name alone cannot identify the face.

[collections]: https://learn.microsoft.com/en-us/typography/opentype/spec/otff#font-collections
