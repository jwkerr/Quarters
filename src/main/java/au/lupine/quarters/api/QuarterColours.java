package au.lupine.quarters.api;

import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.util.Comparator;
import java.util.Map;

/** Named colours accepted by the quarter colour command. */
public final class QuarterColours {
    public static final Map<String, Color> COLOURS = Map.ofEntries(
            Map.entry("white", new Color(249, 255, 254)),
            Map.entry("light_gray", new Color(157, 157, 151)),
            Map.entry("gray", new Color(71, 79, 82)),
            Map.entry("black", new Color(29, 29, 33)),
            Map.entry("red", new Color(176, 46, 38)),
            Map.entry("orange", new Color(249, 128, 29)),
            Map.entry("yellow", new Color(254, 216, 61)),
            Map.entry("lime", new Color(128, 199, 31)),
            Map.entry("green", new Color(94, 124, 22)),
            Map.entry("cyan", new Color(22, 156, 156)),
            Map.entry("light_blue", new Color(58, 179, 218)),
            Map.entry("blue", new Color(60, 68, 170)),
            Map.entry("purple", new Color(137, 50, 184)),
            Map.entry("magenta", new Color(199, 78, 189)),
            Map.entry("pink", new Color(243, 139, 170)),
            Map.entry("brown", new Color(131, 84, 50))
    );

    private QuarterColours() {}

    /** Returns the palette name with the smallest squared RGB distance. */
    public static @NotNull String closestName(@NotNull Color colour) {
        return COLOURS.entrySet().stream()
                .min(Comparator.<Map.Entry<String, Color>>comparingInt(entry -> distanceSquared(colour, entry.getValue()))
                        .thenComparing(Map.Entry::getKey))
                .orElseThrow()
                .getKey();
    }

    private static int distanceSquared(@NotNull Color first, @NotNull Color second) {
        int red = first.getRed() - second.getRed();
        int green = first.getGreen() - second.getGreen();
        int blue = first.getBlue() - second.getBlue();
        return red * red + green * green + blue * blue;
    }
}
