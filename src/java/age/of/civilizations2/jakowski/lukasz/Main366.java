package age.of.civilizations2.jakowski.lukasz;

/**
 * v366：主菜单按钢铁雄心4的样子排布。
 *  - 按钮列居中，徽标跟着居中；
 *  - 顺序：单人游戏 / 剧本编辑器 / 新手教程 / 设置 / 关于 / 退出游戏；
 *  - 去掉重复的“游戏说明 Age of Civilizations II”（原版的评分入口）和右侧的社交网站图标。
 */
final class Main366 {
    private Main366() {}

    static void layout(Menu_Main m) {
        try {
            MenuElement first = m.getMenuElement(0);
            int dx = (CFG.GAME_WIDTH - Menu_Main.Button_Width) / 2 - first.getPosX();
            for (int i = 0; i <= 6; i++) {
                MenuElement e = m.getMenuElement(i);
                e.setPosX(e.getPosX() + dx);
            }
            // 教程（3）放到设置（2）前面
            MenuElement set = m.getMenuElement(2), tut = m.getMenuElement(3);
            int y2 = set.getPosY(), y3 = tut.getPosY();
            set.setPosY(y3);
            tut.setPosY(y2);
            for (int i = 7; i <= 12; i++) {
                try {
                    m.getMenuElement(i).setVisible(false);
                } catch (RuntimeException ex) {
                    break;
                }
            }
        } catch (RuntimeException ex) {
            // 保持原样
        }
    }

    static void labels(Menu_Main m) {
        String[] t = {"单人游戏", "剧本编辑器", "设置", "新手教程", "关于", "退出游戏"};
        for (int i = 0; i < t.length; i++) {
            try {
                m.getMenuElement(i).setText(t[i]);
            } catch (RuntimeException ex) {
                // 忽略
            }
        }
    }
}
