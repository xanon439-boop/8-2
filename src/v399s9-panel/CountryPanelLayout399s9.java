package age.of.civilizations2.jakowski.lukasz;

/** Pure layout in pixels, with x rightward and y downward from the screen top. */
public final class CountryPanelLayout399s9 {
    private static final float REFERENCE_SCALE = 1.35f;

    private CountryPanelLayout399s9() {}

    public static final class Rect {
        public final float x, y, width, height;

        private Rect(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public float bottom() {
            return y + height;
        }

        public boolean contains(float px, float py) {
            return px >= x && px < x + width && py >= y && py < bottom();
        }

        private Rect clip(Rect viewport) {
            float left = clamp(x, viewport.x, viewport.x + viewport.width);
            float top = clamp(y, viewport.y, viewport.bottom());
            return new Rect(left, top,
                    Math.max(0f, Math.min(x + width, viewport.x + viewport.width) - left),
                    Math.max(0f, Math.min(bottom(), viewport.bottom()) - top));
        }
    }

    public static final class SpiritSlot {
        public final Rect visual, touch;

        private SpiritSlot(Rect visual, Rect touch) {
            this.visual = visual;
            this.touch = touch;
        }
    }

    public static final class Layout {
        public final boolean isWide;
        public final float usableWidth, panelTopY, panelHeight;
        public final Rect header, politics, portrait, partyIdeology, pieChart;
        public final Rect stability, warSupport, legendLeft, legendRight, focusStrip;
        public final Rect spirits, spiritHeader, spiritViewport, power, management;
        public final int spiritCount, spiritColumns, managementActionCount;
        public final int powerColumns;
        public final float spiritContentHeight, spiritScrollMaxY;
        public final float managementContentWidth, managementContentHeight;
        public final float managementScrollMaxX, managementScrollMaxY;
        private final float spiritRowHeight, actionSize, actionGap;

        private Layout(float x, float y, float width, float maxHeight, float pxPerDp,
                       int spiritCount, int managementActionCount) {
            float scale = pxPerDp / REFERENCE_SCALE;
            usableWidth = width;
            isWide = width >= 680f;
            panelTopY = y;
            this.spiritCount = spiritCount;
            this.managementActionCount = managementActionCount;
            spiritColumns = !isWide ? 5 : width >= 760f ? 8 : 7;
            powerColumns = isWide ? 4 : 2;

            float gap = 12f * scale;
            float padding = 6f * scale;
            float headerHeight = (isWide ? 140f : 130f) * scale;
            float upperHeight = (isWide ? 180f : 188f) * scale;
            float focusHeight = Math.max(64f * scale, 48f * pxPerDp);
            float spiritHeaderHeight = 30f * scale;
            spiritRowHeight = 48f * pxPerDp;
            float powerHeight = (isWide ? 108f : 128f) * scale;
            actionSize = 48f * pxPerDp;
            actionGap = Math.min(6f * scale, Math.max(0f, width - 2f));
            float managementHeight = 3f * actionSize + 2f * actionGap;
            float remaining = maxHeight - y;
            float visibleFocus = Math.min(focusHeight, remaining);
            // Reserve diplomacy and one spirit row before expanding management.
            float minimumManagement = Math.min(actionSize, remaining - visibleFocus);
            float minimumSpirit = spiritCount > 0
                    ? Math.min(spiritRowHeight, remaining - visibleFocus - minimumManagement) : 0f;
            float sectionBudget = remaining - visibleFocus - minimumManagement - minimumSpirit;
            if (managementActionCount > 1) {
                float extra = Math.min(actionSize + actionGap, sectionBudget * 0.25f);
                minimumManagement += extra;
                sectionBudget -= extra;
            }
            float sectionHeight = headerHeight + upperHeight + spiritHeaderHeight + powerHeight;
            float flexibleSpirit = 2f * spiritRowHeight - minimumSpirit;
            float flexibleHeight = flexibleSpirit + managementHeight - minimumManagement
                    + 4f * gap + 2f * padding;
            float sectionFit = clamp(sectionBudget / (sectionHeight + spiritRowHeight - minimumSpirit), 0f, 1f);
            float flexibleFit = clamp((sectionBudget - sectionHeight * sectionFit) / flexibleHeight, 0f, 1f);

            gap *= flexibleFit;
            padding *= flexibleFit;
            header = section(x, y + padding, width, headerHeight * sectionFit, maxHeight);
            politics = section(x, header.bottom() + gap, width,
                    upperHeight * sectionFit + visibleFocus, maxHeight);
            float upper = Math.min(upperHeight * sectionFit, politics.height);
            focusStrip = new Rect(x, politics.y + upper, width, visibleFocus);

            float leftWidth = width * 0.24f;
            float middleWidth = width * 0.30f;
            portrait = new Rect(x, politics.y, leftWidth, upper);
            partyIdeology = new Rect(x + leftWidth, politics.y, middleWidth, upper);
            float rightX = partyIdeology.x + middleWidth;
            float rightWidth = width - leftWidth - middleWidth;
            float chartWidth = rightWidth * 0.35f;
            float chartSize = Math.min(chartWidth, upper);
            pieChart = new Rect(rightX + (chartWidth - chartSize) * 0.5f,
                    politics.y + (upper - chartSize) * 0.5f, chartSize, chartSize);
            float detailsX = rightX + chartWidth;
            float detailsWidth = rightWidth - chartWidth;
            float metricHeight = upper * 0.24f;
            stability = new Rect(detailsX, politics.y, detailsWidth, metricHeight);
            warSupport = new Rect(detailsX, stability.bottom(), detailsWidth, metricHeight);
            float legendHeight = Math.max(0f, upper - 2f * metricHeight);
            legendLeft = new Rect(detailsX, warSupport.bottom(), detailsWidth * 0.5f, legendHeight);
            legendRight = new Rect(detailsX + legendLeft.width, legendLeft.y,
                    detailsWidth - legendLeft.width, legendHeight);

            spiritHeader = section(x, politics.bottom() + gap, width,
                    spiritHeaderHeight * sectionFit, maxHeight);
            spiritViewport = section(x, spiritHeader.bottom(), width,
                    minimumSpirit + flexibleSpirit * flexibleFit, maxHeight);
            spirits = new Rect(x, spiritHeader.y, width, spiritViewport.bottom() - spiritHeader.y);
            spiritContentHeight = rows(spiritCount, spiritColumns) * spiritRowHeight;
            spiritScrollMaxY = Math.max(0f, spiritContentHeight - spiritViewport.height);
            power = section(x, spirits.bottom() + gap, width, powerHeight * sectionFit, maxHeight);
            management = section(x, power.bottom() + gap, width,
                    minimumManagement + (managementHeight - minimumManagement) * flexibleFit, maxHeight);
            panelHeight = Math.min(maxHeight, management.bottom() + padding) - panelTopY;

            managementContentWidth = managementActionCount == 0 ? 0f : width;
            managementContentHeight = managementActionCount == 0 ? 0f
                    : actionSize + rows(managementActionCount - 1, 2) * (actionSize + actionGap);
            managementScrollMaxX = 0f;
            managementScrollMaxY = Math.max(0f, managementContentHeight - management.height);
        }

