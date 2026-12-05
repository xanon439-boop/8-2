package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/**
 * v399s6g：剧本编辑器“省份归属”页涂色增强（普通/连片填充/吸管、按笔撤销、重做）。
 *
 * 所有状态为静态内存字段，不新增或改动任何存档类字段，类不可序列化。
 * 任何运行时异常均捕获记日志并回落原版，避免编辑器崩溃。
 */
final class AssignTools400 {
    static final int MODE_PAINT = 0;
    static final int MODE_FILL = 1;
    static final int MODE_PICK = 2;
    static final int FILL_LIMIT = 3000;

    /** 当前工具模式：0 普通涂色、1 连片填充、2 吸管。 */
    static int mode;
    /** 每一笔写入原版撤销表的条目数。 */
    static final ArrayList<Integer> strokes = new ArrayList<Integer>();
    /** 重做栈：每组为扁平三元组 [省号, 撤销前 civ, 撤回到的 civ, ...]。 */
    static final ArrayList<int[]> redoStack = new ArrayList<int[]>();
    static boolean pendingStroke;
    static boolean consumed;

    private AssignTools400() {}

    /** 纯函数过滤条件接口（兼容 Android API 19，不依赖游戏类）。 */
    interface IntCheck {
        boolean test(int id);
    }

    /** 纯函数邻省查询接口（兼容 Android API 19，不依赖游戏类）。 */
    interface IntNeighbors {
        int[] get(int id);
    }

    // ------------------------------------------------------------------ 纯逻辑（离线可测）

    /**
     * 从 start 出发做 BFS，收集满足 ok 的连通省号，上限 limit。
     * 不依赖任何游戏类，便于离线单测。
     */
    static int[] region(int start, IntCheck ok, IntNeighbors neighbors, int limit) {
        if (limit <= 0 || ok == null || neighbors == null || !ok.test(start)) {
            return new int[0];
        }
        int cap = Math.min(limit, 64);
        int[] out = new int[cap];
        HashSet<Integer> visited = new HashSet<Integer>();
        visited.add(start);
        out[0] = start;
        int len = 1;
        int head = 0;
        while (head < len && len < limit) {
            int cur = out[head++];
            int[] adj = neighbors.get(cur);
            if (adj == null) continue;
            for (int i = 0; i < adj.length; i++) {
                if (len >= limit) break;
                int nb = adj[i];
                if (visited.contains(nb)) continue;
                visited.add(nb);
                if (!ok.test(nb)) continue;
                if (len == out.length) {
                    int nextCap = Math.min(limit, out.length * 2);
                    out = Arrays.copyOf(out, nextCap);
                }
                out[len++] = nb;
            }
        }
        return len == out.length ? out : Arrays.copyOf(out, len);
    }

    /**
     * 纯逻辑：记录一次涂色写入撤销表前的笔划计数，必要时开启新笔并清空重做栈。
     * 返回更新后的 pendingStroke（恒为 false）。
     */
    static boolean recordPaint(List<Integer> strokeList, List<?> redoList, boolean startNew) {
        if (strokeList == null) return false;
        if (startNew || strokeList.isEmpty()) {
            strokeList.add(0);
            if (redoList != null) redoList.clear();
        }
        int last = strokeList.size() - 1;
        strokeList.set(last, strokeList.get(last) + 1);
        return false;
    }

