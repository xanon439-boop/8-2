// 生成无 speed 字段的旧格式流，和实际游戏类分开编译运行。
package age.of.civilizations2.jakowski.lukasz;
import java.io.*;

class Research {
    static class State implements Serializable {
        private static final long serialVersionUID = 1L;
        int lastTurn = 73;
    }
}

class Legacy {
    public static void main(String[] args) throws IOException {
        try (ObjectOutputStream stream = new ObjectOutputStream(new FileOutputStream(args[0]))) {
            stream.writeObject(new Research.State());
        }
    }
}
