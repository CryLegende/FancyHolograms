package de.oliver.fancyholograms.pages;

/**
 * Approximate width of a line in the game font, in pixels (1 pixel = 0.025 block at scale 1). Only used to size the
 * click box over the text: a few pixels off change nothing.
 */
final class TextWidth {

    private TextWidth() {
    }

    static int pixels(String line) {
        int total = 0;
        boolean bold = false;
        boolean tag = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (tag) {
                tag = c != '>';
                continue;
            }
            if (c == '<' && line.indexOf('>', i) > i) {
                // MiniMessage tag
                String name = line.substring(i + 1, line.indexOf('>', i)).toLowerCase();
                if (name.equals("b") || name.equals("bold")) {
                    bold = true;
                } else if (name.equals("/b") || name.equals("/bold") || name.equals("reset")) {
                    bold = false;
                }
                tag = true;
                continue;
            }
            if (c == '%') {
                int end = line.indexOf('%', i + 1);
                if (end > i) {
                    // a placeholder counts as a short value
                    total += 18;
                    i = end;
                    continue;
                }
            }
            if ((c == '&' || c == '§') && i + 1 < line.length()) {
                char code = Character.toLowerCase(line.charAt(i + 1));
                if (code == '#' && i + 7 < line.length()) {
                    i += 7;
                    bold = false;
                    continue;
                }
                if ("0123456789abcdefklmnor".indexOf(code) >= 0) {
                    if (code == 'l') {
                        bold = true;
                    } else if (code == 'r' || "0123456789abcdef".indexOf(code) >= 0) {
                        bold = false;
                    }
                    i++;
                    continue;
                }
            }
            total += advance(c) + (bold ? 1 : 0);
        }
        return total;
    }

    private static int advance(char c) {
        return switch (c) {
            case 'i', '!', ',', '.', ':', ';', '|', '\'' -> 2;
            case 'l', '`' -> 3;
            case 't', 'I', ' ', '[', ']', '(', ')', '{', '}', '"', '*' -> 4;
            case 'f', 'k', '<', '>' -> 5;
            case '@', '~' -> 7;
            // accented letters like the others, symbols a bit wider
            default -> c < 0x250 ? 6 : 8;
        };
    }
}
