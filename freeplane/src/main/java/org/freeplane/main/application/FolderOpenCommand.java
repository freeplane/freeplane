package org.freeplane.main.application;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

class FolderOpenCommand {
    static final String PATH_PLACEHOLDER = "{path}";
    static final String MAP_PATH_PLACEHOLDER = "{mapPath}";
    static final String MAP_NAME_PLACEHOLDER = "{mapName}";
    static final String MAP_BASE_NAME_PLACEHOLDER = "{mapBaseName}";

    private final String template;

    FolderOpenCommand(String template) {
        this.template = template == null ? "" : template.trim();
    }

    boolean isDefined() {
        return !template.isEmpty();
    }

    boolean usesMapVariables() {
        return template.contains(MAP_PATH_PLACEHOLDER)
                || template.contains(MAP_NAME_PLACEHOLDER)
                || template.contains(MAP_BASE_NAME_PLACEHOLDER);
    }

    String[] commandFor(String folderPath, File mapFile) {
        if (usesMapVariables() && mapFile == null) {
            return null;
        }
        final List<String> arguments = new ArrayList<String>();
        final StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasArgument = false;
        for (int i = 0; i < template.length(); i++) {
            final char c = template.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
                hasArgument = true;
            }
            else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasArgument) {
                    arguments.add(current.toString());
                    current.setLength(0);
                    hasArgument = false;
                }
            }
            else {
                current.append(c);
                hasArgument = true;
            }
        }
        if (hasArgument) {
            arguments.add(current.toString());
        }
        final String[] command = new String[arguments.size()];
        for (int i = 0; i < command.length; i++) {
            command[i] = expand(arguments.get(i), folderPath, mapFile);
        }
        return command;
    }

    private static String expand(String argument, String folderPath, File mapFile) {
        String expanded = argument.replace(PATH_PLACEHOLDER, folderPath);
        if (mapFile != null) {
            final String mapName = mapFile.getName();
            final int extensionIndex = mapName.lastIndexOf('.');
            final String mapBaseName = extensionIndex > 0 ? mapName.substring(0, extensionIndex) : mapName;
            expanded = expanded
                .replace(MAP_PATH_PLACEHOLDER, mapFile.getAbsolutePath())
                .replace(MAP_NAME_PLACEHOLDER, mapName)
                .replace(MAP_BASE_NAME_PLACEHOLDER, mapBaseName);
        }
        return expanded;
    }
}
