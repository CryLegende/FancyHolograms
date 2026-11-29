package de.oliver.fancyholograms.pages;

import de.oliver.fancyholograms.api.data.TextHologramData;

/**
 * Heights of a page on screen. A text display stands on its bottom and grows one line (0.25 block at scale 1) per line;
 * the hologram's location is the bottom of page 1. Every page keeps the top of page 1, so the title does not jump when a
 * page turns: a page with fewer or more lines is moved by its translation, for the player reading it only.
 */
public record PageGeometry(double textTop, double boxBottom, double boxHeight, double boxWidth, double iconFeet, float textShiftY) {

    public static final double LINE = 0.25;
    private static final double PIXEL = 0.025;

    public static PageGeometry of(TextHologramData data, int page, double iconHeight, double minWidth, double maxWidth) {
        double scale = data.getScale().y;
        int first = data.getText().size();
        var lines = data.getPageText(page);
        int count = lines.size();
        double textTop = data.getLocation().getY() + data.getTranslation().y + scale * (LINE * first - PIXEL);
        double pageBottom = textTop - scale * (LINE * count - PIXEL);
        boolean icon = data.getPageIcon(page) != null;
        double bottom = count > 0 ? pageBottom : textTop;
        double top = textTop + (icon ? iconHeight : 0);
        int pixels = 0;
        for (String line : lines) {
            pixels = Math.max(pixels, TextWidth.pixels(line));
        }
        double width = Math.clamp(pixels * PIXEL * scale + 0.2, minWidth, maxWidth);
        return new PageGeometry(textTop, bottom, Math.max(0.3, top - bottom), width, textTop + 0.05,
                (float) (scale * LINE * (first - count)));
    }
}
