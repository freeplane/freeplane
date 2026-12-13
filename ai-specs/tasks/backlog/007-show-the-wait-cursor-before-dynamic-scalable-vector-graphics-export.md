# Task: Show the wait cursor before Dynamic SVG (HTML) export

- **Task Identifier:** 2026-11-28-wait-cursor
- **Scope:** After export confirmation, set the wait cursor, queue
  Dynamic SVG (HTML) export for the next event-loop turn, and return to
  the event loop before export work starts. Clear the wait cursor after
  export succeeds or fails. Verify that the wait cursor appears during
  a slow desktop export before the export finishes.
- **Motivation:** The exporter already requests the wait cursor but
  starts work in the same event. Returning to the event loop first
  gives the cursor update a chance to become visible before export.
- **Constraints:** Keep map capture on Swing's event dispatch thread.
  Preserve export scope, state restoration, and error behavior. Do not
  change the replacement font dropdown or other export formats.
