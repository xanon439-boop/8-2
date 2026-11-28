package age.of.civilizations2.jakowski.lukasz;

import java.io.DataOutputStream;
import java.io.BufferedOutputStream;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 导出原始地图顶点。海省判定与 Province 构造方法一致。 */
public final class ExportTerrain393 {
    public static void main(String[] args) throws Exception {
        try (ZipFile archive = new ZipFile(args[0]);
             DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[1]))))) {
            List<? extends ZipEntry> entries = archive.stream()
                    .filter(e -> e.getName().matches("provinces/[0-9]+"))
                    .sorted(java.util.Comparator.comparingInt(e -> Integer.parseInt(e.getName().substring(10))))
                    .toList();
            out.writeInt(entries.size());
            for (ZipEntry entry : entries) {
                Province_GameData2 province;
                try (ObjectInputStream stream = new ObjectInputStream(archive.getInputStream(entry))) {
                    province = (Province_GameData2) stream.readObject();
                }
                List<?> xs = province.px(), ys = province.py();
                if (xs.size() != ys.size()) throw new IllegalArgumentException(entry.getName());
                out.writeInt(Integer.parseInt(entry.getName().substring(10)));
                out.writeBoolean(province.port() < -1);
                out.writeInt(xs.size());
                for (int i = 0; i < xs.size(); i++) {
                    out.writeInt(((Number) xs.get(i)).intValue());
                    out.writeInt(((Number) ys.get(i)).intValue());
                }
            }
        }
    }
}
