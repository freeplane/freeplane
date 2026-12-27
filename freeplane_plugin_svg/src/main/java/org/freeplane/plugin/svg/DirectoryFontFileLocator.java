// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.apache.fop.fonts.autodetect.FontFileFinder;
import org.apache.xmlgraphics.util.ClasspathResource;
import org.freeplane.core.util.LogUtils;

final class DirectoryFontFileLocator implements FontFileLocator {
    private final Supplier<Collection<URI>> files;
    private final Function<Path, String> postScriptName;
    private Map<String, Path> index;

    DirectoryFontFileLocator(Supplier<Collection<URI>> files, Function<Path, String> postScriptName) {
        this.files = files;
        this.postScriptName = postScriptName;
    }

    @Override
    public Optional<Path> locate(Font font) {
        if (index == null)
            index = buildIndex();
        return Optional.ofNullable(index.get(font.getPSName()));
    }

    private Map<String, Path> buildIndex() {
        Map<String, Path> paths = new HashMap<>();
        Set<Path> inspected = new HashSet<>();
        for (URI uri : files.get()) {
            if (uri == null || !"file".equalsIgnoreCase(uri.getScheme()) || uri.getFragment() != null)
                continue;
            try {
                Path file = Paths.get(uri).normalize();
                if (!inspected.add(file))
                    continue;
                String name = postScriptName.apply(file);
                if (name != null)
                    paths.put(name, paths.containsKey(name) ? null : file);
            } catch (IllegalArgumentException | SecurityException ignored) {
                continue;
            }
        }
        return paths;
    }

    static Collection<URI> installedFiles() {
        List<URI> files = new ArrayList<>();
        try {
            for (URL url : new FontFileFinder(null).find())
                addFile(files, url);
        } catch (IOException | RuntimeException failure) {
            LogUtils.warn(failure);
        }
        try {
            ClasspathResource resources = ClasspathResource.getInstance();
            for (String type : Arrays.asList("application/x-font", "application/x-font-truetype")) {
                for (Object resource : resources.listResourcesOfMimeType(type))
                    if (resource instanceof URL)
                        addFile(files, (URL) resource);
            }
        } catch (RuntimeException failure) {
            LogUtils.warn(failure);
        }
        addDirectories(files, property("os.name"), property("java.home"), property("user.home"), System::getenv);
        return files;
    }

    private static String property(String name) {
        try {
            return System.getProperty(name, "");
        } catch (SecurityException ignored) {
            return "";
        }
    }

    static void addDirectories(List<URI> files, String os, String runtime, String home, Function<String, String> env) {
        addDirectory(files, runtime, "lib/fonts");
        try {
            if (os.startsWith("Windows"))
                addDirectory(files, env.apply("LOCALAPPDATA"), "Microsoft/Windows/Fonts");
            else if (os.startsWith("Linux")) {
                String data = env.apply("XDG_DATA_HOME");
                if (data == null || data.isEmpty() || !Paths.get(data).isAbsolute())
                    addDirectory(files, home, ".local/share/fonts");
                else
                    addDirectory(files, data, "fonts");
            }
        } catch (IllegalArgumentException | SecurityException ignored) {
            return;
        }
    }

    private static void addDirectory(List<URI> files, String base, String relative) {
        if (base == null || base.isEmpty())
            return;
        try {
            Path directory = Paths.get(base).resolve(relative);
            if (directory.isAbsolute() && Files.isDirectory(directory) && Files.isReadable(directory)) {
                for (URL url : new FontFileFinder(null).find(directory.toFile()))
                    addFile(files, url);
            }
        } catch (IOException | RuntimeException failure) {
            LogUtils.warn(failure);
        }
    }

    private static void addFile(List<URI> files, URL url) {
        if (!"file".equalsIgnoreCase(url.getProtocol()))
            return;
        try {
            files.add(url.toURI());
        } catch (URISyntaxException ignored) {
            return;
        }
    }
}
