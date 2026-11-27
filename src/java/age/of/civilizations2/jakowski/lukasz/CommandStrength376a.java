package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;
import java.util.*;

/** 运行时维护编制人数；序列化仍使用原来的 HashMap。 */
final class CommandStrength376a {
    private CommandStrength376a() {}

    static final class Members extends AbstractMap<Object,Object> implements Serializable {
        private static final long serialVersionUID = 1L;
        private final HashMap<Object,Object> data = new HashMap<Object,Object>();
        private final HashMap<Long,Integer> counts = new HashMap<Long,Integer>();

        private void adjust(Object slot, int delta) {
            if (!(slot instanceof Long)) return;
            int result = count((Long) slot) + delta;
            if (result == 0) counts.remove(slot);
            else counts.put((Long) slot, result);
        }
        synchronized int count(long slot) {
            Integer n = counts.get(slot);
            return n == null ? 0 : n;
        }
        public synchronized Object put(Object k, Object v) {
            Object prev = data.put(k,v);
            if (!Objects.equals(prev, v)) { adjust(prev,-1); adjust(v,1); }
            return prev;
        }
        public synchronized Object remove(Object k) {
            Object prev = data.remove(k);
            adjust(prev,-1);
            return prev;
        }
        public synchronized void clear() { data.clear(); counts.clear(); }
        public synchronized Object get(Object k) { return data.get(k); }
        public synchronized boolean containsKey(Object k) { return data.containsKey(k); }
        public synchronized int size() { return data.size(); }
        private synchronized Object writeReplace() { return new HashMap<Object,Object>(data); }

        // 既有调用者会对 keySet / values 调用 retainAll，也会用迭代器移除成员。
        public Set<Map.Entry<Object,Object>> entrySet() {
            return new AbstractSet<Map.Entry<Object,Object>>() {
                public int size() { return Members.this.size(); }
                public void clear() { Members.this.clear(); }
                public Iterator<Map.Entry<Object,Object>> iterator() {
                    final Object[] snapshot;
                    synchronized (Members.this) { snapshot = data.keySet().toArray(); }
                    return new Iterator<Map.Entry<Object,Object>>() {
                        int next;
                        boolean canRemove;
                        public boolean hasNext() { return next < snapshot.length; }
                        public Map.Entry<Object,Object> next() {
                            if (!hasNext()) throw new NoSuchElementException();
                            final Object k = snapshot[next++];
                            canRemove = true;
                            return new SimpleEntry<Object,Object>(k, Members.this.get(k)) {
                                public Object setValue(Object v) {
                                    Object old = Members.this.put(k,v);
                                    super.setValue(v);
                                    return old;
                                }
                            };
                        }
                        public void remove() {
                            if (!canRemove) throw new IllegalStateException();
                            Members.this.remove(snapshot[next-1]);
                            canRemove = false;
                        }
                    };
                }
            };
        }
        synchronized boolean retain(Collection<?> keep, boolean keys) {
            Iterator<Map.Entry<Object,Object>> it = data.entrySet().iterator();
            boolean changed = false;
            while (it.hasNext()) {
                Map.Entry<Object,Object> e = it.next();
                if (!keep.contains(keys ? e.getKey() : e.getValue())) {
                    adjust(e.getValue(),-1); it.remove(); changed=true;
                }
            }
            return changed;
        }
    }

    @SuppressWarnings("unchecked")
    static void upgrade(DivisionModel$State st) {
        if (st.armyMembers == null || st.armyMembers instanceof Members) return;
        synchronized (st) {
            if (st.armyMembers != null && !(st.armyMembers instanceof Members)) {
                Members m = new Members();
                m.putAll(st.armyMembers);
                st.armyMembers = (Map) m;
            }
        }
    }

    static boolean retainKeys(Map map, Collection<?> keep) {
        return map instanceof Members ? ((Members)map).retain(keep,true) : map.keySet().retainAll(keep);
    }
    static boolean retainValues(Map map, Collection<?> keep) {
        return map instanceof Members ? ((Members)map).retain(keep,false) : map.values().retainAll(keep);
    }
    static int count(DivisionModel$State st, long army) {
        if (st == null || st.armyMembers == null) return 0;
        upgrade(st);
        return ((Members)(Map)st.armyMembers).count(army);
    }
    static int liveArmies(DivisionModel$State st, Command375.Group g) {
        if (st == null || st.armySlots == null || g == null || g.armies == null) return 0;
        int n=0;
        for (int i=0;i<g.armies.size();i++) {
            Long id=g.armies.get(i);
            if (id!=null && st.armySlots.containsKey(id) && g.armies.indexOf(id)==i) n++;
        }
        return n;
    }
    private static final class Marshals {
        final Map<String,Command375.Cmd> catalog;
        final Map<String,Command375.Cmd> best = new HashMap<String,Command375.Cmd>();
        Marshals(Map<String,Command375.Cmd> catalog) {
            this.catalog = catalog;
            for (Command375.Cmd m : catalog.values()) {
                if (m.type != 'F') continue;
                Command375.Cmd previous=best.get(m.country);
                if (previous==null || score(m)>score(previous)) best.put(m.country,m);
            }
        }
    }
    private static volatile Marshals marshals;
    private static synchronized Marshals rebuild(Map<String,Command375.Cmd> catalog) {
        Marshals result=marshals;
        if (result==null || result.catalog!=catalog) marshals=result=new Marshals(catalog);
        return result;
    }
    private static long score(Command375.Cmd m) { return (long)m.skill*10 + m.atk + m.dfn; }

