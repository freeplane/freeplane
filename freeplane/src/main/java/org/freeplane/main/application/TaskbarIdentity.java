package org.freeplane.main.application;

import java.io.File;

class TaskbarIdentity {
    static final String LAUNCHER_PROPERTY = "org.freeplane.windows.launcher.exe";
    static final String APPLICATION_ID = "org.freeplane.Freeplane";
    static final String DISPLAY_NAME = "Freeplane";

    private final File launcher;

    static TaskbarIdentity fromLauncherProperty(String launcherPath) {
        if (launcherPath == null || launcherPath.trim().isEmpty()) {
            return null;
        }
        final File launcher = new File(launcherPath.trim());
        return launcher.isFile() ? new TaskbarIdentity(launcher) : null;
    }

    private TaskbarIdentity(File launcher) {
        this.launcher = launcher;
    }

    String relaunchCommand() {
        return "\"" + launcher.getAbsolutePath() + "\"";
    }

    String relaunchIconResource() {
        return launcher.getAbsolutePath() + ",0";
    }
}
