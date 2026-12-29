package com.atlasitems.ui;

final class Rect {
    final int x;
    final int y;
    final int w;
    final int h;

    Rect(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = Math.max(0, w);
        this.h = Math.max(0, h);
    }

    int right() {
        return x + w;
    }

    int bottom() {
        return y + h;
    }

    boolean contains(double px, double py) {
        return px >= x && px < right() && py >= y && py < bottom();
    }
}