    static Generals$General marshal(int civ, DivisionModel$State st, Long slot) {
        if (CountryControl.player(civ)>=0) {
            if (slot==null || st.armySlots==null || !st.armySlots.containsKey(slot)) return null;
            Command375.Group g=Command375.groupOfArmy(st.command375 instanceof Command375.State ? (Command375.State)st.command375 : null, slot);
            return g==null || g.marshal==null ? null : Generals.get(g.marshal);
        }
        Command375.inject();
        Map<String,Command375.Cmd> catalog=Command375.CMDS;
        Marshals roster=marshals;
        if (roster==null || roster.catalog!=catalog) roster=rebuild(catalog);
        Map<String,Command375.Cmd> lookup=roster.best;
        String tag=Command375.tag(civ);
        Command375.Cmd m=lookup.get(tag);
        for (int i=tag.indexOf('_'); i>=0; i=tag.indexOf('_',i+1)) {
            Command375.Cmd candidate=lookup.get(tag.substring(0,i));
            if (candidate!=null && (m==null || score(candidate)>score(m))) m=candidate;
        }
        return m==null ? null : Generals.get(m.id);
    }
    static double efficiency(int civ, DivisionModel$State st, Long slot, Generals$General marshal) {
        if (marshal==null) return 0;
        int n;
        if (CountryControl.player(civ)<0) {
            int divisions=st.divisions==null ? 0 : st.divisions.size();
            n=divisions==0 ? 0 : 1+(divisions-1)/Command375.ARMY_LIMIT;
        } else {
            if (slot==null) return 0;
            Command375.Group g=Command375.groupOfArmy(st.command375 instanceof Command375.State ? (Command375.State)st.command375 : null,slot);
            n=liveArmies(st,g);
        }
        Command375.Cmd meta=Command375.CMDS.get(marshal.id);
        int limit=Command375.GROUP_LIMIT+(meta!=null && meta.delegator ? 2:0);
        return n<=limit ? 1 : Math.max(0,1.0-(n-limit)/(double)limit);
    }
    static boolean sameGeneral(Generals$General a, Generals$General b) {
        return a!=null && b!=null && (a==b || (a.id!=null && a.id.equals(b.id)));
    }
    static final class Result {
        final String general;
        final double power;
        Result(String general,double power){this.general=general;this.power=power;}
    }
    private static final Result NORMAL=new Result(null,1);
    static Long slot(DivisionModel$State st, BattlePlans$Plan plan, long divisionId) {
        if (st == null || st.armySlots == null) return null;
        Object member = st.armyMembers == null ? null : st.armyMembers.get(divisionId);
        if (member instanceof Long && st.armySlots.containsKey(member)) return (Long)member;
        if (plan != null && plan.armySlot > 0 && st.armySlots.containsKey(plan.armySlot)) return plan.armySlot;
        return null;
    }

    static String generalId(int civ, DivisionModel$State st, Long slot, BattlePlans$Plan plan) {
        Object id;
        if (slot != null) id = st.armySlots.get(slot);
        else if (plan != null) id = plan.generalId;
        else if (CountryControl.player(civ) < 0) id = Generals.AI_GENERAL.get(civ);
        else return null;
        return id instanceof String && !((String)id).isEmpty() ? (String)id : null;
    }

    static Result resolve(int civ, DivisionModel$Division d, boolean attack) {
        if (d == null) return NORMAL;
        double f = 1.0;
        String credited = null;
        try {
            if (!DivisionRuntime.active(civ)) return NORMAL;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null) return NORMAL;
            BattlePlans$Plan plan = Generals.planFor(civ,d.id);
            Long slot = slot(st,plan,d.id);
            String id = generalId(civ,st,slot,plan);
            int n = 0;
            if (slot != null) n = count(st,slot);
            else if (plan != null) n = ArmySlots.size(plan);
            else if (id != null && st.divisions != null) n = st.divisions.size();
            f = Generals.overCommandPenalty(n);
            Generals$General gen = id == null ? null : Generals.get(id);
            if (gen != null) {
                double stat = attack ? gen.attack : gen.defense;
                f = Math.max(.5, f*(1 + stat*Generals.bonusEfficiency(n)));
                credited = gen.id;
            }
            Generals$General m = marshal(civ,st,slot);
            if (m != null && !sameGeneral(gen,m)) {
                f *= 1 + .5*(attack ? m.attack : m.defense)*efficiency(civ,st,slot,m);
            }
        } catch (RuntimeException ignored) {
            // 切档或移除编制时保留已算出的集团军倍率。
        }
        if (credited == null && f == 1.0) return NORMAL;
        return new Result(credited, Math.max(.5,f));
    }
}
