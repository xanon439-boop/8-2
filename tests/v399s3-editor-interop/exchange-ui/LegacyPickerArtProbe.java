package age.of.civilizations2.jakowski.lukasz;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.IContentProvider;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

public final class LegacyPickerArtProbe {
    static final class Host extends Activity {
        ContentResolver resolver;
        @Override public ContentResolver getContentResolver() { return resolver; }
    }

    static final class TestContext extends ContextWrapper {
        TestContext() { super(null); }
        @Override public String getPackageName() { return "scenario.studio.test"; }
        @Override public String getOpPackageName() { return getPackageName(); }
        @Override public ApplicationInfo getApplicationInfo() {
            ApplicationInfo info = new ApplicationInfo();
            info.targetSdkVersion = 28;
            return info;
        }
    }

    static final class FileResolver extends ContentResolver {
        FileResolver() { super(new TestContext()); }
        @Override protected IContentProvider acquireProvider(Context context, String id) { return null; }
        @Override public boolean releaseProvider(IContentProvider provider) { return false; }
        @Override protected IContentProvider acquireUnstableProvider(Context context, String id) { return null; }
        @Override public boolean releaseUnstableProvider(IContentProvider provider) { return false; }
        @Override public void unstableProviderDied(IContentProvider provider) {}
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void checkChooserSuccessRoute(AndroidLinkHandler link, int code, Intent result) {
        try {
            check(link.handleActivityResult(code, Activity.RESULT_OK, result), "old chooser result escaped " + code);
        } catch (LinkageError withoutSystemServer) {
            // Standalone dalvikvm has no ActivityManager or native SystemProperties binding.
            boolean chooserRequestedPermission = Arrays.stream(withoutSystemServer.getStackTrace())
                .anyMatch(frame -> frame.getMethodName().equals("takePersistableUriPermission"));
            check(chooserRequestedPermission, "unexpected missing Android service " + withoutSystemServer);
        }
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
            new Class<?>[]{Application.class}, (proxy, method, arg) -> {
                if (method.getName().equals("postRunnable")) ((Runnable) arg[0]).run();
                if (method.getName().equals("error")) System.out.println(Arrays.toString(arg));
                return null;
            });
        Class<?> um = Class.forName("sun.misc.Unsafe");
        Field uf = um.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        Host host = (Host) um.getDeclaredMethod("allocateInstance", Class.class).invoke(uf.get(null), Host.class);
        host.resolver = new FileResolver();
        AndroidLinkHandler link = new AndroidLinkHandler(host);
        Field exportField = AndroidLinkHandler.class.getDeclaredField("studioExport");
        exportField.setAccessible(true);
        Object export = exportField.get(link);
        Method reserve = export.getClass().getDeclaredMethod("reserve", FileHandle.class, Runnable.class, Runnable.class);
        reserve.setAccessible(true);
        Field pending = export.getClass().getDeclaredField("pending");
        pending.setAccessible(true);

        byte[] content = {6, 5, 9, 6};
        File input = new File(args[0], "source.zip"), destination = new File(args[0], "destination.zip");
        FileHandle source = new FileHandle(input);
        source.writeBytes(content, false);
        Intent result = new Intent().setData(Uri.fromFile(destination));
        AtomicInteger success = new AtomicInteger(), error = new AtomicInteger();
        Object op = reserve.invoke(export, source, (Runnable) success::incrementAndGet, (Runnable) error::incrementAndGet);
        check(!link.handleActivityResult(775, Activity.RESULT_OK, result), "unknown result treated as output");
        check(link.handleActivityResult(0x6000, Activity.RESULT_OK, result), "studio result escaped its handler");
        checkChooserSuccessRoute(link, 1002, result);
        checkChooserSuccessRoute(link, 1003, result);
        check(pending.get(export) == op && !destination.exists(), "unrelated result wrote exported bytes");
        try {
            link.saveFileToDirectory(source, null, null);
            throw new AssertionError("busy exporter accepted a second operation");
        } catch (com.badlogic.gdx.utils.GdxRuntimeException expected) {
            check(pending.get(export) == op, "busy exporter replaced the active operation");
        }
        check(link.handleActivityResult(1001, Activity.RESULT_OK, result), "output result was not consumed");
        check(pending.get(export) == null && success.get() == 1 && error.get() == 0,
            "approved output did not clear pending and complete once");
        check(Arrays.equals(new FileHandle(destination).readBytes(), content), "approved output content wrong");
        check(link.handleActivityResult(1001, Activity.RESULT_OK, result), "duplicate output escaped");
        check(success.get() == 1 && error.get() == 0, "duplicate output dispatched a callback");
        destination.delete();
        reserve.invoke(export, source, (Runnable) success::incrementAndGet, (Runnable) error::incrementAndGet);
        check(link.handleActivityResult(1002, Activity.RESULT_CANCELED, null), "old file chooser cancel escaped");
        check(link.handleActivityResult(1003, Activity.RESULT_CANCELED, null), "old folder chooser cancel escaped");
        check(link.handleActivityResult(1001, Activity.RESULT_CANCELED, result), "output cancel escaped");
        check(pending.get(export) == null && success.get() == 1 && error.get() == 1 && !destination.exists(),
            "cancel wrote output or failed to release the pending reservation");
        AndroidLinkHandler unavailable = new AndroidLinkHandler(null);
        Object inaccessible = exportField.get(unavailable);
        try {
            unavailable.saveFileToDirectory(source, null, null);
            throw new AssertionError("unavailable chooser returned success");
        } catch (com.badlogic.gdx.utils.GdxRuntimeException expected) {
            check(pending.get(inaccessible) == null, "launcher failure left pending data");
        }
        System.out.println("PASS ART API28 native legacy output: 1001 copy, cancel and duplicate; 1002/1003 isolation; custom/unknown isolation; launch failure clear");
    }
}
