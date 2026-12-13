package org.freeplane.main.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;

import org.junit.Test;

public class TaskbarIdentityTest {

    @Test
    public void hasNoIdentityWithoutLauncherProperty() {
        assertThat(TaskbarIdentity.fromLauncherProperty(null) == null).isTrue();
        assertThat(TaskbarIdentity.fromLauncherProperty("") == null).isTrue();
        assertThat(TaskbarIdentity.fromLauncherProperty("  ") == null).isTrue();
    }

    @Test
    public void hasNoIdentityWhenLauncherDoesNotExist() {
        assertThat(TaskbarIdentity.fromLauncherProperty("does/not/exist/freeplane.exe") == null).isTrue();
    }

    @Test
    public void quotesRelaunchCommandAndAddsIconIndex() throws IOException {
        final File launcher = File.createTempFile("freeplane launcher", ".exe");
        launcher.deleteOnExit();
        final TaskbarIdentity identity = TaskbarIdentity.fromLauncherProperty(launcher.getPath());
        assertThat(identity.relaunchCommand().equals("\"" + launcher.getAbsolutePath() + "\"")).isTrue();
        assertThat(identity.relaunchIconResource().equals(launcher.getAbsolutePath() + ",0")).isTrue();
    }
}
