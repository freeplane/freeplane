# Repository Guidelines

## Project Structure & Module Organization
- Gradle multi-project: `freeplane/` (app), `freeplane_api/`, `freeplane_framework/`, platform helpers (e.g., `freeplane_mac/`), and plugins in `freeplane_plugin_*`.
- Build artifacts and launchers in `BIN/` (e.g., `BIN/freeplane.sh`, `BIN/freeplane.bat`, `BIN/core/...`).
- Tests under each module’s `src/test/java` (e.g., `freeplane/src/test/java/...`, `freeplane_api/src/test/java/...`).
- Packaging helpers live in `*.dist.gradle` and `DIST/`.
- Project task directory is `ai-specs/tasks`

## Build, Test, and Development Commands
- Use any Java 21 installation for builds and tests.
- If the default `java` is Java 21, keep it. Do not change `JAVA_HOME` or `PATH` to select another Java installation.
- If the default `java` is not Java 21, select an available Java 21 installation. `~/.sdkman/candidates/java/` is one possible location; SDKMAN is not required.
- Use `gradle` (not `gradlew`/`maven`). Examples:
  - Compile app: `gradle :freeplane:compileJava`
  - Test all or module: `gradle test` / `gradle :freeplane:test`
  - Distributions: `gradle dist` | `gradle mac.dist` | `gradle win.dist` | `gradle linux-packages`
- After a full build, run:
  - Unix/macOS: `BIN/freeplane.sh`
  - Windows: `BIN\freeplane.bat`

## Coding Style & Naming Conventions
- Java 8 target; runtime Java 8 or 11–23. Encoding: UTF-8. Indent: 4 spaces.
- Packages: `org.freeplane.*`. New plugins: `freeplane_plugin_<feature>`; configure OSGi exports/bnd in module `build.gradle`.
- Keep public APIs in `freeplane_api`; avoid leaking internals across modules.

### Explanatory comments

- Do not add explanatory comments by default. First use intention-revealing
  names and make responsibilities clear in the code structure.
- Extract a method only when it represents a coherent responsibility and
  its name makes the caller easier to understand, not merely to replace a
  comment.
- Express required behavior in executable tests with names that describe
  the expected behavior.
- Record why a change was necessary in the commit message and issue.
  Record architectural decisions in an ADR when warranted.
- Before adding an explanatory comment, explicitly justify what names,
  code structure and tests cannot convey and why the explanation must
  be next to the code.

## Display Scaling
- On the Windows DPI scaling trial branch, the standard launcher lets Java 11 and later apply Windows monitor DPI scaling. Freeplane converts points to logical pixels at 96 pixels per inch and applies **Display scale (%)** separately; do not apply the monitor DPI scale again when sizing custom Swing UI elements. Windows on Java 8 retains the prior launcher override and startup scale calculation. macOS and Linux scaling are unchanged.
- Apply `UITools.FONT_SCALE_FACTOR` to custom dimensions, strokes, and dash lengths. Use `UITools.scale(...)` for raw node fonts used in previews. Do not scale Swing fonts already scaled by `FrameController`, icon sizes from the standard icon factory, or point-based lengths already converted through `LengthUnit` a second time. `LengthUnit.px` does not apply the factor.
- Use the same scaled geometry for layout, painting, and mouse hit testing. Verify custom UI elements at a scale factor other than `1`, including rendered text and clicks on the rendered controls.

## Testing Guidelines
- JUnit 4, AssertJ, Mockito. Name tests `*Test` or behavior-style (e.g., `RuleReferenceShould`).
- Add `-PTestLoggingFull` for verbose failures

### Refactor before writing tests
- Never write tests around untestable code. First identify the decision or
  behavior to verify. If it cannot be exercised directly, describe the
  smallest behavior-preserving refactoring and obtain approval if it is
  not already in scope. Refactor first, then test the resulting logic.
  Preserve regression coverage during the refactoring. Preserve the
  behavior being checked, not the number of test methods.
- Separate decisions and state transitions from application startup,
  dialogs, scheduling, persistence and error reporting. Make required
  inputs and ownership explicit. Do not copy production logic into tests
  or add test-only switches to production code.
