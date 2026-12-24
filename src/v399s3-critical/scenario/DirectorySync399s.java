package age.of.civilizations2.jakowski.lukasz;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class DirectorySync399s {
    private DirectorySync399s() {}

    static void mkdirs(File requested) throws IOException {
        File directory = requested.getAbsoluteFile();
        if (directory.isDirectory()) return;
        File parent = directory.getParentFile();
        if (parent == null || directory.exists()) throw new IOException("无法创建目录 " + directory);
        mkdirs(parent);
        if (!directory.mkdir() && !directory.isDirectory()) throw new IOException("无法创建目录 " + directory);
        sync(parent);
    }

    static void sync(File directory) throws IOException {
        Class<?> androidOs = androidOs();
        if (androidOs == null && !System.getProperty("java.vm.name", "").equals("Dalvik")) {
            DesktopSync.sync(directory);
            return;
        }
        try {
            if (androidOs != null) {
                syncWithOs(androidOs, "android.system.OsConstants", null, directory);
            } else {
                // Android 19–20 had the same directory operations in its libcore OS interface.
                Class<?> libcore = Class.forName("libcore.io.Libcore");
                syncWithOs(Class.forName("libcore.io.Os"), "libcore.io.OsConstants",
                        libcore.getField("os").get(null), directory);
            }
        } catch (InvocationTargetException failure) {
            throw new IOException("无法同步目录 " + directory, failure.getCause());
        } catch (ReflectiveOperationException | RuntimeException failure) {
            throw new IOException("无法同步目录 " + directory, failure);
        }
    }

    private static Class<?> androidOs() {
        try {
            return Class.forName("android.system.Os");
        } catch (ClassNotFoundException unavailable) {
            return null;
        }
    }

    private static void syncWithOs(Class<?> os, String constantsName, Object receiver, File directory)
            throws ReflectiveOperationException {
        Class<?> constants = Class.forName(constantsName);
        int flags = constants.getField("O_RDONLY").getInt(null) | constants.getField("O_DIRECTORY").getInt(null);
        Method open = os.getMethod("open", String.class, int.class, int.class);
        Method close = os.getMethod("close", FileDescriptor.class);
        Method sync = os.getMethod("fsync", FileDescriptor.class);
        FileDescriptor fd = (FileDescriptor) open.invoke(receiver, directory.getPath(), flags, 0);
        try {
            sync.invoke(receiver, fd);
        } finally {
            close.invoke(receiver, fd);
        }
    }

    private static final class DesktopSync {
        static void sync(File directory) throws IOException {
            try (java.nio.channels.FileChannel channel = java.nio.channels.FileChannel.open(
                    directory.toPath(), java.nio.file.StandardOpenOption.READ)) {
                channel.force(true);
            } catch (IOException | UnsupportedOperationException failure) {
                throw new IOException("无法同步目录 " + directory, failure);
            }
        }
    }
}
