package android.content;

import java.io.File;

/** 测试替身：只提供 DefaultAndroidFiles 构造函数用到的两个方法（JVM 上没有真正的 Android 框架）。 */
public class ContextWrapper extends Context {
    public Context getBaseContext() {
        return this;
    }

    public File getFilesDir() {
        return new File("/tmp/aoc2-alias-probe/files");
    }

    public File getExternalFilesDir(String type) {
        return null;
    }
}
