package dev.dukeline;

/** All coordinates are in the captured image, including after a display rotation. */
final class Field {
    final float cx, cy, rx, ry;
    Field(float cx, float cy, float rx, float ry) {
        this.cx = cx; this.cy = cy; this.rx = rx; this.ry = ry;
    }
    float distance(float x, float y) {
        return Math.abs(x - cx) / rx + Math.abs(y - cy) / ry;
    }
    Route aim(float x, float y, boolean reverse) {
        float length = distance(x, y);
        if (length > 1.035f) return null;
        // A center target admits many routes. Use the left-to-right axis by default.
        float dx = rx, dy = 0;
        if (length > .00001f) { dx = (x - cx) / length; dy = (y - cy) / length; }
        float sign = reverse ? 1 : -1;
        return new Route(cx + sign * dx * 1.04f, cy + sign * dy * 1.04f,
            cx - sign * dx * 1.04f, cy - sign * dy * 1.04f, x, y);
    }
    static final class Route {
        final float startX, startY, endX, endY, targetX, targetY;
        Route(float sx,float sy,float ex,float ey,float tx,float ty) {
            startX=sx; startY=sy; endX=ex; endY=ey; targetX=tx; targetY=ty;
        }
    }
}
