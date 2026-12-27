// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import org.apache.batik.bridge.BridgeContext;
import org.apache.fop.svg.PDFTranscoder;

final class PdfFontTranscoder extends PDFTranscoder {
    private final PdfExportFonts fonts;

    PdfFontTranscoder(PdfExportFonts fonts) {
        this.fonts = fonts;
    }

    @Override
    public BridgeContext createBridgeContext(String version) {
        fonts.verifyBindings(graphics.getFontInfo());
        return super.createBridgeContext(version);
    }
}
