package de.oliver.fancyholograms.api.data.property;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An extra page of a text hologram (pages 2 and after; page 1 is the hologram's own text).
 * Each player sees his own page and turns it by clicking the hologram.
 */
public final class HologramPage {

    private List<String> text;
    private List<String> clickLeft;
    private List<String> clickRight;
    private @Nullable String icon;

    public HologramPage(@NotNull List<String> text) {
        this(text, new ArrayList<>(), new ArrayList<>(), null);
    }

    public HologramPage(@NotNull List<String> text, @NotNull List<String> clickLeft, @NotNull List<String> clickRight, @Nullable String icon) {
        this.text = new ArrayList<>(text);
        this.clickLeft = new ArrayList<>(clickLeft);
        this.clickRight = new ArrayList<>(clickRight);
        this.icon = icon;
    }

    public @NotNull List<String> getText() {
        return text;
    }

    public void setText(@NotNull List<String> text) {
        this.text = new ArrayList<>(text);
    }

    public @NotNull List<String> getClickLeft() {
        return clickLeft;
    }

    public void setClickLeft(@NotNull List<String> clickLeft) {
        this.clickLeft = new ArrayList<>(clickLeft);
    }

    public @NotNull List<String> getClickRight() {
        return clickRight;
    }

    public void setClickRight(@NotNull List<String> clickRight) {
        this.clickRight = new ArrayList<>(clickRight);
    }

    /**
     * @return the item shown above the text of this page (a material name), or null
     */
    public @Nullable String getIcon() {
        return icon;
    }

    public void setIcon(@Nullable String icon) {
        this.icon = icon == null || icon.isBlank() ? null : icon;
    }

    public @NotNull HologramPage copy() {
        return new HologramPage(text, clickLeft, clickRight, icon);
    }

    public static @NotNull HologramPage fromMap(@NotNull Map<?, ?> map) {
        return new HologramPage(strings(map.get("text")), strings(map.get("click_left")), strings(map.get("click_right")),
                map.get("icon") == null ? null : map.get("icon").toString());
    }

    public @NotNull Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("text", new ArrayList<>(text));
        if (!clickLeft.isEmpty()) {
            map.put("click_left", new ArrayList<>(clickLeft));
        }
        if (!clickRight.isEmpty()) {
            map.put("click_right", new ArrayList<>(clickRight));
        }
        if (icon != null) {
            map.put("icon", icon);
        }
        return map;
    }

    private static List<String> strings(@Nullable Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object o : list) {
                out.add(o == null ? "" : o.toString());
            }
        } else if (value != null) {
            out.add(value.toString());
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof HologramPage that)) return false;
        return text.equals(that.text) && clickLeft.equals(that.clickLeft) && clickRight.equals(that.clickRight)
                && java.util.Objects.equals(icon, that.icon);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(text, clickLeft, clickRight, icon);
    }
}
