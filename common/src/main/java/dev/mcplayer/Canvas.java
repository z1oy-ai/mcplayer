package dev.mcplayer;

/** The few drawing operations the player needs; each loader implements them. */
public interface Canvas {
    void fill(int x1, int y1, int x2, int y2, int argb);
    void text(String text, int x, int y, int argb, boolean shadow);
    int width(String text);
    String cut(String text, int width);
    /** Draws the cover and returns true, or returns false if there is none. */
    boolean cover(int x, int y, int size, float alpha);
}
