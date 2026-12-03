package android.view;

public class MotionEvent {
    private final int action;
    private final int[] ids;
    private final float[] x;
    private final float[] y;

    public MotionEvent(int action, int[] ids, float[] x, float[] y) {
        this.action = action;
        this.ids = ids;
        this.x = x;
        this.y = y;
    }

    public int getAction() { return action; }
    public int getPointerId(int index) { return ids[index]; }
    public int getPointerCount() { return ids.length; }
    public float getX(int index) { return x[index]; }
    public float getY(int index) { return y[index]; }
    public float getPressure(int index) { return 1f; }
    public int getButtonState() { return 0; }
}
