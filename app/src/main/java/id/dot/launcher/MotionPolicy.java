package id.dot.launcher;

/** Pure gesture geometry in dp; direction is -1 for Home-up, +1 for Drawer-down. */
final class MotionPolicy {
    private MotionPolicy() {}
    static final float MAX_DRAG_DP = 120f;
    static final int ENTER_MS = 185, SETTLE_MS = 165;

    static boolean vertical(float dx, float dy, int direction, float slop) {
        float distance = dy * direction;
        return distance > slop && distance > Math.abs(dx) * 1.25f;
    }

    static boolean reject(float dx, float dy, int direction, float slop) {
        return Math.abs(dx) > slop && Math.abs(dx) >= Math.abs(dy)
                || dy * direction < -slop;
    }

    static float dragOffset(float dy, int direction) {
        float distance = Math.max(0f, dy * direction);
        // Continuous resistance: responsive at first, gradually limits travel.
        return direction * MAX_DRAG_DP * distance / (distance + MAX_DRAG_DP);
    }

    static boolean commit(float dx, float dy, int direction, float velocityDpPerSec) {
        float distance = dy * direction;
        if (!vertical(dx, dy, direction, 10f)) return false;
        return distance >= 72f || distance >= 28f && velocityDpPerSec * direction >= 650f;
    }
}
