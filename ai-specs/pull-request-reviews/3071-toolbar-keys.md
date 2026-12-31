# Show shortcuts in toolbar dropdowns

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local dropdown opens its popup without explicitly refreshing shortcuts. Main menus already provide a way to discover bindings. This affects toolbar users, not just image editing.

![Toolbar dropdown   /   same action and binding — illustration](images/3071-toolbar-keys.svg)

**Proposal and assessment.** Useful small change. The popup resolves each Freeplane action’s accelerator when shown. Unlike the image menus shared with #3072, the accelerator lookup is specific to #3071. Check that assigning menu accelerators does not change action dispatch or leave stale labels.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Verification.** Source review only; no local run. No new accelerator test. Existing toolbar tests exercise icons, not rebinding. Check clearing and changing a shortcut while the toolbar remains installed.

[Local JButtonWithDropdownMenu](../../freeplane/src/main/java/org/freeplane/core/ui/menubuilders/menu/JButtonWithDropdownMenu.java) · PR: [JButtonWithDropdownMenu](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/core/ui/menubuilders/menu/JButtonWithDropdownMenu.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`
