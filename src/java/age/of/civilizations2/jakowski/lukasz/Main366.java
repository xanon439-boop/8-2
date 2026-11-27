package age.of.civilizations2.jakowski.lukasz;

/**
 * v369：主菜单按钢铁雄心4的样子排布（参照 HOI4 主界面）；按钮保持原高度、紧凑排列。
 *  - 徽标在左上角；按钮是一列紧凑的窄条，放在左下角；
 *  - 顺序：单人游戏 / 剧本编辑器 / 游戏选项 / 新手教程 / 关于，空一段，最底下是离开游戏；
 *  - 去掉重复的“游戏说明 Age of Civilizations II”（原版的评分入口）和右侧的社交网站图标。
 */
final class Main366 {
    private Main366() {}

    static void layout(Menu_Main m) {
        try {
            int pad = Math.max(2, CFG.PADDING);
            // 按钮高度保持原样（按钮底图按原高度画，改高度会让文字和底图错位）
            int h = m.getMenuElement(0).getHeight();
            int gap = Math.max(1, pad / 3);
            int exitY = CFG.GAME_HEIGHT - CFG.BUTTON_HEIGHT - pad * 3 - h;
            int top = exitY - h / 2 - 5 * (h + gap);
            for (int i = 0; i <= 4; i++) m.getMenuElement(i).setPosY(top + i * (h + gap));
            m.getMenuElement(5).setPosY(exitY);
            MenuElement logo = m.getMenuElement(6);
            int lh = CFG.BUTTON_HEIGHT * 2;
            try {
                lh = ImageManager.getImage(Images.gameLogo).getHeight();
            } catch (RuntimeException ex) {
                // 忽略
            }
            logo.setPosY(pad * 4 + lh / 2 - logo.getHeight() / 2);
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
        String[] t = {"单人游戏", "剧本编辑器", "游戏选项", "新手教程", "关于", "离开游戏"};
        for (int i = 0; i < t.length; i++) {
            try {
                m.getMenuElement(i).setText(t[i]);
            } catch (RuntimeException ex) {
                // 忽略
            }
        }
    }
}
