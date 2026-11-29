package de.oliver.fancyholograms.storage.converter;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.data.property.HologramPage;
import de.oliver.fancyholograms.commands.hologram.CreateCMD;
import de.oliver.fancylib.MessageHelper;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;

/**
 * SkyHand: converts a DecentHolograms hologram with everything it shows: every page, the first-line icon of each page,
 * left and right click actions (page changes and commands), at the same place. DecentHolograms hangs its lines down
 * from its location with a free height per line; a text display stands on its bottom with one line every 0.25 block:
 * the location becomes the bottom of page 1 so the first line keeps its height, and a gap clearly wider than the usual
 * one between two lines becomes an empty line. New holograms get the style of new_holograms in config.yml.
 */
public class DecentHologramsConverter extends HologramConverter {

    private static final String ICON_PREFIX = "#ICON:";
    private static final String FILE_PREFIX = "hologram_";
    private static final double LINE = 0.25;
    private static final File DECENT_HOLOGRAMS_DATA = new File("./plugins/DecentHolograms/holograms/");

    @Override
    public @NotNull String getId() {
        return "DecentHolograms";
    }

    @Override
    public boolean canRunConverter() {
        return DECENT_HOLOGRAMS_DATA.exists();
    }

    @Override
    public @NotNull List<HologramData> convertHolograms(@NotNull HologramConversionSession spec) {
        final List<String> targets = getConvertableHolograms().stream().filter(id -> spec.getTarget().matches(id)).toList();
        if (targets.isEmpty()) {
            throw new RuntimeException("The provided target matches no holograms.");
        }

        final List<HologramData> converted = new ArrayList<>();
        for (String name : targets) {
            final List<String> warnings = new ArrayList<>();
            final HologramData result;
            try {
                result = convert(name, warnings);
            } catch (RuntimeException e) {
                spec.logUnsuccessfulConversion(name, e.getMessage());
                continue;
            }
            for (String warning : warnings) {
                MessageHelper.warning(spec.getInvoker(), name + ": " + warning);
            }
            spec.logSuccessfulConversion(name, result);
            converted.add(result);
        }
        return converted;
    }

    /**
     * Names as /dh shows them: the file name without .yml and without the "hologram_" prefix DecentHolograms removes.
     */
    @Override
    public @NotNull List<String> getConvertableHolograms() {
        final File[] files = DECENT_HOLOGRAMS_DATA.listFiles((dir, file) -> file.endsWith(".yml"));
        if (files == null) {
            return List.of();
        }
        final List<String> names = new ArrayList<>();
        for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 4);
            names.add(name.toLowerCase(Locale.ROOT).startsWith(FILE_PREFIX) && name.length() > FILE_PREFIX.length()
                    ? name.substring(FILE_PREFIX.length()) : name);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private static @NotNull File file(String name) {
        File file = new File(DECENT_HOLOGRAMS_DATA, FILE_PREFIX + name + ".yml");
        return file.isFile() ? file : new File(DECENT_HOLOGRAMS_DATA, name + ".yml");
    }

    private record Line(String text, double height) {
    }

    private record Page(List<String> lines, String icon, double iconHeight, List<String> left, List<String> right, double height) {
    }

    private @NotNull HologramData convert(@NotNull String name, @NotNull List<String> warnings) {
        final File file = file(name);
        if (!file.isFile() || !file.canRead()) {
            throw new RuntimeException("File does not exist or is not readable.");
        }
        final YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        final String[] split = Objects.requireNonNull(yaml.getString("location"), "No location").split(":");
        if (split.length < 4) {
            throw new RuntimeException("Invalid location");
        }
        final World world = Bukkit.getWorld(split[0]);
        if (world == null) {
            throw new RuntimeException("World " + split[0] + " does not exist");
        }
        final double x = Double.parseDouble(split[1]);
        double top = Double.parseDouble(split[2]);
        final double z = Double.parseDouble(split[3]);

        final List<String> flags = upper(yaml.getStringList("flags"));
        final boolean noPlaceholders = flags.contains("DISABLE_PLACEHOLDERS");
        final boolean noUpdates = flags.contains("DISABLE_UPDATING");
        boolean placeholders = false;

        final List<Page> pages = new ArrayList<>();
        int number = 0;
        for (Map<?, ?> page : yaml.getMapList("pages")) {
            number++;
            final List<Line> lines = new ArrayList<>();
            String icon = null;
            double iconHeight = 0;
            double height = 0;
            boolean first = true;
            if (page.get("lines") instanceof List<?> raw) {
                for (Object o : raw) {
                    if (!(o instanceof Map<?, ?> line)) {
                        continue;
                    }
                    String content = line.get("content") == null ? "" : line.get("content").toString();
                    double h = line.get("height") instanceof Number n ? n.doubleValue() : 0.3;
                    height += h;
                    if (content.startsWith(ICON_PREFIX)) {
                        Material material = Material.matchMaterial(content.substring(ICON_PREFIX.length()).trim().split("[ {]")[0]);
                        if (first && material != null && material.isItem()) {
                            icon = material.name();
                            iconHeight = h;
                        } else {
                            warnings.add("page " + number + ": icon '" + content + "' left out");
                        }
                        first = false;
                        continue;
                    }
                    first = false;
                    if (content.startsWith("#")) {
                        warnings.add("page " + number + ": line '" + content + "' left out");
                        lines.add(new Line("", h));
                        continue;
                    }
                    List<String> lineFlags = line.get("flags") instanceof List<?> l ? upper(l.stream().map(String::valueOf).toList()) : List.of();
                    if (content.indexOf('%') >= 0 && !lineFlags.contains("DISABLE_PLACEHOLDERS")) {
                        placeholders = true;
                    }
                    lines.add(new Line(colorCycle(content), h));
                }
            }
            pages.add(new Page(layout(lines), icon, iconHeight, actions(name, number, page.get("actions"), "LEFT", warnings),
                    actions(name, number, page.get("actions"), "RIGHT", warnings), height));
        }
        if (pages.isEmpty()) {
            throw new RuntimeException("There are no pages");
        }

        final Page first = pages.getFirst();
        if (yaml.getBoolean("down-origin", false)) {
            top += first.height(); // DecentHolograms put the bottom of the hologram at its location
        }
        final double iconSpace = first.icon() != null ? FancyHolograms.get().getFhConfiguration().getPagesIconHeight() : 0;
        final double bottom = top - iconSpace - LINE * first.lines().size() + 0.025;

        final TextHologramData data = new TextHologramData(name, new Location(world, x, bottom, z, (float) yaml.getDouble("facing", 0), 0f));
        CreateCMD.applyNewHologramStyle(data);
        data.setText(first.lines().isEmpty() ? List.of("") : first.lines());
        data.setClickLeft(first.left());
        data.setClickRight(first.right());
        data.setIcon(first.icon());
        final List<HologramPage> extra = new ArrayList<>();
        for (Page page : pages.subList(1, pages.size())) {
            extra.add(new HologramPage(page.lines(), page.left(), page.right(), page.icon()));
        }
        data.setPages(extra);
        if (yaml.contains("display-range")) {
            data.setVisibilityDistance(Math.max(1, (int) Math.round(yaml.getDouble("display-range"))));
        }
        // DecentHolograms counts in ticks
        final int interval = yaml.getInt("update-interval", 20);
        data.setTextUpdateInterval(placeholders && !noPlaceholders && !noUpdates ? Math.max(50, interval * 50) : -1);
        data.setPersistent(true);
        return data;
    }

