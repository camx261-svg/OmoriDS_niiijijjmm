package com.thor.noirpanel;

/** One on-screen element of NoirTV. Free of Android types so {@link Finder} can be unit tested. */
final class UiNode {
    final UiNode parent;
    final String text;
    final String desc;
    final boolean clickable;
    final int left, top, right, bottom;
    /** The AccessibilityNodeInfo behind it (null in tests). */
    final Object source;
    /** Of a slider: its value and the highest it can take. Zero for everything else. */
    float value, max;
    boolean selected, scrollable, editable;
    /** Of a list: it moves up and down, not sideways. */
    boolean vertical;

    UiNode(UiNode parent, CharSequence text, CharSequence desc, boolean clickable,
           int left, int top, int right, int bottom, Object source) {
        this.parent = parent;
        this.text = text == null ? "" : text.toString().trim();
        this.desc = desc == null ? "" : desc.toString().trim();
        this.clickable = clickable;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        this.source = source;
    }

    int cx() { return (left + right) / 2; }
    int cy() { return (top + bottom) / 2; }
    long area() { return Math.max(0L, right - left) * Math.max(0L, bottom - top); }
    boolean visible() { return right > left && bottom > top; }

    boolean is(String label) { return text.equals(label) || desc.equals(label); }

    UiNode root() {
        UiNode n = this;
        while (n.parent != null) n = n.parent;
        return n;
    }

    /** The list it is in. */
    UiNode scroller() {
        for (UiNode n = parent; n != null; n = n.parent) if (n.scrollable) return n;
        return null;
    }

    /** The page it is on, which moves up and down. */
    UiNode page() {
        for (UiNode n = parent; n != null; n = n.parent) if (n.scrollable && n.vertical) return n;
        return null;
    }

    /** The element that reacts to a press: this one or the closest clickable ancestor. */
    UiNode target() {
        for (UiNode n = this; n != null; n = n.parent) if (n.clickable) return n;
        return this;
    }
}
