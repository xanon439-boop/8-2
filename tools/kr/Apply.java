import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Apply {
    static final String PK = "age.of.civilizations2.jakowski.lukasz.";

    static Object g(Object o, String p) { return Sum.g(o, p); }

    static Field fld(Class<?> c, String n) throws Exception {
        for (Class<?> k = c; k != null; k = k.getSuperclass())
            try { Field f = k.getDeclaredField(n); f.setAccessible(true); return f; } catch (NoSuchFieldException e) { }
        throw new NoSuchFieldException(c + "." + n);
    }

    static void s(Object o, String n, Object v) throws Exception { fld(o.getClass(), n).set(o, v); }

    static Object neu(String cls) throws Exception {
        Constructor<?> k = Class.forName(PK + cls).getDeclaredConstructor();
        k.setAccessible(true);
        return k.newInstance();
    }

    static Object read(String f) throws Exception {
        try (ObjectInputStream in = new LOIS(new BufferedInputStream(new FileInputStream(f)))) { return in.readObject(); }
    }

    static void write(Object o, String f) throws Exception {
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(f)))) { out.writeObject(o); }
    }

    public static void main(String[] a) throws Exception {
        String in = a[0], outDir = a[1], plan = a[2];
        Object sc = read(in + "/kaissreich");
        Object zet = read(in + "/kaissreich_Zetvl");
        List setups = (List) g(sc, "initialCountrySetup");
        List hap = (List) g(sc, "lHappiness");
        List war = (List) g(sc, "initialWarBases");
        Map initPop = (Map) g(zet, "initPopulations");
        if (initPop == null) { initPop = new HashMap(); s(zet, "initPopulations", initPop); }
        PrintStream log = new PrintStream(new FileOutputStream(outDir + "/../apply.log"), true, "UTF-8");

        int idx = -1; Object d = null; Object ind = null;
        Map<Integer, int[]> fac = new LinkedHashMap<>();
        boolean spiritsCleared = false;
        float maxPop = 1f;
        int nDiv = 0, nFac = 0, nSp = 0;
        List<String> lines = Files.readAllLines(Paths.get(plan), StandardCharsets.UTF_8);
        lines.add("civ\t-1\tEND\tEND");
        for (String line : lines) {
            String[] p = line.split("\t", -1);
            switch (p[0]) {
                case "civ": {
                    if (idx >= 0 && ind != null && !fac.isEmpty()) nFac += applyFactories(ind, idx + 1, fac);
                    fac.clear(); spiritsCleared = false;
                    idx = Integer.parseInt(p[1]);
                    if (idx < 0) break;
                    d = setups.get(idx);
                    ind = d == null ? null : g(d, "industry");
                    log.println("== " + idx + " " + p[2] + " <- " + p[3]);
                    break;
                }
                case "stab": hap.set(idx, Integer.parseInt(p[1])); break;
                case "war": war.set(idx, Float.parseFloat(p[1])); break;
                case "laws": {
                    if (ind == null) break;
                    s(ind, "scenarioLaws", true);
                    s(ind, "initialEconomy", Integer.parseInt(p[1]));
                    s(ind, "tradeLaw341", Integer.parseInt(p[2]));
                    s(ind, "initialConscription", Integer.parseInt(p[3]));
                    break;
                }
                case "research": {
                    Object r = neu("Research$State");
                    int slots = Integer.parseInt(p[1]);
                    s(r, "slots", slots);
                    s(r, "lastTurn", Integer.MIN_VALUE);
                    s(r, "speed", 100.0);
                    s(r, "branchSpeed", new HashMap());
                    s(r, "branchBoost", new HashMap());
                    s(r, "running", new String[Math.max(4, slots)]);
                    LinkedHashSet done = new LinkedHashSet();
                    if (!p[2].isEmpty()) done.addAll(Arrays.asList(p[2].split(",")));
                    s(r, "done", done);
                    s(r, "progress", new HashMap());
                    s(d, "researchStart", r);
                    break;
                }
                case "party": {
                    String[] kv = p[2].split(",");
                    String[] ids = new String[kv.length]; int[] sh = new int[kv.length];
                    for (int i = 0; i < kv.length; i++) { String[] x = kv[i].split(":"); ids[i] = x[0]; sh[i] = Integer.parseInt(x[1]); }
                    Object st = neu("PartyPolitics$State");
                    s(st, "parties", ids); s(st, "shares", sh); s(st, "incumbent", p[1]);
                    s(d, "partyOpening185", st);
                    break;
                }
                case "pop": {
                    float m = Float.parseFloat(p[1]);
                    initPop.put(idx + 1, m);
                    maxPop = Math.max(maxPop, m);
                    break;
                }
                case "navy": {
                    if (ind == null) break;
                    Object nv = g(ind, "persistedNaval");
                    if (nv == null) {
                        nv = neu("NavalRules$SavedState");
                        s(nv, "reserve", new int[4]); s(nv, "lines", new int[4]); s(nv, "progress", new double[4]);
                        s(nv, "fleets", new HashMap()); s(nv, "pausedTransports", new ArrayList());
                        s(ind, "persistedNaval", nv);
                    }
                    s(nv, "dockyards", Integer.parseInt(p[1]));
                    int[] r = new int[4];
                    for (int i = 0; i < 4; i++) r[i] = Integer.parseInt(p[2 + i]);
                    s(nv, "reserve", r);
                    break;
                }
                case "div": {
                    List dv = (List) g(d, "divisions.divisions");
                    int j = Integer.parseInt(p[1]);
                    Object x = dv.get(j);
                    s(x, "province", Integer.parseInt(p[2]));
                    double str = Double.parseDouble(p[3]), xp = Double.parseDouble(p[4]);
                    if (str < 0.999 && str > 0) {
                        double[] e = (double[]) g(x, "equipment");
                        for (int k = 0; k < e.length; k++) e[k] = e[k] * str;
                        s(x, "gear", ((Double) g(x, "gear")) * str);
                    }
                    if (xp > 0) s(x, "serviceXP", 1.0 + Math.max(25.0, 100.0 * xp));
                    nDiv++;
                    break;
                }
                case "fac": fac.put(Integer.parseInt(p[1]), new int[]{Integer.parseInt(p[2]), Integer.parseInt(p[3])}); break;
                case "spirit": {
                    List spl = (List) g(d, "spirits");
                    if (spl == null) { spl = new ArrayList(); s(d, "spirits", spl); }
                    if (!spiritsCleared) { spl.clear(); spiritsCleared = true; }
                    Object o = neu("Event_Outcome_AddNationalSpirit");
                    s(o, "iCivID", idx + 1);
                    s(o, "sName", p[1]);
                    s(o, "sDescription", p[2]);
                    s(o, "sTag", "kr_" + p[3]);
                    s(o, "sIconName", "");
                    s(o, "iEndYear", 0); s(o, "iTurnsLeft", 0); s(o, "iIconSize", 0); s(o, "iConditionType", 0);
                    if (p.length > 4 && !p[4].isEmpty())
                        for (String kv : p[4].split(",")) {
                            String[] x = kv.split("=");
                            s(o, "fModifier_" + x[0], Float.parseFloat(x[1]));
                        }
                    spl.add(o); nSp++;
                    break;
                }
                default:
                    if (!line.isEmpty()) log.println("?? " + line);
            }
        }
        s(zet, "maxInitPop", maxPop);
        write(sc, outDir + "/kaissreich");
        write(zet, outDir + "/kaissreich_Zetvl");
        log.println("divs " + nDiv + " factories " + nFac + " spirits " + nSp);
        System.out.println("divs " + nDiv + " factories " + nFac + " spirits " + nSp);
    }

    static int applyFactories(Object ind, int civ, Map<Integer, int[]> fac) throws Exception {
        Map sites = (Map) g(ind, "sites");
        for (Object st : sites.values()) ((List) g(st, "factories")).clear();
        int n = 0;
        for (Map.Entry<Integer, int[]> e : fac.entrySet()) {
            Object st = sites.get(e.getKey());
            if (st == null) {
                st = neu("IndustryRules$Site");
                s(st, "province", e.getKey()); s(st, "controller", civ); s(st, "slots", 8);
                s(st, "factories", new ArrayList());
                sites.put(e.getKey(), st);
            }
            List f = (List) g(st, "factories");
            int need = e.getValue()[0] + e.getValue()[1];
            if ((Integer) g(st, "slots") < need) s(st, "slots", need);
            for (int k = 0; k < e.getValue()[0] + e.getValue()[1]; k++) {
                Object x = neu("IndustryRules$Factory");
                s(x, "military", k >= e.getValue()[0]);
                s(x, "efficiency", 1.0); s(x, "health", 1.0);
                f.add(x); n++;
            }
        }
        return n;
    }
}
