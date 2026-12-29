package org.freeplane.plugin.svg;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mockStatic;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import javax.swing.filechooser.FileFilter;

import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.mockito.MockedStatic;

final class SvgPluginTestInstallation {
    private SvgPluginTestInstallation() {
    }

    static Map<FileFilter, IExportEngine> installExports(DynamicSvgTestMap map) throws Exception {
        return installExports(map, Collections.emptyList());
    }

    static Map<FileFilter, IExportEngine> installExports(DynamicSvgTestMap map, List<String> replacementFamilies)
            throws Exception {
        CompletableFuture<List<String>> families = CompletableFuture.completedFuture(replacementFamilies);
        try (MockedStatic<SvgReplacementFontProperty> replacement = mockStatic(SvgReplacementFontProperty.class)) {
            replacement.when(() -> SvgReplacementFontProperty.creator(same(families))).thenCallRealMethod();
            replacement.when(() -> SvgReplacementFontProperty.register(any(OptionPanelBuilder.class), same(families)))
                    .thenCallRealMethod();
            replacement.when(() -> SvgReplacementFontProperty.register(any(OptionPanelBuilder.class)))
                    .thenAnswer(call -> {
                        SvgReplacementFontProperty.register(call.getArgument(0), families);
                        return null;
                    });
            return map.installExports(new Activator());
        }
    }
}