    /**
     * 纯逻辑：弹出最后一笔需要撤销的条目数；若原版撤销表因 500 上限截断，取 min(笔划计数, 表长)。
     */
    static int popStrokeCount(List<Integer> strokeList, int undoSize) {
        if (strokeList == null || strokeList.isEmpty() || undoSize <= 0) return 0;
        while (!strokeList.isEmpty()) {
            int count = strokeList.remove(strokeList.size() - 1);
            if (count > 0) {
                return Math.min(count, undoSize);
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ 笔划与钩子

    /** 每次屏幕按下时调用，标记新的一笔。 */
    static void touchDown() {
        pendingStroke = true;
        consumed = false;
    }

    /** 在原版每次 CFG.addUndoAssignProvinces 之前调用。 */
    static void beforePaint() {
        try {
            pendingStroke = recordPaint(strokes, redoStack, pendingStroke);
        } catch (RuntimeException ex) {
            log(ex);
        }
    }

    /**
     * 供 Map_TouchManager$27.extraAction 开头调用。
     * 返回 true 表示本次触控已由填充或吸管消费，跳过原版涂色。
     */
    static boolean intercept() {
        try {
            if (mode == MODE_PAINT) return false;
            if (CFG.game == null) return false;
            int pid = CFG.game.getActiveProvinceID();
            if (pid < 0 || pid >= CFG.game.getProvincesSize()) return false;
            Province p = CFG.game.getProvince(pid);
            if (p == null || p.getSeaProvince()) return false;
            if (consumed) return true;
            consumed = true;
            if (mode == MODE_FILL) {
                int targetCiv = CFG.iCreateScenario_AssignProvinces_Civ;
                if (targetCiv < 0) {
                    note("请先选择国家");
                    return true;
                }
                if (p.getCivID() == targetCiv) {
                    note("该区域已属于当前国家");
                    return true;
                }
                if (p.getWasteland() >= 0) {
                    note("荒地无法填充");
                    return true;
                }
                int count = fill(pid, targetCiv);
                if (count > 0) {
                    note("已填充 " + count + " 个省");
                } else {
                    note("无法填充该省");
                }
                return true;
            }
            if (mode == MODE_PICK) {
                int picked = p.getCivID();
                if (picked >= 0 && picked < CFG.game.getCivsSize()) {
                    CFG.iCreateScenario_AssignProvinces_Civ = picked;
                    String name = picked == 0 ? "无主" : CFG.game.getCiv(picked).getCivName();
                    if (name == null || name.isEmpty()) name = "无主";
                    note("已选中：" + name);
                }
                mode = MODE_PAINT;
                redraw();
                return true;
            }
            return false;
        } catch (RuntimeException ex) {
            log(ex);
            return false;
        }
    }

    /**
     * 按笔撤销：弹出最后一笔，批量恢复并记录重做项。
     * 若无笔划或撤销表为空，返回 false 以落回原版单省撤销。
     */
    static boolean undoStroke() {
        try {
            if (CFG.game == null || CFG.lCreateScenario_UndoAssignProvincesCivID == null) {
                return false;
            }
            int undoSize = CFG.lCreateScenario_UndoAssignProvincesCivID.size();
            int n = popStrokeCount(strokes, undoSize);
            if (n <= 0) return false;
            int[] group = new int[n * 3];
            int recorded = 0;
            int lastPid = -1;
            for (int i = 0; i < n; i++) {
                int curSize = CFG.lCreateScenario_UndoAssignProvincesCivID.size();
                if (curSize <= 0) break;
                Undo_AssignProvinceCiv u = (Undo_AssignProvinceCiv) CFG.lCreateScenario_UndoAssignProvincesCivID.get(curSize - 1);
                int pid = u.getProvinceID();
                int toCiv = u.getCivID();
                if (pid >= 0 && pid < CFG.game.getProvincesSize()) {
                    Province p = CFG.game.getProvince(pid);
                    int curCiv = p.getCivID();
                    group[recorded * 3] = pid;
                    group[recorded * 3 + 1] = curCiv;
                    group[recorded * 3 + 2] = toCiv;
                    recorded++;
                    p.setCivID(toCiv, false);
                    p.uiEnsureCoreContainer();
                    if (CFG.province_Cores_GameData != null) {
                        CFG.province_Cores_GameData.clearCoresData(pid);
                    }
                    lastPid = pid;
                }
                CFG.removeUndoAssignProvinces();
            }
            if (recorded > 0) {
                redoStack.add(recorded == n ? group : Arrays.copyOf(group, recorded * 3));
            }
            if (lastPid >= 0) {
                CFG.game.setActiveProvinceID(lastPid);
                if (!CFG.game.getProvince(lastPid).getDrawProvince() && CFG.map != null) {
                    CFG.map.getMapCoordinates().centerToProvinceID(lastPid);
                }
            }
            redraw();
            return true;
        } catch (RuntimeException ex) {
            log(ex);
            return false;
        }
    }

    /** 重做最近撤销的一笔，并作为一笔压回 strokes 与原版撤销表。 */
    static boolean redo() {
        try {
            if (CFG.game == null || redoStack.isEmpty()) return false;
            int[] group = redoStack.remove(redoStack.size() - 1);
            int count = group.length / 3;
            if (count <= 0) return false;
            int applied = 0;
            int lastPid = -1;
            int provSize = CFG.game.getProvincesSize();
            for (int i = count - 1; i >= 0; i--) {
                int pid = group[i * 3];
                int targetCiv = group[i * 3 + 1];
                if (pid < 0 || pid >= provSize) continue;
                Province p = CFG.game.getProvince(pid);
                int oldCiv = p.getCivID();
                CFG.addUndoAssignProvinces(pid, oldCiv);
                p.setCivID(targetCiv, false, false);
                p.resetArmies(-1);
                p.uiEnsureCoreContainer();
                lastPid = pid;
                applied++;
            }
            if (applied > 0) {
                strokes.add(applied);
                pendingStroke = false;
                if (lastPid >= 0) {
                    CFG.game.setActiveProvinceID(lastPid);
                    if (!CFG.game.getProvince(lastPid).getDrawProvince() && CFG.map != null) {
                        CFG.map.getMapCoordinates().centerToProvinceID(lastPid);
                    }
                }
                redraw();
                return true;
            }
            return false;
        } catch (RuntimeException ex) {
            log(ex);
            return false;
        }
    }

    /**
     * 连片填充：从 start 出发沿陆地邻省 BFS，将同归属、非海、非荒地且非任意国家首都的连通省改为 newCiv。
     * 整次填充记为一笔，上限 FILL_LIMIT（3000）省。返回改动省数。
     */
    static int fill(int start, int newCiv) {
        try {
            if (CFG.game == null || newCiv < 0) return 0;
            final int provSize = CFG.game.getProvincesSize();
            if (start < 0 || start >= provSize) return 0;
            Province sp = CFG.game.getProvince(start);
            if (sp == null || sp.getSeaProvince() || sp.getWasteland() >= 0) return 0;
            final int origCiv = sp.getCivID();
            if (origCiv == newCiv) return 0;
            final boolean[] isCapital = new boolean[provSize];
            int civsSize = CFG.game.getCivsSize();
            for (int i = 1; i < civsSize; i++) {
                int cap = CFG.game.getCiv(i).getCapitalProvinceID();
                if (cap >= 0 && cap < provSize) {
                    isCapital[cap] = true;
                }
            }
            int[] targets = region(
                    start,
                    new IntCheck() {
                        public boolean test(int id) {
                            if (id < 0 || id >= provSize || isCapital[id]) return false;
                            Province p = CFG.game.getProvince(id);
                            return p != null && !p.getSeaProvince() && p.getWasteland() < 0 && p.getCivID() == origCiv;
                        }
                    },
                    new IntNeighbors() {
                        public int[] get(int id) {
                            Province p = CFG.game.getProvince(id);
                            if (p == null) return new int[0];
                            int size = p.getNeighboringProvincesSize();
                            int[] adj = new int[size];
                            for (int i = 0; i < size; i++) {
                                adj[i] = p.getNeighboringProvinces(i);
                            }
                            return adj;
                        }
                    },
                    FILL_LIMIT
            );
            if (targets.length == 0) return 0;
            pendingStroke = true;
            for (int i = 0; i < targets.length; i++) {
                int pid = targets[i];
                Province p = CFG.game.getProvince(pid);
                int oldCiv = p.getCivID();
                beforePaint();
                CFG.addUndoAssignProvinces(pid, oldCiv);
                p.setCivID(newCiv, false, false);
                p.resetArmies(-1);
                p.uiEnsureCoreContainer();
            }
            CFG.game.setActiveProvinceID(targets[targets.length - 1]);
            redraw();
            return targets.length;
        } catch (RuntimeException ex) {
            log(ex);
            return 0;
        }
    }

    // ------------------------------------------------------------------ 辅助

    static void note(String s) {
        if (s == null || s.isEmpty()) return;
        try {
            FieldTouch.note(s);
        } catch (RuntimeException ex) {
            log(ex);
        }
    }

    static void redraw() {
        try {
            CFG.setRender_3(true);
        } catch (RuntimeException ex) {
            // 仅请求重绘
        }
    }

    static void log(Throwable ex) {
        System.err.println("AssignTools400：" + ex);
    }
}
