package de.fxm.videoplugin;

import org.bukkit.map.MapPalette;

import java.awt.Color;
import java.util.Arrays;

/** Wandelt RGB-Farben schnell in Minecraft-Kartenfarben um (mit Cache). */
final class ColorMapper {
    private static final int[] LUT = new int[32768];

    static {
        Arrays.fill(LUT, -1);
    }

    private ColorMapper() {
    }

    @SuppressWarnings("deprecation")
    static byte map(int r, int g, int b) {
        int key = ((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3);
        int v = LUT[key];
        if (v < 0) {
            Color c = new Color((r & 0xF8) | 4, (g & 0xF8) | 4, (b & 0xF8) | 4);
            v = MapPalette.matchColor(c) & 0xFF;
            LUT[key] = v;
        }
        return (byte) v;
    }
}
