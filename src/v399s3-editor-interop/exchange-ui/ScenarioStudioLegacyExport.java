package age.of.civilizations2.jakowski.lukasz;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

final class ScenarioStudioLegacyExport {
    private static final int REQUEST = 1001;
    private final Activity host;
    private Pending pending;

    ScenarioStudioLegacyExport(Activity host) {
        this.host = host;
    }

    void save(FileHandle source, Runnable success, Runnable error, String mime) {
        if (source == null) throw new GdxRuntimeException("没有可导出的文件");
        Pending operation = reserve(source, success, error);
        try {
            host.runOnUiThread(() -> launch(operation, mime));
        } catch (RuntimeException failure) {
            clear(operation);
            throw new GdxRuntimeException("不能打开保存文件选择器", failure);
        }
    }

    private void launch(Pending operation, String mime) {
        try {
            if (host.isFinishing() || host.isDestroyed()) {
                throw new IllegalStateException("Android 文件选择器暂不可用");
            }
            Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            picker.addCategory(Intent.CATEGORY_OPENABLE);
            picker.setType(mime);
            picker.putExtra(Intent.EXTRA_TITLE, operation.source.name());
            host.startActivityForResult(picker, REQUEST);
        } catch (RuntimeException failure) {
            clear(operation);
            if (Gdx.app != null) Gdx.app.error("AndroidLinkHandle", "不能打开保存文件选择器", failure);
            post(operation.error);
        }
    }

    private synchronized Pending reserve(FileHandle source, Runnable success, Runnable error) {
        if (pending != null) throw new GdxRuntimeException("已有导出正在处理");
        pending = new Pending(source, success, error);
        return pending;
    }

    void handle(int status, Intent data) {
        Pending operation = claim();
        if (operation == null) return;
        Runnable callback = operation.error;
        try {
            if (status == Activity.RESULT_OK && data != null) {
                Uri where = data.getData();
                if (where != null) {
                    try (InputStream input = operation.source.read();
                         OutputStream output = host.getContentResolver().openOutputStream(where)) {
                        if (output == null) throw new IOException("无法打开输出流");
                        byte[] buffer = new byte[32768];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    callback = operation.success;
                }
            }
        } catch (IOException | RuntimeException failure) {
            if (Gdx.app != null) Gdx.app.error("AndroidLinkHandle", "文件保存失败", failure);
        } finally {
            clear(operation);
        }
        post(callback);
    }

    private static void post(Runnable callback) {
        Application app = Gdx.app;
        if (app != null && callback != null) app.postRunnable(callback);
    }

    private synchronized Pending claim() {
        if (pending == null || pending.handled) return null;
        pending.handled = true;
        return pending;
    }

    private synchronized void clear(Pending operation) {
        if (pending == operation) pending = null;
    }

    private static final class Pending {
        final FileHandle source;
        final Runnable success;
        final Runnable error;
        boolean handled;

        Pending(FileHandle source, Runnable success, Runnable error) {
            this.source = source;
            this.success = success;
            this.error = error;
        }
    }
}
