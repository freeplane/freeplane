// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.apache.fop.fonts.autodetect.FontDirFinder;
import org.apache.fop.fonts.autodetect.MacFontDirFinder;
import org.apache.fop.fonts.autodetect.UnixFontDirFinder;
import org.apache.fop.fonts.autodetect.WindowsFontDirFinder;
import org.apache.xmlgraphics.util.ClasspathResource;
import org.freeplane.core.util.LogUtils;

final class DirectoryFontFileLocator implements FontFileLocator {
    private final Supplier<Collection<URI>> files;
    private final Function<Path, List<String>> postScriptNames;
    private Map<String, Path> index;

    DirectoryFontFileLocator(Supplier<Collection<URI>> files, Function<Path, List<String>> postScriptNames) {
        this.files = files;
        this.postScriptNames = postScriptNames;
    }

    @Override
    public Optional<LocatedFont> locate(Font font) {
        if (index == null)
            index = buildIndex();
        String name = font.getPSName();
        return Optional.ofNullable(index.get(name)).map(path -> new LocatedFont(path, name));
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
                for (String name : postScriptNames.apply(file))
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
            for (File root : systemDirectories(property("os.name")).find())
                collectFonts(files, root.toPath());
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

    private static FontDirFinder systemDirectories(String os) {
        if (os.startsWith("Windows"))
            return new WindowsFontDirFinder();
        if (os.startsWith("Mac"))
            return new MacFontDirFinder();
        return new UnixFontDirFinder();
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
            collectFonts(files, Paths.get(base).resolve(relative));
        } catch (IllegalArgumentException | SecurityException ignored) {
            return;
        }
    }

    private static void collectFonts(List<URI> files, Path root) {
        try {
            if (!root.isAbsolute() || !Files.isDirectory(root) || !Files.isReadable(root))
                return;
            Files.walkFileTree(root, EnumSet.of(FileVisitOption.FOLLOW_LINKS), Integer.MAX_VALUE,
                    new SimpleFileVisitor<Path>() {
                        @Override
                        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                            if (!directory.equals(root) && directory.getFileName().toString().startsWith("."))
                                return FileVisitResult.SKIP_SUBTREE;
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                            if (attributes.isRegularFile() && (name.endsWith(".ttf") || name.endsWith(".otf")
                                    || name.endsWith(".ttc") || name.endsWith(".otc")))
                                files.add(file.toUri());
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFileFailed(Path file, IOException error) {
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult postVisitDirectory(Path directory, IOException error) {
                            return FileVisitResult.CONTINUE;
                        }
                    });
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
