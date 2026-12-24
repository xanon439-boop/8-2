import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class ReceiptRoundTrip {
    private static final String PACKAGE = "age.of.civilizations2.jakowski.lukasz.";
    private static final String RESERVE = "reservedExport399s";
    private static final int[] FROZEN = {23, 0, 8, 1, 0, 2};

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static <T> Constructor<T> constructor(Class<T> type, Class<?>... params) throws ReflectiveOperationException {
        var constructor = type.getDeclaredConstructor(params);
        constructor.setAccessible(true);
        return constructor;
    }

    private static Method method(Class<?> type, String name, Class<?>... params) throws ReflectiveOperationException {
        var method = type.getDeclaredMethod(name, params);
        method.setAccessible(true);
        return method;
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void mainReceipt(Class<?> resultType, Object result) throws Exception {
        check(field(resultType, "turn").getInt(result) == 411, "turn changed in serialized result");
        check(((int[]) field(resultType, "domestic").get(result))[0] == 63, "gross output changed in serialized result");
        check(((int[]) field(resultType, "exports").get(result))[0] == 8, "shipment changed in serialized result");
        check(((int[]) field(resultType, "imports").get(result))[1] == 7, "import changed in serialized result");
    }

    private static void checkInvalidLedger(Class<?> resultType, Field ledger) throws Exception {
        for (Map<?, ?> malformed : java.util.List.of(Map.of("SUB", -1L), Map.of("", 4L), Map.of("SUB", 4), Map.of("SUB", Long.MAX_VALUE))) {
            Object invalid = constructor(resultType, int.class).newInstance(411);
            ledger.set(invalid, new HashMap<>(malformed));
            var bytes = new ByteArrayOutputStream();
            try (var output = new ObjectOutputStream(bytes)) {
                output.writeObject(invalid);
            }
            try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                input.readObject();
                throw new AssertionError("malformed subject ledger was accepted " + malformed);
            } catch (InvalidObjectException expected) {
                check(expected.getMessage().contains("装运量"), "malformed ledger did not reach dedicated validation");
            }
        }
        System.out.println("Four malformed subject ledgers rejected, normal round-trip unaffected");
    }

    private static void budget(String[] args, boolean candidate) throws Exception {
        Class<?> countryType = Class.forName(PACKAGE + "IndustryRules$Country");
        check(ObjectStreamClass.lookup(countryType).getSerialVersionUID() == 1, "country UID changed");
        Field budget = candidate ? field(countryType, "autoImportBudgetPlusOne399s") : null;
        var path = Path.of(args[2] + ".country");
        if (args[0].equals("write")) {
            Object country = constructor(countryType).newInstance();
            field(countryType, "tradeNoAuto324").setInt(country, 5);
            field(countryType, "tradeLaw341").setInt(country, 2);
            if (budget != null) budget.setInt(country, 8);
            try (var stream = new ObjectOutputStream(Files.newOutputStream(path))) {
                stream.writeObject(country);
            }
        } else {
            Object country;
            try (var stream = new ObjectInputStream(Files.newInputStream(path))) {
                country = countryType.cast(stream.readObject());
            }
            check(field(countryType, "tradeNoAuto324").getInt(country) == 5, "existing automation settings changed after load");
            check(field(countryType, "tradeLaw341").getInt(country) == 2, "existing trade law changed after load");
            if (budget != null) {
                int expected = args[3].equals("legacy") ? 0 : 8;
                check(budget.getInt(country) == expected, "automatic trade budget did not preserve old/default or new value");
            }
        }
        System.out.println("Country budget " + String.join(" ", args) + " passed");
    }

    public static void main(String[] args) throws Exception {
        var resultType = Class.forName(PACKAGE + "CampaignTrade$Result");
        var receiptType = Class.forName(PACKAGE + "IndustrySettlement$Receipt");
        check(ObjectStreamClass.lookup(resultType).getSerialVersionUID() == 1, "result UID changed");
        check(ObjectStreamClass.lookup(receiptType).getSerialVersionUID() == 1, "receipt UID changed");
        boolean candidate = args[1].equals("candidate");
        var reserve = candidate ? field(resultType, RESERVE) : null;
        var convoyBonus = candidate && Boolean.getBoolean("verifyConvoyBonus") ? field(resultType, "convoyOutputBonus") : null;
        var subjectPacked = candidate && Boolean.getBoolean("verifySubjectPacked") ? field(resultType, "subjectPacked399s") : null;
        var path = Path.of(args[2]);
        if (args[0].equals("write")) {
            Object result = constructor(resultType, int.class).newInstance(411);
            ((int[]) field(resultType, "domestic").get(result))[0] = 63;
            ((int[]) field(resultType, "exports").get(result))[0] = 8;
            ((int[]) field(resultType, "imports").get(result))[1] = 7;
            if (reserve != null) reserve.set(result, FROZEN.clone());
            if (convoyBonus != null) convoyBonus.setDouble(result, 0.15);
            if (subjectPacked != null) subjectPacked.set(result, new HashMap<>(Map.of("SUB", 31L)));
            Object receipt = constructor(receiptType, resultType).newInstance(result);
            field(receiptType, "consumerUsed").setDouble(receipt, 19.5);
            try (var stream = new ObjectOutputStream(Files.newOutputStream(path))) {
                stream.writeObject(receipt);
            }
        } else {
            Object receipt;
            try (var stream = new ObjectInputStream(Files.newInputStream(path))) {
                receipt = receiptType.cast(stream.readObject());
            }
            check(field(receiptType, "consumerUsed").getDouble(receipt) == 19.5, "receipt auxiliary field changed");
            Object result = field(receiptType, "materials").get(receipt);
            mainReceipt(resultType, result);
            boolean legacy = args[3].equals("legacy");
            double stocked = (Double) method(resultType, "stocked", int.class).invoke(result, 0);
            double expectedStock = candidate && !legacy ? 40.0 : 55.0;
            check(stocked == expectedStock, "settled domestic stock changed after load");
            if (convoyBonus != null) {
                double expected = legacy ? 0.0 : 0.15;
                check(convoyBonus.getDouble(result) == expected, "settled convoy multiplier changed after load");
                Object copy = method(resultType, "copyForExports").invoke(result);
                check(convoyBonus.getDouble(copy) == expected, "export copy lost settled convoy multiplier");
            }
            if (subjectPacked != null) {
                Object expected = legacy ? null : Map.of("SUB", 31L);
                Object current = subjectPacked.get(result);
                Object copied = subjectPacked.get(method(resultType, "copyForExports").invoke(result));
                check(java.util.Objects.equals(expected, current), "settled subject packed amount changed after load");
                check(java.util.Objects.equals(expected, copied), "export copy lost subject packed amount");
                check(legacy || current != copied, "preview copy shares mutable subject ledger");
                if (!legacy && Boolean.getBoolean("verifySubjectValidation")) checkInvalidLedger(resultType, subjectPacked);
            }
            if (reserve != null) {
                int[] actual = (int[]) reserve.get(result);
                if (legacy) {
                    check(actual == null, "legacy settled result must preserve missing marker");
                } else {
                    check(Arrays.equals(FROZEN, actual), "frozen reserve vector failed serialization");
                    Object copy = method(resultType, "copyForExports").invoke(result);
                    check(Arrays.equals(FROZEN, (int[]) reserve.get(copy)), "export copy lost frozen reserve vector");
                }
            }
        }
        System.out.println(String.join(" ", args) + " passed");
        if (Boolean.getBoolean("verifyBudget")) budget(args, candidate);
    }
}