    /**
     * Lines at the fixed pitch of a text display from lines with free heights. Empty lines only count by their
     * height. The usual gap is the low median of the gaps between two written lines; a gap at least half a line wider
     * adds one empty line per extra line.
     */
    static List<String> layout(List<Line> lines) {
        final List<String> texts = new ArrayList<>();
        final List<Double> tops = new ArrayList<>();
        double d = 0;
        for (Line line : lines) {
            if (!line.text().isEmpty()) {
                texts.add(line.text());
                tops.add(d);
            }
            d += line.height();
        }
        if (texts.isEmpty()) {
            return List.of();
        }
        final List<Double> gaps = new ArrayList<>();
        for (int i = 1; i < tops.size(); i++) {
            gaps.add(tops.get(i) - tops.get(i - 1));
        }
        double usual = LINE;
        if (!gaps.isEmpty()) {
            List<Double> sorted = new ArrayList<>(gaps);
            sorted.sort(Double::compare);
            usual = sorted.get((sorted.size() - 1) / 2);
        }
        // DecentHolograms reads each line on its own; here the text is read as one block and a colour would run over
        // into the next line: every line starts again from plain white
        final List<String> out = new ArrayList<>();
        out.add("&r" + texts.getFirst());
        for (int i = 1; i < texts.size(); i++) {
            long empty = Math.round((gaps.get(i - 1) - usual) / LINE);
            for (long k = 0; k < empty; k++) {
                out.add("&r");
            }
            out.add("&r" + texts.get(i));
        }
        return out;
    }

    private static List<String> actions(String name, int number, Object section, String type, List<String> warnings) {
        final List<String> out = new ArrayList<>();
        if (!(section instanceof Map<?, ?> map) || !(map.get(type) instanceof List<?> list)) {
            return out;
        }
        for (Object o : list) {
            String raw = String.valueOf(o).trim();
            String action = action(name, raw);
            if (action == null) {
                warnings.add("page " + number + ": action '" + raw + "' left out");
            } else {
                out.add(action);
            }
        }
        return out;
    }

    /**
     * A DecentHolograms action in our words; null when there is no equivalent (a page of another hologram, sounds...).
     */
    static @Nullable String action(String name, String raw) {
        final int colon = raw.indexOf(':');
        final String type = (colon < 0 ? raw : raw.substring(0, colon)).trim().toUpperCase(Locale.ROOT);
        final String data = colon < 0 ? "" : raw.substring(colon + 1).trim();
        return switch (type) {
            case "NEXT_PAGE", "PREV_PAGE" -> !data.isEmpty() && !self(name, data) ? null : type.equals("NEXT_PAGE") ? "next_page" : "previous_page";
            case "PAGE" -> {
                String[] parts = data.split(":");
                if (parts.length == 2 && !self(name, parts[0])) {
                    yield null;
                }
                yield "page " + parts[parts.length - 1].trim();
            }
            case "COMMAND" -> "player_command " + data.replace("%player_name%", "{player}");
            case "CONSOLE" -> "console_command " + data.replace("%player_name%", "{player}");
            default -> null;
        };
    }

    private static boolean self(String name, String target) {
        return target.equals(name) || target.equals(FILE_PREFIX + name);
    }

    /**
     * DecentHolograms' &u (the text cycles through colours) becomes a random colour among the same six, read again at
     * every text refresh, when the RandomColor placeholder expansion is installed; otherwise it is dropped.
     */
    private static String colorCycle(String line) {
        if (!line.contains("&u")) {
            return line;
        }
        boolean randomColor = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")
                && me.clip.placeholderapi.PlaceholderAPIPlugin.getInstance().getLocalExpansionManager().getExpansion("randomcolor") != null;
        return line.replace("&u", randomColor ? "%randomcolor_selected_c,6,e,a,b,d%" : "");
    }

    private static List<String> upper(List<String> list) {
        return list.stream().map(s -> s.toUpperCase(Locale.ROOT)).toList();
    }
}
