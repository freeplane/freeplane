/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2012 Dimitry Polivaev
 *
 *  This file author is Dimitry Polivaev
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.launcher;

import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.freeplane.api.Controller;
import org.freeplane.api.HeadlessMapCreator;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.FrameworkEvent;
import org.osgi.framework.ServiceReference;
import org.osgi.framework.launch.Framework;
import org.osgi.framework.launch.FrameworkFactory;

/**
 * This class can be used to run freeplane instance from an application and to obtain its {@link Controller} object.
 *
 * To run a headless Freeplane instance use {@code Launcher.create().launchHeadless()},
 * to run a freeplane with complete user UI use {@code Launcher.create().launch()}
 *
* <pre>
*
* Code Example:
* {@code
	public static void createNewMindMap(File freeplaneInstallationDirectory, final File newMapFile) {
		final Launcher launcher = Launcher.createForInstallation(freeplaneInstallationDirectory).disableSecurityManager();
		HeadlessMapCreator mapCreator = launcher.launchHeadless();
		final Map map = mapCreator.load(TestApp.class.getResource("/templateFile.mm")).unsetMapLocation().getMap();
		final Node childNode = map.getRoot().createChild();
		String value = "hello world";
		childNode.setText(value);
		final String nodeText = (String) mapCreator.script("node.to.text", "groovy").executeOn(childNode);
		System.out.println("Read node value: " + nodeText);
		if(! nodeText.equals(value))
			throw new AssertionError("unexpected value returned");
		map.saveAs(newMapFile);
		System.out.println("Saved file " + newMapFile.getAbsolutePath());
		launcher.shutdown();
	}
* }
* </pre>
 *
 */
public class Launcher {
	private static final String FREEPLANE_JAVA_OPTION_FILE = "FREEPLANE_JAVA_OPTION_FILE";
	private static final String DEFAULT_FREEPLANE_OPTION_FILE_NAME = "system.properties";
	private static final String DISABLE_SECURITY_MANAGER_PROPERTY = "org.freeplane.main.application.FreeplaneSecurityManager.disable";
	private static final String JAVA_HEADLESS_PROPERTY = "java.awt.headless";
	private static final String BASEDIRECTORY_PROPERTY = "org.freeplane.basedirectory";
	private static final String JAVA_VERSION = System.getProperty("java.version");
	private final File freeplaneInstallationDirectory;
	private int argCount;
	private boolean disableSecurityManager;
	private boolean freeplaneLaunched;
	private static AtomicBoolean launcherCreated = new AtomicBoolean(false);
	private volatile Framework framework;
	private Path frameworkStorage;

	public static void main(String[] args) {
		checkForCompatibleJavaVersion();
		workAroundForDataFlavorComparator_JDK8130242();
		configureUiScaling(System.getProperties());
		disableDirect3DOnWindows(System.getProperties());
		new Launcher().launchWithoutUICheck(args);
	}

    static void configureUiScaling(Properties properties) {
        final String osName = properties.getProperty("os.name");
        final String javaVersion = properties.getProperty("java.specification.version");
        final String nativeDpiScalingProperty = "org.freeplane.windows.nativeDpiScaling";
        if (osName.startsWith("Windows") && Integer.parseInt(javaVersion.startsWith("1.")
                ? javaVersion.substring(2) : javaVersion) >= 11) {
            properties.setProperty(nativeDpiScalingProperty, "true");
        } else {
            properties.remove(nativeDpiScalingProperty);
            if (!osName.startsWith("Mac")) {
                properties.setProperty("sun.java2d.uiScale", "1");
            }
        }
    }

    static void disableDirect3DOnWindows(Properties properties) {
        if (properties.getProperty("os.name").startsWith("Windows")) {
            properties.putIfAbsent("sun.java2d.d3d", "false");
        }
    }

	private static void checkForCompatibleJavaVersion() {
        exitOnNonCompatibleJavaVersion("1.8");
        exitOnNonCompatibleJavaVersion("9");
        exitOnNonCompatibleJavaVersion("10");
	}

    private static void exitOnNonCompatibleJavaVersion(String version) {
        if(JAVA_VERSION.startsWith(version)
                && JAVA_VERSION.length() > version.length()
                &&  0 <= "._".indexOf(JAVA_VERSION.charAt(version.length()))) {
            JOptionPane optionPane = new JOptionPane(
                    "Freeplane is not compatible with java " + version + ", exiting",
                    JOptionPane.ERROR_MESSAGE);
            JDialog dialog = optionPane.createDialog("Incompatible JRE version");
            dialog.setAlwaysOnTop(true);
            dialog.setVisible(true);
            System.exit(0);
        }
    }

