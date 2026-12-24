package age.of.civilizations2.jakowski.lukasz;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;

final class ScenarioStudioAndroid {
    // AndroidLinkHandler already owns 1001, 1002 and 1003. Codes are never reused in-process.
    private static final int FIRST_REQUEST = 0x6000;
    private static final int LAST_REQUEST = 0x7fff;
    private static final long ZIP_LIMIT = 128L * 1024 * 1024;
    private static volatile WeakReference<Activity> activity = new WeakReference<>(null);
    private static int nextRequest = FIRST_REQUEST;
    private static Pending active;

    private ScenarioStudioAndroid() {}

    static synchronized void attach(Activity replacement) {
        if (activity.get() != replacement) active = null;
        activity = new WeakReference<>(replacement);
    }

    static void show(ScenarioStudioUi.Selection selection) {
        Activity host = activity.get();
        if (host == null || host.isFinishing() || host.isDestroyed()) {
            throw new IllegalStateException("Android 文件选择器暂不可用");
        }
        host.runOnUiThread(() -> {
            if (activity.get() != host || host.isFinishing() || host.isDestroyed()) return;
            try {
                new AlertDialog.Builder(host).setTitle("剧本交换 · " + selection.tag)
                        .setItems(new String[] {"导出给制作台", "导入制作台修改", "普通导出"},
                                (dialog, picked) -> selection.app.postRunnable(() -> {
                                    if (picked == 0) ScenarioStudioUi.export(selection);
                                    if (picked == 1 && ScenarioStudioUi.confirm(selection)) request(host, selection);
                                    if (picked == 2) ScenarioStudioUi.legacy(selection);
                                }))
                        .setNegativeButton("取消", null).show();
            } catch (RuntimeException failure) {
                selection.app.postRunnable(() -> ScenarioStudioUi.report("制作台交换未能打开", failure));
            }
        });
    }

    private static void request(Activity host, ScenarioStudioUi.Selection selection) {
        host.runOnUiThread(() -> {
            Pending pending = null;
            try {
                if (activity.get() != host || host.isFinishing() || host.isDestroyed()) {
                    throw new IllegalStateException("Android 文件选择器暂不可用");
                }
                pending = begin(host, selection);
                Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                picker.addCategory(Intent.CATEGORY_OPENABLE);
                picker.setType("application/zip");
                picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                host.startActivityForResult(picker, pending.code);
            } catch (RuntimeException failure) {
                finish(pending);
                selection.app.postRunnable(() -> ScenarioStudioUi.report("未能打开制作台 ZIP 选择器", failure));
            }
        });
    }

    private static synchronized Pending begin(Activity host, ScenarioStudioUi.Selection selection) {
        if (active != null) throw new IllegalStateException("已有正在处理的制作台导入");
        if (nextRequest > LAST_REQUEST) throw new IllegalStateException("请重启应用后继续导入");
        active = new Pending(host, selection, nextRequest++);
        return active;
    }

    static boolean handleResult(Activity host, int code, int status, Intent data) {
        if (code < FIRST_REQUEST || code > LAST_REQUEST) return false;
        Pending pending = acceptResult(host, code);
        if (pending == null) return true;
        if (status != Activity.RESULT_OK || data == null) {
            cancel(pending);
            return true;
        }
        final Uri document;
        try {
            document = data.getData();
        } catch (RuntimeException failure) {
            finish(pending);
            pending.selection.app.postRunnable(() -> ScenarioStudioUi.report("无法打开制作台 ZIP", failure));
            return true;
        }
        if (document == null) {
            cancel(pending);
            return true;
        }
        pending.selection.app.postRunnable(() -> {
            if (!isActive(pending) || !ScenarioStudioUi.confirm(pending.selection)) {
                finish(pending);
                return;
            }
            new Thread(() -> readDocument(pending, document), "ScenarioStudioImport").start();
        });
        return true;
    }

    private static void cancel(Pending pending) {
        finish(pending);
        pending.selection.app.postRunnable(() -> ScenarioStudioUi.notifyUser("已取消制作台导入"));
    }

    private static synchronized Pending acceptResult(Activity host, int code) {
        if (active == null || active.host != host || active.code != code || active.resultReceived) return null;
        active.resultReceived = true;
        return active;
    }

    private static void readDocument(Pending pending, Uri document) {
        File staging = null;
        try {
            staging = File.createTempFile("aoc2-studio-", ".zip", pending.host.getCacheDir());
            try (InputStream stream = pending.host.getContentResolver().openInputStream(document);
                 FileOutputStream output = new FileOutputStream(staging)) {
                if (stream == null) throw new IOException("所选 ZIP 无法打开");
                byte[] buffer = new byte[32768];
                long size = 0;
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    size += count;
                    if (size > ZIP_LIMIT) throw new IOException("制作台 ZIP 超过 128 MiB");
                    output.write(buffer, 0, count);
                }
            }
            File ready = staging;
            pending.selection.app.postRunnable(() -> {
                try {
                    if (isActive(pending)) ScenarioStudioUi.apply(pending.selection, ready);
                } finally {
                    ready.delete();
                    finish(pending);
                }
            });
        } catch (IOException | RuntimeException failure) {
            if (staging != null) staging.delete();
            finish(pending);
            pending.selection.app.postRunnable(() -> ScenarioStudioUi.report("无法读取制作台 ZIP", failure));
        }
    }

    private static synchronized boolean isActive(Pending pending) {
        return active == pending;
    }

    private static synchronized void finish(Pending pending) {
        if (active == pending) active = null;
    }

    private static final class Pending {
        final Activity host;
        final ScenarioStudioUi.Selection selection;
        final int code;
        boolean resultReceived;

        Pending(Activity host, ScenarioStudioUi.Selection selection, int code) {
            this.host = host;
            this.selection = selection;
            this.code = code;
        }
    }
}
