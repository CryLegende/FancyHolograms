package de.oliver.fancyholograms.commands.hologram;

import com.google.common.primitives.Ints;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.data.property.HologramPage;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.commands.Subcommand;
import de.oliver.fancylib.MessageHelper;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * SkyHand: pages, click actions and icons of a text hologram (page 1 is the hologram's own text).
 * <pre>
 * /hologram edit &lt;hologram&gt; page list
 * /hologram edit &lt;hologram&gt; page add
 * /hologram edit &lt;hologram&gt; page remove &lt;page&gt;
 * /hologram edit &lt;hologram&gt; page &lt;page&gt; setLine &lt;line&gt; &lt;text&gt;
 * /hologram edit &lt;hologram&gt; page &lt;page&gt; addLine &lt;text&gt;
 * /hologram edit &lt;hologram&gt; page &lt;page&gt; removeLine &lt;line&gt;
 * /hologram edit &lt;hologram&gt; click &lt;page&gt; &lt;left|right&gt; &lt;action&gt;   (adds an action)
 * /hologram edit &lt;hologram&gt; click &lt;page&gt; &lt;left|right&gt; clear
 * /hologram edit &lt;hologram&gt; icon &lt;page&gt; &lt;item|none&gt;
 * </pre>
 * Actions: next_page, previous_page, page &lt;n&gt;, player_command &lt;command&gt;, console_command &lt;command&gt;.
 */
public class PageCMD implements Subcommand {

    private static final List<String> ACTIONS = List.of("next_page", "previous_page", "page", "player_command", "console_command");

    @Override
    public List<String> tabcompletion(@NotNull CommandSender sender, @Nullable Hologram hologram, @NotNull String[] args) {
        if (hologram == null || !(hologram.getData() instanceof TextHologramData data)) {
            return List.of();
        }
        String what = args[2].toLowerCase(Locale.ROOT);
        List<String> pages = IntStream.rangeClosed(1, data.getPageCount()).mapToObj(Integer::toString).toList();
        if (args.length == 4) {
            if (what.equals("page")) {
                List<String> out = new ArrayList<>(List.of("list", "add", "remove"));
                out.addAll(pages);
                return out;
            }
            return pages;
        }
        if (args.length == 5) {
            return switch (what) {
                case "page" -> args[3].equalsIgnoreCase("remove") ? pages.subList(Math.min(1, pages.size()), pages.size()) : List.of("setLine", "addLine", "removeLine");
                case "click" -> List.of("left", "right");
                case "icon" -> {
                    List<String> out = new ArrayList<>(List.of("none"));
                    Arrays.stream(Material.values()).filter(Material::isItem).map(m -> m.name().toLowerCase(Locale.ROOT)).forEach(out::add);
                    yield out;
                }
                default -> List.of();
            };
        }
        if (args.length == 6 && what.equals("click")) {
            List<String> out = new ArrayList<>(ACTIONS);
            out.add("clear");
            return out;
        }
        return List.of();
    }

    @Override
    public boolean run(@NotNull CommandSender sender, @Nullable Hologram hologram, @NotNull String[] args) {
        if (!sender.hasPermission("fancyholograms.hologram.edit.pages")) {
            MessageHelper.error(sender, "You don't have the required permission to edit the pages of a hologram");
            return false;
        }
        if (hologram == null || !(hologram.getData() instanceof TextHologramData data)) {
            MessageHelper.error(sender, "This command can only be used on text holograms");
            return false;
        }
        String what = args[2].toLowerCase(Locale.ROOT);
        boolean done = switch (what) {
            case "page" -> page(sender, hologram, data, args);
            case "click" -> click(sender, data, args);
            case "icon" -> icon(sender, data, args);
            default -> false;
        };
        if (done) {
            if (FancyHolograms.get().getHologramConfiguration().isSaveOnChangedEnabled()) {
                FancyHolograms.get().getHologramStorage().save(hologram);
            }
            hologram.queueUpdate();
        }
        return done;
    }

    private boolean page(CommandSender sender, Hologram hologram, TextHologramData data, String[] args) {
        String sub = args[3].toLowerCase(Locale.ROOT);
        List<HologramPage> pages = new ArrayList<>(data.getPages().stream().map(HologramPage::copy).toList());
        switch (sub) {
            case "list" -> {
                for (int i = 0; i < data.getPageCount(); i++) {
                    MessageHelper.info(sender, "Page %d: %d line(s)%s, left: %s, right: %s".formatted(i + 1, data.getPageText(i).size(),
                            data.getPageIcon(i) == null ? "" : ", icon " + data.getPageIcon(i),
                            String.join(" | ", data.getPageClickLeft(i)), String.join(" | ", data.getPageClickRight(i))));
                }
                return false;
            }
            case "add" -> {
                pages.add(new HologramPage(List.of("Edit this page with /hologram edit " + hologram.getName() + " page " + (pages.size() + 2) + " setLine 1 <text>")));
                data.setPages(pages);
                MessageHelper.success(sender, "Added page " + (pages.size() + 1));
                return true;
            }
            case "remove" -> {
                Integer n = args.length > 4 ? Ints.tryParse(args[4]) : null;
                if (n == null || n < 2 || n > data.getPageCount()) {
                    MessageHelper.error(sender, "Page 2 to " + data.getPageCount() + " can be removed (page 1 is the hologram's text)");
                    return false;
                }
                pages.remove(n - 2);
                data.setPages(pages);
                MessageHelper.success(sender, "Removed page " + n);
                return true;
            }
            default -> {
                Integer n = Ints.tryParse(sub);
                if (n == null || n < 1 || n > data.getPageCount() || args.length < 5) {
                    MessageHelper.error(sender, "Wrong usage: /hologram edit " + hologram.getName() + " page <list|add|remove|page> ...");
                    return false;
                }
                List<String> lines = new ArrayList<>(data.getPageText(n - 1));
                String action = args[4].toLowerCase(Locale.ROOT);
                switch (action) {
                    case "setline" -> {
                        Integer line = args.length > 5 ? Ints.tryParse(args[5]) : null;
                        if (line == null || line < 1 || line > lines.size() + 1) {
                            MessageHelper.error(sender, "Could not parse line number");
                            return false;
                        }
                        String text = String.join(" ", Arrays.copyOfRange(args, 6, args.length));
                        if (line == lines.size() + 1) {
                            lines.add(text);
                        } else {
                            lines.set(line - 1, text);
                        }
                    }
                    case "addline" -> lines.add(String.join(" ", Arrays.copyOfRange(args, 5, args.length)));
                    case "removeline" -> {
                        Integer line = args.length > 5 ? Ints.tryParse(args[5]) : null;
                        if (line == null || line < 1 || line > lines.size()) {
                            MessageHelper.error(sender, "Could not parse line number");
                            return false;
                        }
                        lines.remove(line - 1);
                    }
                    default -> {
                        MessageHelper.error(sender, "Use setLine, addLine or removeLine");
                        return false;
                    }
                }
                if (n == 1) {
                    data.setText(lines);
                } else {
                    pages.get(n - 2).setText(lines);
                    data.setPages(pages);
                }
                MessageHelper.success(sender, "Changed page " + n);
                return true;
            }
        }
    }

    private boolean click(CommandSender sender, TextHologramData data, String[] args) {
        Integer n = args.length > 3 ? Ints.tryParse(args[3]) : null;
        if (n == null || n < 1 || n > data.getPageCount() || args.length < 6
                || !(args[4].equalsIgnoreCase("left") || args[4].equalsIgnoreCase("right"))) {
            MessageHelper.error(sender, "Wrong usage: /hologram edit <hologram> click <page> <left|right> <action|clear>");
            return false;
        }
        boolean left = args[4].equalsIgnoreCase("left");
        String action = String.join(" ", Arrays.copyOfRange(args, 5, args.length));
        List<String> actions = new ArrayList<>(left ? data.getPageClickLeft(n - 1) : data.getPageClickRight(n - 1));
        if (action.equalsIgnoreCase("clear")) {
            actions.clear();
        } else {
            String type = action.split(" ", 2)[0].toLowerCase(Locale.ROOT);
            if (!ACTIONS.contains(type)) {
                MessageHelper.error(sender, "Unknown action, use: " + String.join(", ", ACTIONS));
                return false;
            }
            actions.add(action);
        }
        if (n == 1) {
            if (left) {
                data.setClickLeft(actions);
            } else {
                data.setClickRight(actions);
            }
        } else {
            List<HologramPage> pages = new ArrayList<>(data.getPages().stream().map(HologramPage::copy).toList());
            if (left) {
                pages.get(n - 2).setClickLeft(actions);
            } else {
                pages.get(n - 2).setClickRight(actions);
            }
            data.setPages(pages);
        }
        MessageHelper.success(sender, "Page " + n + " " + (left ? "left" : "right") + " click: " + (actions.isEmpty() ? "nothing" : String.join(" | ", actions)));
        return true;
    }

    private boolean icon(CommandSender sender, TextHologramData data, String[] args) {
        Integer n = args.length > 3 ? Ints.tryParse(args[3]) : null;
        if (n == null || n < 1 || n > data.getPageCount() || args.length < 5) {
            MessageHelper.error(sender, "Wrong usage: /hologram edit <hologram> icon <page> <item|none>");
            return false;
        }
        String icon = null;
        if (!args[4].equalsIgnoreCase("none")) {
            Material material = Material.matchMaterial(args[4]);
            if (material == null || !material.isItem()) {
                MessageHelper.error(sender, "Could not find item: " + args[4]);
                return false;
            }
            icon = material.name();
        }
        if (n == 1) {
            data.setIcon(icon);
        } else {
            List<HologramPage> pages = new ArrayList<>(data.getPages().stream().map(HologramPage::copy).toList());
            pages.get(n - 2).setIcon(icon);
            data.setPages(pages);
        }
        MessageHelper.success(sender, "Page " + n + " icon: " + (icon == null ? "none" : icon));
        return true;
    }
}