	/**
	 * Creates Launcher for starting embedded Freeplane instance.
	 *
	 * @param freeplaneInstallationDirectory Path to freeplane installation directory
	 *
	 *  Only one Launcher per JVM can be created.
	 *
	 * @throws IllegalStateException is launcher already was created.
	 *
	 */
	public static Launcher createForInstallation(final File freeplaneInstallationDirectory) {
		System.setProperty(BASEDIRECTORY_PROPERTY, freeplaneInstallationDirectory.getPath());
		return new Launcher(freeplaneInstallationDirectory);
	}


	/**
	 * Creates Launcher for starting embedded Freeplane instance.
	 *
	 * Freeplane installation directory is defined by location of jar file containing this class.
	 *
	 * Only one Launcher per JVM can be created.
	 *
	 * @throws IllegalStateException is launcher already was created.
	 */
	public static Launcher create() {
		return new Launcher();
	}

	private Launcher() {
		this(getFreeplaneInstallationDirectory());
	}


	/**
	 * Launchs Freeplane without UI and returns HeadlessMapCreator instance.
	 *
	 * @throws IllegalStateException is Freeplane was already launched.
	 *
	 */
	public HeadlessMapCreator launchHeadless() {
		System.setProperty(JAVA_HEADLESS_PROPERTY, "true");
		return launchWithoutUICheck(new String[] {});
	}

	/**
	 * Launchs Freeplane with UI and returns Controller instance.
	 *
	 * All API methods should be called from the swing event thread to avoid race conditions.
	 *
	 * @throws IllegalStateException is Freeplane was already launched.
	 *
	 */
	public Controller launchWithUI(String[] args) {
		if(GraphicsEnvironment.isHeadless())
			throw new RuntimeException("UI can not run in a headless graphics environment");
		final Controller controller = launchWithoutUICheck(args);
		waitUntilUIStarts();
		return controller;
	}

	private void waitUntilUIStarts() {
			try {
				if(!SwingUtilities.isEventDispatchThread()) {
					for(int i = 0; i < 10; i++) {
						Thread.sleep(10);
						SwingUtilities.invokeAndWait(new Runnable() {
							@Override
							public void run() {
							}
						});
					}
				}
			}
			catch (Exception e) {
				throw new RuntimeException(e);
			}
	}


