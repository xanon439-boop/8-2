package age.of.civilizations2.jakowski.lukasz;

/**
 * v367：主菜单按钢铁雄心4的样子排布（参照 HOI4 主界面）。
 *  - 徽标在左上角；按钮是一列紧凑的窄条，放在左下角；
 *  - 顺序：单人游戏 / 剧本编辑器 / 游戏选项 / 新手教程 / 关于，空一段，最底下是离开游戏；
 *  - 去掉重复的“游戏说明 Age of Civilizations II”（原版的评分入口）和右侧的社交网站图标。
 */
final class Main366 {
    private Main366() {}

    static void layout(Menu_Main m) {
        try {
            int pad = Math.max(2, CFG.PADDING);
            int h = Math.max(CFG.TEXT_HEIGHT + pad * 2, CFG.BUTTON_HEIGHT * 2 / 3);
            int gap = Math.max(2, pad / 2);
            for (int i = 0; i <= 5; i++) m.getMenuElement(i).setHeight(h);
            // 离开游戏放在最底下，下方留出版本号的位置
            int exitY = CFG.GAME_HEIGHT - CFG.BUTTON_HEIGHT - pad * 4 - h;
            int logoBottom = pad * 4;
            try {
                logoBottom += ImageManager.getImage(Images.gameLogo).getHeight();
            } catch (RuntimeException ex) {
                logoBottom += CFG.BUTTON_HEIGHT * 2;
            }
            int empty = h * 2;
            int top = exitY - empty - 5 * (h + gap);
            int edge = pad * 3;
            try {
                edge += ImageManager.getImage(Images.main_menu_edge).getHeight() * 2;
            } catch (RuntimeException ex) {
                // 忽略
            }
            if (top - edge < logoBottom) {
                empty = Math.max(gap, empty - (logoBottom - (top - edge)));
                top = exitY - empty - 5 * (h + gap);
            }
            for (int i = 0; i <= 4; i++) m.getMenuElement(i).setPosY(top + i * (h + gap));
            m.getMenuElement(5).setPosY(exitY);
            // 徽标放到左上角（徽标横向位置由原版按菜单列居中计算）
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
        String language = LanguageManager.presentLanguage;
        if (!"_zh".equalsIgnoreCase(language) && !"_zh_CN".equalsIgnoreCase(language)
                && !"_zh_Hans".equalsIgnoreCase(language)) return;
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
