# [PR #3104 — Fix file extensions, add-on files and filter buttons in Turkish locale](https://github.com/freeplane/freeplane/pull/3104)

**Bug fix · High priority** · fatihuzuntas · [Diff](https://github.com/freeplane/freeplane/pull/3104/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `311e04ced11f78d05834fcc86ffd5358a4d2fce8`

**Turkish lowercasing changes ASCII I to dotless ı.** Local code uses the default locale for identifiers that other components expect in a fixed spelling. The PR uses English casing for these machine-readable values, leaving translated labels alone. It adds no preference.

![Turkish locale · same inputs, different identifiers](images/3104-turkish-locale.svg)

- **Add-on state · High.** Disable a newly installed script add-on and restart. [The writer](../../freeplane/src/main/java/org/freeplane/main/addons/AddOnsController.java) can produce a suffix that [the loader](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/ScriptingRegistration.java) will not read. The change prevents new misnamed files but does not rename existing ones.
- **Map exchange · Medium.** [NodeWriter](../../freeplane/src/main/java/org/freeplane/features/map/NodeWriter.java) and [ContentSyntax](../../freeplane/src/main/java/org/freeplane/features/text/ContentSyntax.java) can emit unexpected positions and content prefixes. Standard spelling helps other readers; failure in a particular external reader is not established.
- **Images · Medium.** [The chooser](../../freeplane/src/main/java/org/freeplane/core/ui/CaseSensitiveFileNameExtensionFilter.java), [FileUtils](../../freeplane/src/main/java/org/freeplane/core/util/FileUtils.java) and [link conversion](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/MTextController.java) can miss uppercase GIF extensions. Lowercase names already work.
- **Filter controls · Low.** [Pin and Unpin](../../freeplane/src/main/java/org/freeplane/features/filter/AFilterComposerDialog.java) derive the wrong resource keys. This affects labels and icons, not the filter rules.

**Recommendation.** Adopt the targeted fixes. The author reports before/after tests for add-on filenames, extensions and position. Button keys and content type had temporary checks only; image-link conversion and the live UI remain unverified.
