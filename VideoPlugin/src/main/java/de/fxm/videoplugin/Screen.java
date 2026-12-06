package de.fxm.videoplugin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.util.ArrayList;
import java.util.Arrays;

/** Ein Bildschirm aus cols x rows Item-Frames mit Karten. */
public final class Screen {
    static final int TILE = 128;

    private final String name;
    private final World world;
    private final int x, y, z; // Block unten links (vor der Wand)
    private final BlockFace face;
    private final int cols, rows;
    private final MapView[] views;
    private final TileRenderer[] renderers;

    Screen(String name, World world, int x, int y, int z, BlockFace face, int cols, int rows, MapView[] views) {
        this.name = name;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
        this.cols = cols;
        this.rows = rows;
        this.views = views;
        this.renderers = new TileRenderer[views.length];
        for (int i = 0; i < views.length; i++) {
            renderers[i] = new TileRenderer();
            for (MapRenderer old : new ArrayList<>(views[i].getRenderers())) {
                views[i].removeRenderer(old);
            }
            views[i].addRenderer(renderers[i]);
            views[i].setTrackingPosition(false);
        }
    }

    static Screen create(String name, World world, int x, int y, int z, BlockFace face, int cols, int rows) {
        MapView[] views = new MapView[cols * rows];
        for (int i = 0; i < views.length; i++) {
            views[i] = Bukkit.createMap(world);
        }
        Screen s = new Screen(name, world, x, y, z, face, cols, rows, views);
        s.spawnFrames();
        return s;
    }

    static Block block(World w, int x, int y, int z, BlockFace face, int rows, int col, int row) {
        int rx = face.getModZ();
        int rz = -face.getModX();
        return w.getBlockAt(x + rx * col, y + (rows - 1 - row), z + rz * col);
    }

    private Block blockAt(int col, int row) {
        return block(world, x, y, z, face, rows, col, row);
    }

    private void spawnFrames() {
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                Block b = blockAt(col, row);
                ItemStack item = new ItemStack(Material.FILLED_MAP);
                MapMeta meta = (MapMeta) item.getItemMeta();
                meta.setMapView(views[idx]);
                item.setItemMeta(meta);
                world.spawn(b.getLocation(), ItemFrame.class, fr -> {
                    fr.setFacingDirection(face, true);
                    fr.setItem(item, false);
                    fr.setVisible(false);
                    fr.setFixed(true);
                    fr.setInvulnerable(true);
                });
            }
        }
    }

    void removeFrames() {
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                Location c = blockAt(col, row).getLocation().add(0.5, 0.5, 0.5);
                for (ItemFrame fr : world.getNearbyEntitiesByType(ItemFrame.class, c, 0.6)) {
                    if (fr.getFacing() == face) {
                        fr.remove();
                    }
                }
            }
        }
    }

    /** Zeigt ein komplettes Bild (pixelWidth x pixelHeight, Kartenfarben) an. */
    void showFrame(byte[] full) {
        int fullW = pixelWidth();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                TileRenderer r = renderers[row * cols + col];
                for (int yy = 0; yy < TILE; yy++) {
                    System.arraycopy(full, (row * TILE + yy) * fullW + col * TILE, r.pixels, yy * TILE, TILE);
                }
                r.has = true;
            }
        }
    }

    void clear() {
        byte black = ColorMapper.map(0, 0, 0);
        for (TileRenderer r : renderers) {
            Arrays.fill(r.pixels, black);
            r.has = true;
        }
    }

    /** Schickt die aktuellen Karten an alle Spieler in der Naehe. */
    void send(double maxDistSq) {
        Location center = blockAt(cols / 2, rows / 2).getLocation();
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= maxDistSq) {
                for (MapView v : views) {
                    p.sendMap(v);
                }
            }
        }
    }

    public String name() { return name; }
    public World world() { return world; }
    public int x() { return x; }
    public int y() { return y; }
    public int z() { return z; }
    public BlockFace face() { return face; }
    public int cols() { return cols; }
    public int rows() { return rows; }
    public int pixelWidth() { return cols * TILE; }
    public int pixelHeight() { return rows * TILE; }

    @SuppressWarnings("deprecation")
    public int[] mapIds() {
        int[] ids = new int[views.length];
        for (int i = 0; i < views.length; i++) {
            ids[i] = views[i].getId();
        }
        return ids;
    }

    private static final class TileRenderer extends MapRenderer {
        final byte[] pixels = new byte[TILE * TILE];
        volatile boolean has = false;

        TileRenderer() {
            super(false);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void render(MapView map, MapCanvas canvas, Player player) {
            if (!has) {
                return;
            }
            for (int yy = 0; yy < TILE; yy++) {
                for (int xx = 0; xx < TILE; xx++) {
                    canvas.setPixel(xx, yy, pixels[yy * TILE + xx]);
                }
            }
        }
    }
}
