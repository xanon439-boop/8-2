package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** Repair shared strokes once, before the first style pass. DAT and save IDs stay untouched. */
final class EarthBorders399s35 {
    private static WeakReference<Province> last;
    private static int scale;
    private static Province_Border outline;

    static void normalize(Game game) {
        if (game == null || game.getProvincesSize() != 10596 || !EarthAlignment386.isRefinedEarth()) return;
        for (int i = 0; i < game.getProvincesSize(); ++i) {
            Province p = game.getProvince(i);
            if (p == null || p.getSeaProvince()) continue;
            List<Province_Border> edges = p.lProvinceBordersLandByLand;
            if (edges == null) continue;
            for (int k = edges.size() - 1; k >= 0; --k) {
                Province_Border b = edges.get(k);
                int j = b.getWithProvinceID();
                if (j < 0 || j >= i) continue;
                Province q = game.getProvince(j);
                if (q == null || q.getSeaProvince()) continue;
                if (q.lProvinceBordersLandByLand == null) q.lProvinceBordersLandByLand = new ArrayList<Province_Border>();
                q.lProvinceBordersLandByLand.add(new Province_Border(i, b.lPointsX, b.lPointsY));
                q.iProvinceBordersLandByLandSize = q.lProvinceBordersLandByLand.size();
                edges.remove(k);
            }
            p.iProvinceBordersLandByLandSize = edges.size();
            if (edges.isEmpty()) p.lProvinceBordersLandByLand = null;
        }
    }

    // A travel link need not have a matching stroke. Close the actual cell polygon,
    // including coastlines, without creating new neighbours or drawing a strait.
    static Province_Border ring(Province p) {
        int s = CFG.map.getMapBG().getMapScale();
        if (last != null && last.get() == p && s == scale) return outline;
        int n = p.getPointsSize();
        ArrayList<Short> x = new ArrayList<Short>(n + 1);
        ArrayList<Short> y = new ArrayList<Short>(n + 1);
        for (int i = 0; i < n; i++) {
            short a = (short)p.getPointsX_Real(i), b = (short)p.getPointsY_Real(i);
            int k = x.size() - 1;
            if (k >= 0 && x.get(k) == a && y.get(k) == b) continue;
            x.add(a);
            y.add(b);
        }
        int end = x.size() - 1;
        if (end < 2) return null;
        if (!x.get(0).equals(x.get(end)) || !y.get(0).equals(y.get(end))) {
            x.add(x.get(0));
            y.add(y.get(0));
        }
        outline = new Province_Border(p.getProvinceID(), x, y);
        scale = s;
        last = new WeakReference<Province>(p);
        return outline;
    }

    static void draw(Game game, SpriteBatch batch) {
        if (game != CFG.game || !EarthAlignment386.isRefinedEarth()) return;
        int id = game.getActiveProvinceID();
        if (id < 0 || id >= game.getProvincesSize() || CFG.menuManager == null
                || !CFG.menuManager.getInGameView() || CFG.viewsManager == null
                || CFG.viewsManager.getActiveViewID() == ViewsManager.VIEW_DIPLOMACY_MODE) return;
        Province p = game.getProvince(id);
        if (p == null || p.getSeaProvince() || !p.getDrawProvince()) return;
        Province_Border border = ring(p);
        if (border == null) return;
        Color c = CFG.COLOR_PROVINCE_ACTIVE_PROVINCE_BORDER;
        batch.setColor(c.r, c.g, c.b, game.getProvinceAnimation_Active_Data().getBorderAlpha() / 255f);
        border.drawStraightBorder(batch, p.getTranslateProvincePosX());
        // Game.drawActiveProvinceBorder restores white immediately after this hook.
    }
}