- Prefer focused tests of Freeplane behavior. Use integration tests only
  when the interaction itself matters. Do not build a partially initialized
  application, mock global services or reach into private fields just to
  exercise a local decision. If the fixture needs unrelated services,
  reconsider the design rather than adding more stubs.
- Test Swing rendering and input on the event dispatch thread, offscreen
  where possible. Supply geometry and trigger delayed work explicitly.
  Do not test OS focus or window activation, or rely on sleeps, retries,
  test order or a fresh JVM. Finish queued work before restoring shared
  state, including when a test fails.

### Unit tests and integration workflows
- Give each unit test one decision or behavior to verify. Cover boundary
  values, invalid inputs and combinations directly with minimal setup.
- Use a few representative integration workflows to check interactions
  that unit tests cannot establish. A workflow may span several related
  steps. For example, search a folded branch, select a match and verify
  that its ancestors expand and its note appears.
- Pay expensive setup costs once per workflow, not once per assertion.
  Check intermediate results where they occur so a failure identifies
  the broken step. Keep unrelated workflows independent and release
  resources even on failure. Never depend on another test's state.
- Before adding or retaining an integration test, name the risk that
  requires real components. Remove redundant checks when that behavior
  is already covered. Do not reproduce an entire unit-test matrix in a
  browser or require a new unit test for every removed integration test.

### Failure paths and diagnostics
- Test recovery where failures are returned or thrown, before application
  logging or UI reporting. Assert the specific failure, the path reached,
  the recovered state and any effects that must not occur. For example,
  a second-read failure test must prove that the first read succeeded.
- Do not suppress exceptions, filter logs, redirect diagnostic streams
  or weaken production error reporting to make tests pass quietly.
  A passing assertion with a logged or uncaught exception is not a clean
  result. Diagnose the cause, including callbacks from earlier tests.
- When checking reliability, run affected tests independently and together
  with related tests using `--info`. Inspect the unfiltered test output for
  stack frames as well as exception names: some exceptions print only a
  message. Report remaining traces separately from failed assertions.

### Test scope
- For a minor change, run the smallest relevant test set using the project’s test runner. For Gradle tests, use `--tests` to select the affected tests. Do not run the entire module or repository test suite automatically.
- At the Spec Loop review checkpoint, this rule waives the requirement to rerun tests that cover only unchanged behavior. Tests covering changed behavior are still required. If a focused run cannot verify the change, state what remains unverified and ask before expanding the run.
- Report which tests ran. Do not report earlier results as a fresh run or skipped tests as passed.

## Translations & i18n
- Files: `freeplane/src/editor/resources/translations/Resources_*.properties`, `freeplane/src/viewer/resources/translations/Resources_en.properties`.
- Encoding: ISO-8859-1 with `\uXXXX` escapes. Convert using `native2ascii`.
- Always run: `gradle format_translation` after edits.
- Quick validation:
  - `file Resources_*.properties | grep -v "ASCII text"` (no output expected)
  - `grep -n "u[0-9][0-9][0-9][0-9]" Resources_*.properties`

## Commit & Pull Request Guidelines
- Commits: imperative subject (e.g., "Fix outline scroll stutter"), link issues (`#123`). Verify diffs: `git diff`, `git diff --cached`.
- Commit identifiers (repository policy): task-related commits must include a Ticket ID when one exists. If no Ticket ID exists, use the Task Identifier. Updates not related to any task may omit identifiers. This repository policy informs the constitution's "non-task updates" exception.
- PRs: clear description, rationale, tests/coverage notes, and screenshots/gifs for UI changes. Keep scope focused to one feature/module.

## Agent-Specific Instructions
- Ask for help immediately when blocked or uncertain; don’t guess.
- Apply minimal-change fixes; avoid refactors unless approved.
- Use verification gates before logic changes/refactors; describe planned diffs first.
- Answer user questions fully before coding. Pause only when blocked by missing scope/constraints or rule conflict; when pausing, state the exact blocking rule and exact missing input in one sentence.
- Never modify core logic without explicit approval; prefer parameterization over restructuring.

## Legacy Removal Policy
- Remove obsolete code by default when behavior or structure changes.
- Do not keep compatibility fallbacks unless explicitly requested by the user.
- If retaining legacy code is considered, get explicit user approval before implementation.
- If a legacy path is intentionally retained, document why and when it will be removed.
- Prefer one active execution path over parallel old/new implementations.
