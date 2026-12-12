public final class VerifyCandidate {
    public static void main(String[] args) throws Exception {
        int ok = 0;
        int failed = 0;
        for (String name : args) {
            try {
                Class<?> type = Class.forName("age.of.civilizations2.jakowski.lukasz." + name, false, VerifyCandidate.class.getClassLoader());
                int methods = type.getDeclaredMethods().length;
                System.out.println("VERIFIED " + name + " (" + methods + " methods)");
                ok++;
            } catch (LinkageError | ClassNotFoundException e) {
                e.printStackTrace(System.out);
                failed++;
            }
        }
        System.out.println("Totals " + ok + " verified, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
