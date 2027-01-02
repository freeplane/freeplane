package org.freeplane.launcher;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.Test;

public class LauncherDirect3DTest {
    private static final String DIRECT3D = "sun.java2d.d3d";

    @Test
    public void disablesDirect3DOnWindows() {
        Properties properties = propertiesFor("Windows 11");

        Launcher.disableDirect3DOnWindows(properties);

        assertThat(properties.getProperty(DIRECT3D)).isEqualTo("false");
    }

    @Test
    public void preservesExplicitChoiceOnWindows() {
        Properties properties = propertiesFor("Windows 11");
        properties.setProperty(DIRECT3D, "true");

        Launcher.disableDirect3DOnWindows(properties);

        assertThat(properties.getProperty(DIRECT3D)).isEqualTo("true");
    }

    @Test
    public void changesNothingOnOtherSystems() {
        for (String osName : new String[] {"Linux", "Mac OS X"}) {
            Properties properties = propertiesFor(osName);

            Launcher.disableDirect3DOnWindows(properties);

            assertThat(properties.getProperty(DIRECT3D)).as(osName).isNull();
        }
    }

    private static Properties propertiesFor(String osName) {
        Properties properties = new Properties();
        properties.setProperty("os.name", osName);
        return properties;
    }
}
