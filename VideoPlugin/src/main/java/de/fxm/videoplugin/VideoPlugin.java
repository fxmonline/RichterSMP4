package de.fxm.videoplugin;

import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class VideoPlugin extends JavaPlugin {
    private static final List<String> EXTENSIONS =
            List.of("mp4", "mkv", "webm", "avi", "mov", "m4v", "gif");

    private File videoFolder;
    private ScreenManager screens;
    private final Map<String, Playback> playbacks = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        videoFolder = new File(getDataFolder(), "videos");
        if (!videoFolder.exists() && !videoFolder.mkdirs()) {
            getLogger().warning("Video-Ordner konnte nicht erstellt werden: " + videoFolder);
        }
        screens = new ScreenManager(this);
        screens.load();

        VideoCommand handler = new VideoCommand(this);
        PluginCommand cmd = getCommand("video");
        if (cmd != null) {
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
        getLogger().info("Video-Ordner: " + videoFolder.getAbsolutePath());
    }

    @Override
    public void onDisable() {
        for (Playback pb : new ArrayList<>(playbacks.values())) {
            pb.stop();
        }
        playbacks.clear();
    }

    ScreenManager screens() {
        return screens;
    }

    File videoFolder() {
        return videoFolder;
    }

    void play(Screen s, File f, boolean loop, CommandSender sender) {
        stop(s.name());
        int fps = Math.max(1, getConfig().getInt("fps", 10));
        int period = Math.max(1, (int) Math.round(20.0 / fps));
        Playback pb = new Playback(this, s, f, loop, period,
                getConfig().getString("ffmpeg", "ffmpeg"),
                getConfig().getDouble("view-distance", 48), sender);
        playbacks.put(s.name(), pb);
        pb.start();
    }

    void stop(String name) {
        Playback pb = playbacks.remove(name);
        if (pb != null) {
            pb.stop();
        }
    }

    void forget(Playback pb) {
        playbacks.values().remove(pb);
    }

    boolean isPlaying(String name) {
        return playbacks.containsKey(name);
    }

    double viewDistSq() {
        double d = getConfig().getDouble("view-distance", 48);
        return d * d;
    }

    /** Liefert die Datei nur, wenn sie wirklich im Video-Ordner liegt. */
    File resolveVideo(String fileName) {
        File f = new File(videoFolder, fileName);
        try {
            String base = videoFolder.getCanonicalPath() + File.separator;
            if (!f.getCanonicalPath().startsWith(base)) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        return f.isFile() ? f : null;
    }

    List<String> listVideos() {
        File[] files = videoFolder.listFiles();
        List<String> out = new ArrayList<>();
        if (files != null) {
            for (File f : files) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                int dot = n.lastIndexOf('.');
                if (f.isFile() && dot > 0 && EXTENSIONS.contains(n.substring(dot + 1))) {
                    out.add(f.getName());
                }
            }
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }
}
