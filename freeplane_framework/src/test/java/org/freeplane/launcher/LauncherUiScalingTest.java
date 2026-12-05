package org.freeplane.launcher;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.Test;

public class LauncherUiScalingTest {
    private static final String JAVA_UI_SCALE = "sun.java2d.uiScale";
    private static final String NATIVE_DPI_SCALING = "org.freeplane.windows.nativeDpiScaling";

    @Test
    public void leavesJavaUiScalingToJavaOnWindowsFromJava11() {
        for (String javaVersion : new String[] {"11", "21"}) {
            Properties properties = propertiesFor("Windows 11", javaVersion);

            Launcher.configureUiScaling(properties);

            assertThat(properties.getProperty(NATIVE_DPI_SCALING)).as("Java %s", javaVersion).isEqualTo("true");
            assertThat(properties.getProperty(JAVA_UI_SCALE)).as("Java %s", javaVersion).isNull();
        }
    }

    @Test
    public void preservesExplicitJavaUiScaleOnWindowsFromJava11() {
        Properties properties = propertiesFor("Windows 11", "21");
        properties.setProperty(JAVA_UI_SCALE, "1.5");

        Launcher.configureUiScaling(properties);

        assertThat(properties.getProperty(NATIVE_DPI_SCALING)).isEqualTo("true");
        assertThat(properties.getProperty(JAVA_UI_SCALE)).isEqualTo("1.5");
    }

    @Test
    public void keepsTheScaleOverrideOnWindowsJava8AndLinux() {
        for (Properties properties : new Properties[] {propertiesFor("Windows 10", "1.8"), propertiesFor("Linux", "21")}) {
            properties.setProperty(JAVA_UI_SCALE, "1.5");
            properties.setProperty(NATIVE_DPI_SCALING, "true");

            Launcher.configureUiScaling(properties);

            assertThat(properties.getProperty(JAVA_UI_SCALE)).as("%s", properties).isEqualTo("1");
            assertThat(properties.getProperty(NATIVE_DPI_SCALING)).as("%s", properties).isNull();
        }
    }

    @Test
    public void keepsJavaUiScalingUnchangedOnMacOs() {
        Properties properties = propertiesFor("Mac OS X", "21");
        properties.setProperty(JAVA_UI_SCALE, "2");
        properties.setProperty(NATIVE_DPI_SCALING, "true");

        Launcher.configureUiScaling(properties);

        assertThat(properties.getProperty(JAVA_UI_SCALE)).isEqualTo("2");
        assertThat(properties.getProperty(NATIVE_DPI_SCALING)).isNull();
    }

    private static Properties propertiesFor(String osName, String javaSpecificationVersion) {
        Properties properties = new Properties();
        properties.setProperty("os.name", osName);
        properties.setProperty("java.specification.version", javaSpecificationVersion);
        return properties;
    }
}
