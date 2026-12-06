package de.fxm.videoplugin;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.map.MapView;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ScreenManager {
    private final VideoPlugin plugin;
    private final File file;
    private final Map<String, Screen> screens = new LinkedHashMap<>();

    ScreenManager(VideoPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "screens.yml");
    }

    Screen get(String name) {
        for (Map.Entry<String, Screen> e : screens.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    Collection<Screen> all() {
        return screens.values();
    }

    void add(Screen s) {
        screens.put(s.name(), s);
        save();
    }

    void remove(String name) {
        Screen s = get(name);
        if (s != null) {
            screens.remove(s.name());
            save();
        }
    }

    @SuppressWarnings("deprecation")
    void load() {
        screens.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("screens");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            try {
                World world = Bukkit.getWorld(s.getString("world", ""));
                if (world == null) {
                    plugin.getLogger().warning("Bildschirm '" + key + "': Welt nicht gefunden, uebersprungen.");
                    continue;
                }
                BlockFace face = BlockFace.valueOf(s.getString("face", "SOUTH"));
                List<Integer> ids = s.getIntegerList("maps");
                MapView[] views = new MapView[ids.size()];
                boolean ok = true;
                for (int i = 0; i < views.length; i++) {
                    views[i] = Bukkit.getMap(ids.get(i));
                    if (views[i] == null) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) {
                    plugin.getLogger().warning("Bildschirm '" + key + "': Karten fehlen, uebersprungen.");
                    continue;
                }
                Screen screen = new Screen(key, world, s.getInt("x"), s.getInt("y"), s.getInt("z"),
                        face, s.getInt("cols"), s.getInt("rows"), views);
                screen.clear();
                screens.put(key, screen);
            } catch (Exception ex) {
                plugin.getLogger().warning("Bildschirm '" + key + "' konnte nicht geladen werden: " + ex.getMessage());
            }
        }
    }

    void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Screen s : screens.values()) {
            String p = "screens." + s.name() + ".";
            cfg.set(p + "world", s.world().getName());
            cfg.set(p + "x", s.x());
            cfg.set(p + "y", s.y());
            cfg.set(p + "z", s.z());
            cfg.set(p + "face", s.face().name());
            cfg.set(p + "cols", s.cols());
            cfg.set(p + "rows", s.rows());
            cfg.set(p + "maps", java.util.Arrays.stream(s.mapIds()).boxed().toList());
        }
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("screens.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
