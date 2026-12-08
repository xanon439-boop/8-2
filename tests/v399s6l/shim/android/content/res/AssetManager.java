package android.content.res;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 测试替身：内存里的 assets（路径 -> 字节），open/list 的行为与 Android 一致（缺文件抛 FileNotFoundException）。 */
public class AssetManager {
    public final Map<String, byte[]> files = new TreeMap<String, byte[]>();

    public InputStream open(String path) throws IOException {
        byte[] data = files.get(path);
        if (data == null) {
            throw new FileNotFoundException(path);
        }
        return new ByteArrayInputStream(data);
    }

    /** 压缩资源在真机上也会抛 IOException，AndroidFileHandle.length 会回退到默认长度。 */
    public AssetFileDescriptor openFd(String path) throws IOException {
        throw new FileNotFoundException(path);
    }

    public String[] list(String path) throws IOException {
        String prefix = path.isEmpty() || path.endsWith("/") ? path : path + "/";
        List<String> names = new ArrayList<String>();
        for (String name : files.keySet()) {
            if (name.startsWith(prefix)) {
                String rest = name.substring(prefix.length());
                int slash = rest.indexOf('/');
                String child = slash < 0 ? rest : rest.substring(0, slash);
                if (!child.isEmpty() && !names.contains(child)) {
                    names.add(child);
                }
            }
        }
        return names.toArray(new String[0]);
    }
}
