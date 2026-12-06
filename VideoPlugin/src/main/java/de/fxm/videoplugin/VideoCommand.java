package de.fxm.videoplugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class VideoCommand implements CommandExecutor, TabCompleter {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private final VideoPlugin plugin;

    VideoCommand(VideoPlugin plugin) {
        this.plugin = plugin;
    }

    private static void msg(CommandSender s, NamedTextColor c, String text) {
        s.sendMessage(Component.text(text, c));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(sender, args);
            case "delete" -> delete(sender, args);
            case "play" -> play(sender, args);
            case "stop" -> stop(sender, args);
            case "list" -> list(sender);
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender s) {
        msg(s, NamedTextColor.GOLD, "VideoPlugin:");
        msg(s, NamedTextColor.YELLOW, "/video create <Name> <Breite> <Hoehe>  (auf Wand-Ecke unten links schauen)");
        msg(s, NamedTextColor.YELLOW, "/video play <Name> <Datei> [loop]");
        msg(s, NamedTextColor.YELLOW, "/video stop <Name>");
        msg(s, NamedTextColor.YELLOW, "/video delete <Name>");
        msg(s, NamedTextColor.YELLOW, "/video list");
    }

    private void create(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            msg(sender, NamedTextColor.RED, "Das geht nur ingame.");
            return;
        }
        if (args.length < 4) {
            msg(sender, NamedTextColor.RED, "Benutzung: /video create <Name> <Breite> <Hoehe>");
            return;
        }
        String name = args[1];
        if (!NAME.matcher(name).matches()) {
            msg(sender, NamedTextColor.RED, "Name: nur Buchstaben, Zahlen, _ und - (max. 32 Zeichen).");
            return;
        }
        if (plugin.screens().get(name) != null) {
            msg(sender, NamedTextColor.RED, "Diesen Bildschirm gibt es schon.");
            return;
        }
        int cols;
        int rows;
        try {
            cols = Integer.parseInt(args[2]);
            rows = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            msg(sender, NamedTextColor.RED, "Breite und Hoehe müssen Zahlen sein.");
            return;
        }
        int max = plugin.getConfig().getInt("max-tiles", 48);
        if (cols < 1 || rows < 1 || cols * rows > max) {
            msg(sender, NamedTextColor.RED, "Größe ungültig (max. " + max + " Karten insgesamt).");
            return;
        }
        RayTraceResult hit = p.rayTraceBlocks(6.0);
        if (hit == null || hit.getHitBlock() == null || hit.getHitBlockFace() == null) {
            msg(sender, NamedTextColor.RED, "Schau auf die Wand (max. 6 Blöcke entfernt).");
            return;
        }
        BlockFace face = hit.getHitBlockFace();
        if (face != BlockFace.NORTH && face != BlockFace.SOUTH
                && face != BlockFace.EAST && face != BlockFace.WEST) {
            msg(sender, NamedTextColor.RED, "Das geht nur an senkrechten Wänden.");
            return;
        }
        Block base = hit.getHitBlock().getRelative(face);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                Block b = Screen.block(base.getWorld(), base.getX(), base.getY(), base.getZ(), face, rows, col, row);
                String pos = b.getX() + " " + b.getY() + " " + b.getZ();
                if (!b.getType().isAir()) {
                    msg(sender, NamedTextColor.RED, "Im Weg: Block bei " + pos + " ist nicht frei.");
                    return;
                }
                if (!b.getRelative(face.getOppositeFace()).getType().isSolid()) {
                    msg(sender, NamedTextColor.RED, "Dahinter ist keine Wand bei " + pos + ".");
                    return;
                }
            }
        }
        Screen s = Screen.create(name, base.getWorld(), base.getX(), base.getY(), base.getZ(), face, cols, rows);
        plugin.screens().add(s);
        s.clear();
        s.send(plugin.viewDistSq());
        msg(sender, NamedTextColor.GREEN, "Bildschirm '" + name + "' erstellt (" + cols + "x" + rows
                + "). Abspielen: /video play " + name + " <Datei>");
    }

    private void delete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            msg(sender, NamedTextColor.RED, "Benutzung: /video delete <Name>");
            return;
        }
        Screen s = plugin.screens().get(args[1]);
        if (s == null) {
            msg(sender, NamedTextColor.RED, "Diesen Bildschirm gibt es nicht.");
            return;
        }
        plugin.stop(s.name());
        s.removeFrames();
        plugin.screens().remove(s.name());
        msg(sender, NamedTextColor.GREEN, "Bildschirm '" + s.name() + "' gelöscht.");
    }

    private void play(CommandSender sender, String[] args) {
        if (args.length < 3) {
            msg(sender, NamedTextColor.RED, "Benutzung: /video play <Name> <Datei> [loop]");
            return;
        }
        Screen s = plugin.screens().get(args[1]);
        if (s == null) {
            msg(sender, NamedTextColor.RED, "Diesen Bildschirm gibt es nicht.");
            return;
        }
        int end = args.length;
        boolean loop = false;
        if (end > 3 && args[end - 1].equalsIgnoreCase("loop")) {
            loop = true;
            end--;
        }
        String fileName = String.join(" ", Arrays.copyOfRange(args, 2, end));
        File f = plugin.resolveVideo(fileName);
        if (f == null) {
            msg(sender, NamedTextColor.RED, "Datei '" + fileName + "' nicht gefunden. Lege sie in "
                    + plugin.videoFolder().getPath() + " ab.");
            return;
        }
        plugin.play(s, f, loop, sender);
        msg(sender, NamedTextColor.GREEN, "Spiele '" + f.getName() + "' auf '" + s.name() + "'"
                + (loop ? " (Schleife)" : "") + ".");
    }

    private void stop(CommandSender sender, String[] args) {
        if (args.length < 2) {
            msg(sender, NamedTextColor.RED, "Benutzung: /video stop <Name>");
            return;
        }
        Screen s = plugin.screens().get(args[1]);
        if (s == null) {
            msg(sender, NamedTextColor.RED, "Diesen Bildschirm gibt es nicht.");
            return;
        }
        plugin.stop(s.name());
        msg(sender, NamedTextColor.GREEN, "Gestoppt.");
    }

    private void list(CommandSender sender) {
        msg(sender, NamedTextColor.GOLD, "Bildschirme:");
        if (plugin.screens().all().isEmpty()) {
            msg(sender, NamedTextColor.GRAY, "  (keine)");
        }
        for (Screen s : plugin.screens().all()) {
            msg(sender, NamedTextColor.YELLOW, "  " + s.name() + " (" + s.cols() + "x" + s.rows() + ")"
                    + (plugin.isPlaying(s.name()) ? " - läuft" : ""));
        }
        msg(sender, NamedTextColor.GOLD, "Videos in " + plugin.videoFolder().getPath() + ":");
        List<String> vids = plugin.listVideos();
        if (vids.isEmpty()) {
            msg(sender, NamedTextColor.GRAY, "  (keine)");
        }
        for (String v : vids) {
            msg(sender, NamedTextColor.YELLOW, "  " + v);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("create", "delete", "play", "stop", "list"));
        } else if (args.length == 2 && !args[0].equalsIgnoreCase("create") && !args[0].equalsIgnoreCase("list")) {
            for (Screen s : plugin.screens().all()) {
                out.add(s.name());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("play")) {
            out.addAll(plugin.listVideos());
        } else if (args.length == 4 && args[0].equalsIgnoreCase("play")) {
            out.add("loop");
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
