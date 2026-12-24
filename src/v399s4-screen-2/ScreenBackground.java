package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

final class ScreenBackground {
    private ScreenBackground() {}

    static long dimensions(int viewWidth, int viewHeight, int imageWidth, int imageHeight) {
        if (viewWidth <= 0 || viewHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) {
            throw new IllegalArgumentException("无效背景尺寸 · 界面 " + viewWidth + "×" + viewHeight
                    + "，图片 " + imageWidth + "×" + imageHeight);
        }
        long widthAtViewHeight = (long)imageWidth * viewHeight;
        long heightAtViewWidth = (long)imageHeight * viewWidth;
        int width = viewWidth;
        int height = viewHeight;
        if (widthAtViewHeight > heightAtViewWidth) {
            width = roundedUp(widthAtViewHeight, imageHeight);
        } else if (widthAtViewHeight < heightAtViewWidth) {
            height = roundedUp(heightAtViewWidth, imageWidth);
        }
        return ((long)width << 32) | (height & 0xffffffffL);
    }

    private static int roundedUp(long product, int divisor) {
        long size = (product + divisor - 1) / divisor;
        if (size > Integer.MAX_VALUE) throw new IllegalArgumentException("背景覆盖尺寸超出整数范围 · " + size);
        return (int)size;
    }

    static void draw(SpriteBatch batch, int imageId) {
        if (imageId == -1) return;
        Image image = ImageManager.getImage(imageId);
        int imageHeight = image.getHeight();
        int viewWidth = CFG.GAME_WIDTH, viewHeight = CFG.GAME_HEIGHT;
        long size = dimensions(viewWidth, viewHeight, image.getWidth(), imageHeight);
        int width = (int)(size >>> 32), height = (int)size;
        int x = (viewWidth - width) / 2;
        // The scaled Image overload offsets its top coordinate by the unscaled texture height.
        int y = (viewHeight - height) / 2 - imageHeight;
        image.draw(batch, x, y, width, height);
    }
}