    /**
     * The method should be call on application exit to shutdown embedded Freeplane instance.
     *
     * No Freeplane objects may be used after the shutdown is called.
     * It destroys some class loaders and invalidates all related classes and objects.
     */
    public synchronized void shutdown() {
        try {
            if (framework != null) {
                framework.stop();
                if (framework.waitForStop(20000).getType() == FrameworkEvent.WAIT_TIMEDOUT)
                    throw new IllegalStateException("Timed out stopping the OSGi framework");
                framework = null;
            }
            if (frameworkStorage != null) {
                try (Stream<Path> paths = Files.walk(frameworkStorage)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                        Files.delete(path);
                }
                frameworkStorage = null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (BundleException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Disables security manager for launched Freeplane instance.
     */
	public Launcher disableSecurityManager() {
		disableSecurityManager = true;
		return this;
	}

    /**
     * Sets user configuration directory (without the version).
     */
	public Launcher userDirectory(File userDirectory) {
		return userDirectory(userDirectory.getAbsolutePath());
	}

    /**
     * Sets user configuration directory (without the version).
     */
	public Launcher userDirectory(String userDirectory) {
        System.setProperty("org.freeplane.userfpdir", userDirectory);
        System.setProperty("org.freeplane.old_userfpdir", userDirectory);
		return this;
	}

	private Launcher(final File freeplaneInstallationDirectory) {
		ensureSingleInstance();
		this.freeplaneInstallationDirectory = freeplaneInstallationDirectory;
		loadJavaSystemProperties();
		argCount = 0;
		disableSecurityManager = Boolean.getBoolean(DISABLE_SECURITY_MANAGER_PROPERTY);
	}

	private void loadJavaSystemProperties() {
		String optionFileFromEnvironment = System.getenv(FREEPLANE_JAVA_OPTION_FILE);
		File propertyFile = optionFileFromEnvironment != null ? new File(optionFileFromEnvironment) //
				: new File(freeplaneInstallationDirectory, DEFAULT_FREEPLANE_OPTION_FILE_NAME);
		if(propertyFile.canRead()) {
			System.out.println("Load system properties from installation specific file " + propertyFile.getAbsolutePath());
			try(InputStream input = new BufferedInputStream(new FileInputStream(propertyFile))){
				System.getProperties().load(input);
			}
			catch (Exception e) {
				e.printStackTrace();
			}
		}
	}

	static private void ensureSingleInstance() {
		if (! launcherCreated.compareAndSet(false, true))
			throw new IllegalStateException("Launcher instance already created");
	}

	static File getFreeplaneInstallationDirectory() {
		final File frameworkDir;
		if (Utils.isDefineNotSet(BASEDIRECTORY_PROPERTY)) {
			frameworkDir = Utils.getPathToJar(Launcher.class);
		}
		else {
			try {
				frameworkDir = new File(System.getProperty(BASEDIRECTORY_PROPERTY)).getCanonicalFile();
			}
			catch (IOException e) {
				throw new RuntimeException(e);
			}
		}
		return frameworkDir;
	}

	private static void workAroundForDataFlavorComparator_JDK8130242() {
		final String javaVersion = System.getProperty("java.version");
		if(javaVersion.startsWith("1.7.") || javaVersion.startsWith("1.8."))
			System.setProperty("java.util.Arrays.useLegacyMergeSort", "true");
	}

	private Controller launchWithoutUICheck(String[] args) {
		if(freeplaneLaunched)
			throw new IllegalStateException("Freeplane already launched");
		freeplaneLaunched = true;
		setDefines();
		if (! disableSecurityManager)
			System.setSecurityManager(new SecurityManager(){

				@Override
				public void checkConnect(String pHost, int pPort, Object pContext) {
					if(pContext != null)
						super.checkConnect(pHost, pPort, pContext);
					else
						super.checkConnect(pHost, pPort);
				}

			});
		setArgProperties(args);
		final Controller controller = startFramework();
		return controller;
	}

	private void setDefines() {
		Utils.setDefine("org.freeplane.user.dir", System.getProperty("user.dir"));
		String freeplaneAbsolutePath = getFreeplaneAbsolutePath();
        Utils.setDefine(BASEDIRECTORY_PROPERTY, freeplaneAbsolutePath);
		if(new File(freeplaneInstallationDirectory, "flatlaf-windows-x86.dll").exists()) {
		    Utils.setDefine("flatlaf.nativeLibraryPath", freeplaneAbsolutePath);
		}
		System.setProperty("user.dir", getFreeplaneAbsolutePath());
		Utils.setDefineIfNeeded("org.freeplane.globalresourcedir", getAbsolutePath("resources"));
		Utils.setDefineIfNeeded("org.freeplane.export.fontDiscovery", "AUTO");
		Utils.setDefineIfNeeded("java.security.policy", getAbsolutePath("freeplane.policy"));
	}

    private Controller startFramework() {
        FrameworkFactory factory = ServiceLoader.load(FrameworkFactory.class, Launcher.class.getClassLoader())
                .iterator().next();
        try {
            frameworkStorage = Files.createTempDirectory("freeplane-osgi-");
            Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "Freeplane OSGi shutdown"));
            Map<String, String> config = new HashMap<>();
            config.put(Constants.FRAMEWORK_STORAGE, frameworkStorage.toString());
            config.put(Constants.FRAMEWORK_BOOTDELEGATION, "*");
            config.put(Constants.FRAMEWORK_BUNDLE_PARENT, Constants.FRAMEWORK_BUNDLE_PARENT_APP);
            config.put(Constants.FRAMEWORK_SYSTEMPACKAGES_EXTRA, "org.freeplane.api,org.freeplane.api.swing");
            config.put("felix.cache.locking", "false");
            Framework startingFramework = factory.newFramework(config);
            BundleContext context;
            try {
                startingFramework.start();
                context = startingFramework.getBundleContext();
                File core = new File(freeplaneInstallationDirectory, "core/org.freeplane.core");
                context.installBundle("reference:" + core.toURI().toASCIIString()).start();
            } finally {
                framework = startingFramework;
            }
            ServiceReference<Controller> controller = context.getServiceReference(Controller.class);
            return controller == null ? null : context.getService(controller);
        } catch (IOException | BundleException | RuntimeException e) {
            try {
                shutdown();
            } catch (RuntimeException shutdownFailure) {
                e.addSuppressed(shutdownFailure);
            }
            throw new IllegalStateException("Could not start Freeplane", e);
        }
    }

	private String getFreeplaneAbsolutePath() {
		return freeplaneInstallationDirectory.getAbsolutePath();
	}

	private String getAbsolutePath(String relativePath) {
		return new File(freeplaneInstallationDirectory, relativePath).getAbsolutePath();
	}

	private void setArgProperties(String[] args) {
		for(String arg:args){
			setArgumentProperty(arg);
		}
	}

	private void setArgumentProperty(String arg) {
		String propertyName = "org.freeplane.param" + ++argCount;
		System.setProperty(propertyName, arg);
	}



}
