package org.freeplane.main.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;

import org.junit.Test;

public class FolderOpenCommandTest {

    @Test
    public void isNotDefinedWhenTemplateIsNullEmptyOrBlank() {
        assertThat(new FolderOpenCommand(null).isDefined()).isFalse();
        assertThat(new FolderOpenCommand("").isDefined()).isFalse();
        assertThat(new FolderOpenCommand("   ").isDefined()).isFalse();
    }

    @Test
    public void isDefinedWhenTemplateHasContent() {
        assertThat(new FolderOpenCommand("nautilus {path}").isDefined()).isTrue();
    }

    @Test
    public void replacesPlaceholderInSimpleCommand() {
        assertThat(new FolderOpenCommand("nautilus {path}").commandFor("/home/user/docs", null))
            .containsExactly("nautilus", "/home/user/docs");
    }

    @Test
    public void keepsFolderPathWithSpacesAsSingleArgument() {
        assertThat(new FolderOpenCommand("nautilus \"{path}\"").commandFor("/home/user/my docs", null))
            .containsExactly("nautilus", "/home/user/my docs");
    }

    @Test
    public void keepsQuotedExecutablePathWithSpacesAsSingleArgument() {
        assertThat(new FolderOpenCommand("\"C:\\Program Files\\tc\\TOTALCMD64.EXE\" /O /T \"{path}\"")
            .commandFor("C:\\My Docs", null))
            .containsExactly("C:\\Program Files\\tc\\TOTALCMD64.EXE", "/O", "/T", "C:\\My Docs");
    }

    @Test
    public void replacesPlaceholderInsideLargerArgument() {
        assertThat(new FolderOpenCommand("explorer.exe /select,\"{path}\"").commandFor("C:\\a b", null))
            .containsExactly("explorer.exe", "/select,C:\\a b");
    }

    @Test
    public void ignoresRepeatedWhitespaceBetweenArguments() {
        assertThat(new FolderOpenCommand("  dolphin    {path}  ").commandFor("/x", null))
            .containsExactly("dolphin", "/x");
    }

    @Test
    public void replacesMapVariables() {
        final File map = new File("/home/user/maps/projet.v2.mm");
        assertThat(new FolderOpenCommand("tool {path} {mapPath} {mapName} {mapBaseName}")
            .commandFor("/f", map))
            .containsExactly("tool", "/f", map.getAbsolutePath(), "projet.v2.mm", "projet.v2");
    }

    @Test
    public void keepsMapNameWithoutExtensionAsBaseName() {
        assertThat(new FolderOpenCommand("tool {mapBaseName}").commandFor("/f", new File("/m/noext")))
            .containsExactly("tool", "noext");
    }

    @Test
    public void returnsNoCommandWhenMapVariablesAreUsedWithoutMapFile() {
        final FolderOpenCommand command = new FolderOpenCommand("tool {path} {mapName}");
        assertThat(command.usesMapVariables()).isTrue();
        assertThat(command.commandFor("/f", null) == null).isTrue();
    }

    @Test
    public void doesNotRequireMapFileWhenMapVariablesAreNotUsed() {
        final FolderOpenCommand command = new FolderOpenCommand("tool {path}");
        assertThat(command.usesMapVariables()).isFalse();
        assertThat(command.commandFor("/f", null)).containsExactly("tool", "/f");
    }
}
