package org.freeplane.main.application;

import java.awt.Window;

import org.freeplane.core.util.Compat;
import org.freeplane.core.util.LogUtils;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Guid;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

class WindowsTaskbarIdentity {
    private static final String APP_USER_MODEL_FORMAT_ID = "{9F4C2855-9F79-4B39-A8D0-E1D42DE1D5F3}";
    private static final int RELAUNCH_COMMAND_ID = 2;
    private static final int RELAUNCH_ICON_RESOURCE_ID = 3;
    private static final int RELAUNCH_DISPLAY_NAME_ID = 4;
    private static final int APPLICATION_ID_ID = 5;
    private static final String PROPERTY_STORE_INTERFACE_ID = "{886D8EEB-8CF2-4446-8D02-CDBA1DBDCF99}";
    private static final short VARIANT_TYPE_WIDE_STRING = 31;
    private static final int SET_VALUE_SLOT = 6;
    private static final int COMMIT_SLOT = 7;
    private static final int RELEASE_SLOT = 2;
    private static final int PROPERTY_KEY_SIZE = 20;
    private static final int PROPERTY_VARIANT_SIZE = 24;
    private static final int PROPERTY_VARIANT_VALUE_OFFSET = 8;

    static void installProcessIdentity() {
        final TaskbarIdentity identity = currentIdentity();
        if (identity == null) {
            return;
        }
        try {
            Shell32Library.INSTANCE.SetCurrentProcessExplicitAppUserModelID(new WString(TaskbarIdentity.APPLICATION_ID));
        }
        catch (Throwable e) {
            LogUtils.warn("Failed to set the application user model id", e);
        }
    }

    static void applyTo(Window window) {
        final TaskbarIdentity identity = currentIdentity();
        if (identity == null) {
            return;
        }
        try {
            final PointerByReference storeReference = new PointerByReference();
            final Guid.GUID propertyStoreInterface = new Guid.GUID(PROPERTY_STORE_INTERFACE_ID);
            final int result = Shell32Library.INSTANCE.SHGetPropertyStoreForWindow(
                new Pointer(Native.getWindowID(window)), propertyStoreInterface, storeReference);
            final Pointer store = storeReference.getValue();
            if (result != 0 || store == null) {
                return;
            }
            try {
                setString(store, APPLICATION_ID_ID, TaskbarIdentity.APPLICATION_ID);
                setString(store, RELAUNCH_COMMAND_ID, identity.relaunchCommand());
                setString(store, RELAUNCH_ICON_RESOURCE_ID, identity.relaunchIconResource());
                setString(store, RELAUNCH_DISPLAY_NAME_ID, TaskbarIdentity.DISPLAY_NAME);
                call(store, COMMIT_SLOT);
            }
            finally {
                call(store, RELEASE_SLOT);
            }
        }
        catch (Throwable e) {
            LogUtils.warn("Failed to set the taskbar identity of the window", e);
        }
    }

    private static TaskbarIdentity currentIdentity() {
        return Compat.isWindowsOS()
                ? TaskbarIdentity.fromLauncherProperty(System.getProperty(TaskbarIdentity.LAUNCHER_PROPERTY))
                : null;
    }

    private static void setString(Pointer store, int propertyId, String value) {
        final Guid.GUID formatId = new Guid.GUID(APP_USER_MODEL_FORMAT_ID);
        formatId.write();
        final Memory key = new Memory(PROPERTY_KEY_SIZE);
        key.write(0, formatId.getPointer().getByteArray(0, 16), 0, 16);
        key.setInt(16, propertyId);
        final Memory text = new Memory((value.length() + 1L) * 2);
        text.setWideString(0, value);
        final Memory variant = new Memory(PROPERTY_VARIANT_SIZE);
        variant.clear();
        variant.setShort(0, VARIANT_TYPE_WIDE_STRING);
        variant.setPointer(PROPERTY_VARIANT_VALUE_OFFSET, text);
        call(store, SET_VALUE_SLOT, key, variant);
    }

    private static int call(Pointer comObject, int slot, Object... arguments) {
        final Pointer virtualTable = comObject.getPointer(0);
        final Function function = Function.getFunction(
            virtualTable.getPointer((long) slot * Native.POINTER_SIZE), Function.ALT_CONVENTION);
        final Object[] allArguments = new Object[arguments.length + 1];
        allArguments[0] = comObject;
        System.arraycopy(arguments, 0, allArguments, 1, arguments.length);
        return function.invokeInt(allArguments);
    }

    private interface Shell32Library extends StdCallLibrary {
        Shell32Library INSTANCE = Native.load("shell32", Shell32Library.class);

        int SetCurrentProcessExplicitAppUserModelID(WString applicationId);

        int SHGetPropertyStoreForWindow(Pointer window, Guid.GUID interfaceId, PointerByReference store);
    }
}
