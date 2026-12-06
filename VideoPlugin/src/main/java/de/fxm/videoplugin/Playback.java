package de.fxm.videoplugin;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/** Spielt eine Videodatei ueber ffmpeg auf einem Bildschirm ab. */
final class Playback {
    private final VideoPlugin plugin;
    private final Screen screen;
    private final File file;
    private final boolean loop;
    private final int period;
    private final String ffmpeg;
    private final double viewDistSq;
    private final CommandSender sender;

    private final BlockingQueue<byte[]> queue = new ArrayBlockingQueue<>(12);
    private volatile boolean running = true;
    private volatile boolean finished = false;
    private boolean stopped = false;
    private Process process;
    private Thread reader;
    private BukkitTask task;

    Playback(VideoPlugin plugin, Screen screen, File file, boolean loop, int period,
             String ffmpeg, double viewDist, CommandSender sender) {
        this.plugin = plugin;
        this.screen = screen;
        this.file = file;
        this.loop = loop;
        this.period = period;
        this.ffmpeg = ffmpeg;
        this.viewDistSq = viewDist * viewDist;
        this.sender = sender;
    }

    void start() {
        reader = new Thread(this::readLoop, "VideoPlugin-Reader-" + screen.name());
        reader.setDaemon(true);
        reader.start();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, period);
    }

    /** Nur im Hauptthread aufrufen. */
    void stop() {
        if (stopped) {
            return;
        }
        stopped = true;
        running = false;
        if (task != null) {
            task.cancel();
        }
        synchronized (this) {
            if (process != null) {
                process.destroyForcibly();
            }
        }
        if (reader != null) {
            reader.interrupt();
        }
        plugin.forget(this);
        screen.clear();
        screen.send(viewDistSq);
    }

    private void tick() {
        boolean fin = finished;
        byte[] frame = queue.poll();
        if (frame != null) {
            screen.showFrame(frame);
            screen.send(viewDistSq);
        } else if (fin) {
            stop();
        }
    }

    private void readLoop() {
        int w = screen.pixelWidth();
        int h = screen.pixelHeight();
        byte[] raw = new byte[w * h * 3];
        String vf = "fps=20/" + period
                + ",scale=" + w + ":" + h + ":force_original_aspect_ratio=decrease:flags=fast_bilinear"
                + ",pad=" + w + ":" + h + ":(ow-iw)/2:(oh-ih)/2:black";
        List<String> cmd = List.of(ffmpeg, "-loglevel", "error", "-i", file.getAbsolutePath(),
                "-an", "-sn", "-vf", vf, "-pix_fmt", "rgb24", "-f", "rawvideo", "pipe:1");
        try {
            do {
                Process p = new ProcessBuilder(cmd)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
                synchronized (this) {
                    if (!running) {
                        p.destroyForcibly();
                        break;
                    }
                    process = p;
                }
                int frames = 0;
                try (InputStream in = new BufferedInputStream(p.getInputStream(), 1 << 16)) {
                    while (running && readFully(in, raw)) {
                        byte[] out = new byte[w * h];
                        for (int i = 0, j = 0; i < out.length; i++, j += 3) {
                            out[i] = ColorMapper.map(raw[j] & 0xFF, raw[j + 1] & 0xFF, raw[j + 2] & 0xFF);
                        }
                        queue.put(out);
                        frames++;
                    }
                }
                p.destroy();
                if (frames == 0 && running) {
                    error("ffmpeg hat keine Bilder geliefert (Datei defekt oder Format nicht unterstuetzt?).");
                    break;
                }
            } while (running && loop);
        } catch (InterruptedException ignored) {
            // gestoppt
        } catch (IOException e) {
            error("ffmpeg konnte nicht gestartet werden. Ist ffmpeg installiert? (Pfad in config.yml)");
        } finally {
            finished = true;
        }
    }

    private static boolean readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) {
                return false;
            }
            off += n;
        }
        return true;
    }

    private void error(String text) {
        if (!plugin.isEnabled()) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin,
                () -> sender.sendMessage(Component.text(text, NamedTextColor.RED)));
    }
}
