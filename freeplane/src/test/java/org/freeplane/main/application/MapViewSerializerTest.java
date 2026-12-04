package org.freeplane.main.application;

import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URL;

import org.freeplane.features.map.MapController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.ui.IMapViewManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import net.infonode.docking.View;

public class MapViewSerializerTest {
    private final MapViewSerializer serializer = new MapViewSerializer();
    private Controller previousController;

    @Before
    public void setUp() {
        previousController = Controller.getCurrentController();
        final Controller controller = mock(Controller.class);
        final ModeController modeController = mock(ModeController.class);
        final MapController mapController = mock(MapController.class);
        final IMapViewManager mapViewManager = mock(IMapViewManager.class);
        when(controller.getModeController()).thenReturn(modeController);
        when(modeController.getMapController()).thenReturn(mapController);
        when(controller.getMapViewManager()).thenReturn(mapViewManager);
        Controller.setCurrentController(controller);
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void findsNetworkMapPlaceholderByFilePath() throws Exception {
        final URL savedNetworkUrl = new URL("file", "", "//localhost/freeplane-test/network.mm");
        final File networkMap = new File("//localhost/freeplane-test/network.mm");
        final View placeholder = readUnavailableMap(savedNetworkUrl);

        assertSame(placeholder, serializer.takePlaceholder(networkMap));
    }

    private View readUnavailableMap(URL url) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeBoolean(true);
            out.writeUTF(MModeController.MODENAME);
            out.writeObject(url);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return serializer.readView(in);
        }
    }
}
