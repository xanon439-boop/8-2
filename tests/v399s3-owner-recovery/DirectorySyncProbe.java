package age.of.civilizations2.jakowski.lukasz;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;

public final class DirectorySyncProbe {
    public static class PublicConstants {
        public static final int O_RDONLY = 0;
        public static boolean S_ISDIR(int mode) { return mode == 040000; }
    }

    public static final class LegacyConstants extends PublicConstants {
        public static final int O_DIRECTORY = 64;
    }

    public static final class Stat {
        public final int st_mode;
        Stat(int mode) { st_mode = mode; }
    }

    public static final class Os {
        final FileDescriptor descriptor = new FileDescriptor();
        int flags = -1;
        int mode = 040000;
        int checked;
        int synced;
        int closed;
        boolean statFailure;
        boolean closeFailure;

        public FileDescriptor open(String path, int flags, int mode) {
            this.flags = flags;
            return descriptor;
        }

        public Stat fstat(FileDescriptor fd) throws IOException {
            check(fd == descriptor, "fstat did not use the opened descriptor");
            checked++;
            if (statFailure) throw new IOException("stat failed");
            return new Stat(mode);
        }

        public void fsync(FileDescriptor fd) {
            check(fd == descriptor, "fsync did not use the opened descriptor");
            synced++;
        }

        public void close(FileDescriptor fd) throws IOException {
            check(fd == descriptor, "close did not use the opened descriptor");
            closed++;
            if (closeFailure) throw new IOException("close failed");
        }
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void sync(Os os, boolean android) throws Throwable {
        var method = DirectorySync399s.class.getDeclaredMethod("syncWithOs",
                Class.class, String.class, Object.class, File.class, boolean.class);
        method.setAccessible(true);
        try {
            method.invoke(null, Os.class, (android ? PublicConstants.class : LegacyConstants.class).getName(),
                    os, new File("fixture"), android);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    public static void main(String[] args) throws Throwable {
        var android = new Os();
        sync(android, true);
        check(android.flags == PublicConstants.O_RDONLY && android.checked == 1
                        && android.synced == 1 && android.closed == 1,
                "public Android should check the opened directory and sync it without O_DIRECTORY");

        var file = new Os();
        file.mode = 0100000;
        try {
            sync(file, true);
            throw new AssertionError("regular file accepted instead of directory");
        } catch (IOException error) {
            check(error.getMessage().contains("不是目录"), "unexpected ordinary file diagnostic");
        }
        check(file.checked == 1 && file.synced == 0 && file.closed == 1, "regular-file descriptor was leaked or synced");

        var failing = new Os();
        failing.statFailure = true;
        failing.closeFailure = true;
        try {
            sync(failing, true);
            throw new AssertionError("fstat failure swallowed");
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            check(cause.getMessage().equals("stat failed") && cause.getSuppressed().length == 1
                            && cause.getSuppressed()[0].getCause().getMessage().equals("close failed"),
                    "original fstat failure and suppressed close failure must both be retained");
        }
        check(failing.synced == 0 && failing.closed == 1, "fstat failure leaked the descriptor or entered fsync");

        var legacy = new Os();
        sync(legacy, false);
        check(legacy.flags == (LegacyConstants.O_RDONLY | LegacyConstants.O_DIRECTORY)
                        && legacy.checked == 0 && legacy.synced == 1 && legacy.closed == 1,
                "legacy libcore uses its existing O_DIRECTORY path");
        System.out.println("PASS actual sync implementation with modeled public Android, file refusal, exception closure and libcore path");
    }
}
