package age.of.civilizations2.jakowski.lukasz;
import java.nio.file.*;
import java.util.*;
public final class TreeProbe {
    public static void main(String[] args) throws Exception {
        StringBuilder source=new StringBuilder();
        for (String s:Files.readAllLines(Path.of(args[0]))) if (!s.trim().startsWith("//")) source.append(s).append("\n");
        Map data=(Map)FocusTrees.parseConfig(source.toString());
        Map<String,List<FocusTrees.Node>> result=new LinkedHashMap<>();
        FocusTrees.build399s((Map)data.get("trees"),result);
        for(var tree:result.entrySet()) {
            Set<String> original=new HashSet<>(),computed=new HashSet<>();
            for(var node:tree.getValue()){
                original.add(node.col+","+node.row);
                computed.add(node.autoCol+","+node.autoRow);
            }
            System.out.printf("%s size=%d rawDuplicates=%d afterLayout=%d%n",tree.getKey(),tree.getValue().size(),tree.getValue().size()-original.size(),tree.getValue().size()-computed.size());
        }
    }
}
