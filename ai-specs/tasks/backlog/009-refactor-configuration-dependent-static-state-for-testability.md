# Task: Refactor configuration-dependent static state for testability

- **Task Identifier:** 2026-12-26-static-state
- **Scope:** Inventory configuration-dependent static state throughout
  Freeplane. Identify which objects own the configuration and how long
  each captured value should remain valid. Refactor incrementally,
  starting with icon loading. Verify each change with automated tests
  and remove test setup needed only to initialize unrelated static state.
- **Motivation:** The first use of `IconFactory` can capture a null
  toolbar icon height from a test's `ResourceController`. Restoring the
  controller does not restore the height. A later test can then fail
  during menu initialization. Configuring a shared test fixture does not
  remove this dependency on test order.
- **Constraints:** Preserve application behavior. Make dependencies
  explicit in production code rather than using static mocks or
  reflection to reset static fields in tests.