        /** Returns an indexed slot at the given scroll offset, clipped to the spirit viewport. */
        public SpiritSlot spiritSlot(int index, float scrollY) {
            checkIndex(index, spiritCount);
            float cellWidth = spiritViewport.width / spiritColumns;
            Rect cell = new Rect(spiritViewport.x + (index % spiritColumns) * cellWidth,
                    spiritViewport.y + (index / spiritColumns) * spiritRowHeight
                            - clamp(scrollY, 0f, spiritScrollMaxY), cellWidth, spiritRowHeight);
            float size = 0.78f * Math.min(cellWidth, spiritRowHeight);
            Rect visual = new Rect(cell.x + (cellWidth - size) * 0.5f,
                    cell.y + (spiritRowHeight - size) * 0.5f, size, size);
            return new SpiritSlot(visual.clip(spiritViewport), cell.clip(spiritViewport));
        }

        public Rect powerCell(int index) {
            checkIndex(index, 4);
            float width = power.width / powerColumns;
            float height = power.height / (4 / powerColumns);
            return new Rect(power.x + (index % powerColumns) * width,
                    power.y + (index / powerColumns) * height, width, height);
        }

        /** Action zero is the full-width diplomacy button. Scroll offsets are in pixels. */
        public Rect managementAction(int index, float scrollX, float scrollY) {
            checkIndex(index, managementActionCount);
            float left = management.x;
            float top = management.y - clamp(scrollY, 0f, managementScrollMaxY);
            if (index == 0) {
                return new Rect(left, top, managementContentWidth, actionSize);
            }
            int gridIndex = index - 1;
            float width = (managementContentWidth - actionGap) * 0.5f;
            return new Rect(left + (gridIndex % 2) * (width + actionGap),
                    top + (gridIndex / 2 + 1) * (actionSize + actionGap), width, actionSize);
        }

        /** Use the clipped rectangle for hit testing and the viewport as the render scissor. */
        public Rect managementHit(int index, float scrollX, float scrollY) {
            return managementAction(index, scrollX, scrollY).clip(management);
        }
    }

    /** maxHeight is the absolute bottom limit. The action count includes diplomacy. */
    public static Layout compute(float x, float y, float width, float maxHeight, float pxPerDp,
                                 int spiritCount, int managementActionCount) {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(width)
                || !Float.isFinite(maxHeight) || !Float.isFinite(pxPerDp)
                || y > maxHeight || width < 0f || pxPerDp <= 0f
                || pxPerDp > 64f || width > 1_000_000f || maxHeight > 1_000_000f
                || Math.abs(x) > 1_000_000f || Math.abs(y) > 1_000_000f
                || spiritCount < 0 || managementActionCount < 0) {
            throw new IllegalArgumentException("Invalid country panel geometry or item count");
        }
        return new Layout(x, y, width, maxHeight, pxPerDp,
                spiritCount, managementActionCount);
    }

    /** Converts a top-down rectangle to the LibGDX lower-left y coordinate. */
    public static float topDownToGdxY(float topDownY, float height, float screenHeight) {
        return screenHeight - (topDownY + height);
    }

    private static Rect section(float x, float top, float width, float height, float bottomLimit) {
        float y = Math.min(top, bottomLimit);
        return new Rect(x, y, width, Math.min(height, bottomLimit - y));
    }

    private static int rows(int count, int columns) {
        return count == 0 ? 0 : 1 + (count - 1) / columns;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void checkIndex(int index, int count) {
        if (index < 0 || index >= count) {
            throw new IndexOutOfBoundsException(String.valueOf(index));
        }
    }
}
