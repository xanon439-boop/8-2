import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import java.util.List;

public class Weave implements Opcodes {
    private static final String PREFIX = "age/of/civilizations2/jakowski/lukasz/";
    private static final String FIXTURE = PREFIX + "TransportRegression";

    private static void redirect(ClassNode type, String name, String signature, String fixture) {
        MethodNode method = type.methods.stream()
            .filter(candidate -> candidate.name.equals(name) && candidate.desc.equals(signature))
            .findFirst().orElseThrow();
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        int slot = (method.access & ACC_STATIC) == 0 ? 1 : 0;
        for (Type argument : Type.getArgumentTypes(signature)) {
            method.instructions.add(new VarInsnNode(argument.getOpcode(ILOAD), slot));
            slot += argument.getSize();
        }
        method.instructions.add(new MethodInsnNode(INVOKESTATIC, FIXTURE, fixture, signature, false));
        method.instructions.add(new InsnNode(Type.getReturnType(signature).getOpcode(IRETURN)));
    }

    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            for (String name : new String[]{"FrontlineRules", "NavalRules", "NavalIndustry",
                    "CampaignTrade", "RetreatRoutes", "HarborRoutes", "HarborRoutes$Graph",
                    "SupplyRules", "TurnRecovery", "CombatCheckpoint", "ArmyIndex371", "FuelOperations", "CountryControl", "NavalSettlement", "PhaseClock380h", "SystemEvents", "DivisionRuntime", "FieldTouch"}) {
                String member = PREFIX + name + ".class";
                var node = new ClassNode();
                try (var stream = jar.getInputStream(jar.getEntry(member))) {
                    new ClassReader(stream).accept(node, 0);
                }
                String game = "L" + PREFIX + "Game;";
                String navy = "L" + PREFIX + "NavalRules$SavedState;";
                String army = "L" + PREFIX + "DivisionModel$State;";
                String unit = "L" + PREFIX + "DivisionModel$Division;";
                String graph = "L" + PREFIX + "HarborRoutes$Graph;";
                switch (name) {
                    case "FrontlineRules" -> {
                        redirect(node, "valid", "(I)Z", "valid");
                        redirect(node, "province", "(I)L" + PREFIX + "Province;", "province");
                    }
                    case "NavalRules" -> {
                        redirect(node, "state", "(I)" + navy, "navy");
                        redirect(node, "ensureZones", "()V", "noop");
                        redirect(node, "allZones", "()Ljava/util/List;", "noZones");
                    }
                    case "NavalIndustry" -> {
                        redirect(node, "hasPort", "(I)Z", "hasPort");
                        redirect(node, "operationalDocks", "(I" + navy + ")I", "docks");
                        redirect(node, "transportDocks", "(I" + navy + "III)I", "transportDocks");
                        redirect(node, "workingLines", "(I" + navy + "III)[I", "workingLines");
                    }
                    case "DivisionRuntime" -> {
                        redirect(node, "active", "(I)Z", "valid");
                        redirect(node, "state", "(I)" + army, "army");
                        redirect(node, "project", "(I)V", "project");
                    }
                    case "CampaignTrade" -> {
                        redirect(node, "current323", "(I)L" + PREFIX + "CampaignTrade$Result;", "trade");
                        redirect(node, "usedTransports", "(I)I", "tradeShips");
                    }
                    case "RetreatRoutes" -> redirect(node, "toPorts", "(I)[I", "toPorts");
                    case "HarborRoutes" -> redirect(node, "graph", "(" + game + ")" + graph, "graph");
                    case "HarborRoutes$Graph" -> redirect(node, "toCoasts", "(ILjava/util/function/IntPredicate;)[I", "toCoasts");
                    case "SupplyRules" -> redirect(node, "invalidateMaritime", "()V", "noop");
                    case "TurnRecovery" -> {
                        redirect(node, "failed", "(Ljava/lang/RuntimeException;)V", "failed");
                        for (String method : List.of("begin", "retryTransactions", "retryBattleRecords", "persist")) {
                            redirect(node, method, "()V", "noop");
                        }
                    }
                    case "NavalSettlement" -> redirect(node, "advance", "(L" + PREFIX + "NavalSettlement$Blocked;)V", "navalAdvance");
                    case "PhaseClock380h" -> {
                        for (String method : List.of("begin", "maintenanceDone", "combatDone", "diplomacyDone",
                                "navyDone", "marchesDone", "plansDone", "end")) {
                            redirect(node, method, "()V", "noop");
                        }
                    }
                    case "SystemEvents" -> redirect(node, "log", "(Ljava/lang/String;)V", "noLog");
                    case "FieldTouch" -> redirect(node, "note", "(Ljava/lang/String;)V", "noLog");
                    case "CombatCheckpoint" ->
                        redirect(node, "retreat", "(" + army + unit + "I)L" + PREFIX + "CombatCheckpoint;", "checkpoint");
                    case "ArmyIndex371" -> redirect(node, "moved", "(" + unit + ")V", "moved");
                    case "CountryControl" -> redirect(node, "player", "(I)I", "player");
                    case "FuelOperations" ->
                        redirect(node, "phasePaid", "(" + army + "L" + PREFIX + "ReleaseState$Work;I)Z", "phasePaid");
                    default -> throw new AssertionError(name);
                }
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                Files.write(Path.of(args[1]).resolve(member), writer.toByteArray());
            }
        }
    }
}
