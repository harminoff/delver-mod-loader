import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Makes the Workshop page's pictures and the preview from plain screenshots:
 *
 *   java tools\workshop\MakePictures.java test\shots workshop
 *
 * test\shots has page-menu, page-list and page-rows (tests\page.txt), and page-folder: a File Explorer window, 1500 by 900,
 * showing a copy of the item with Install.cmd picked out. Only the list of files is taken from that one: the rest of
 * such a window shows names from the PC it was taken on. If Explorer lays its window out another way, change LIST and ROW.
 */
public final class MakePictures {
    private static final int[] LIST = {564, 136, 602, 312}, ROW = {564, 223, 598, 24};
    private static final Color GOLD = new Color(0xEDC931), PAPER = new Color(0x1B1A1D), GREY = new Color(0xB8B4AC);

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        File from = new File(args[0]), to = new File(args[1]), pictures = new File(to, "screenshots");
        pictures.mkdirs();
        BufferedImage menu = ImageIO.read(new File(from, "page-menu.png"));
        folder(ImageIO.read(new File(from, "page-folder.png")), new File(pictures, "screenshot-1-double-click-install.png"));

        BufferedImage pointed = copy(menu);
        Graphics2D g = graphics(pointed);
        ring(g, 764, 575, 286, 70);
        g.dispose();
        ImageIO.write(captioned(pointed, "It worked: the main menu has a Mod Tools button"), "png", new File(pictures, "screenshot-2-mod-tools-button.png"));
        ImageIO.write(captioned(ImageIO.read(new File(from, "page-list.png")), "The tools of all your mods, in one list (here: an example mod's)"), "png",
                new File(pictures, "screenshot-3-mod-tools.png"));
        ImageIO.write(captioned(ImageIO.read(new File(from, "page-rows.png")), "A tool opens inside the game, for mouse, keyboard or controller (an example)"), "png",
                new File(pictures, "screenshot-4-a-tool.png"));
        preview(menu, new File(to, "modPreview.png"));
    }

    private static void folder(BufferedImage window, File to) throws IOException {
        BufferedImage made = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(made);
        g.setColor(PAPER);
        g.fillRect(0, 0, 1280, 720);
        g.setFont(new Font("Segoe UI", Font.BOLD, 34));
        g.setColor(Color.WHITE);
        g.drawString("Set it up once: double-click Install in the mod's folder", 60, 66);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 23));
        g.setColor(GREY);
        g.drawString("In Steam: right-click Delver > Manage > Browse local files. Click steamapps in the bar at the top, then open", 60, 110);
        g.setFont(new Font("Segoe UI", Font.BOLD, 23));
        g.setColor(GOLD);
        g.drawString("workshop  >  content  >  249630  >  this mod's number", 60, 143);
        double scale = 1.72;
        int x = 122, y = 170;
        g.drawImage(window.getSubimage(LIST[0], LIST[1], LIST[2], LIST[3]), x, y, (int) (LIST[2] * scale), (int) (LIST[3] * scale), null);
        g.setColor(new Color(0x55524C));
        g.drawRect(x - 1, y - 1, (int) (LIST[2] * scale) + 1, (int) (LIST[3] * scale) + 1);
        ring(g, x + (int) ((ROW[0] - LIST[0]) * scale) - 5, y + (int) ((ROW[1] - LIST[1]) * scale) - 5, (int) (ROW[2] * scale) + 10, (int) (ROW[3] * scale) + 10);
        g.dispose();
        ImageIO.write(made, "png", to);
    }

    /** The title over the game's menu, with the button the mod adds. */
    private static void preview(BufferedImage menu, File to) throws IOException {
        BufferedImage made = new BufferedImage(800, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(made);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        // The right of the menu's scene, without the save slots.
        g.drawImage(menu.getSubimage(1052, 0, 228, 228), 0, 0, 800, 800, null);
        g.setColor(new Color(12, 10, 20, 70));
        g.fillRect(0, 0, 800, 800);
        letters(g, "HARMINOFF'S", 96, 6, GOLD);
        letters(g, "MOD", 210, 10, Color.WHITE);
        letters(g, "LOADER", 370, 10, Color.WHITE);
        BufferedImage button = menu.getSubimage(774, 584, 266, 52);
        g.drawImage(button, 400 - 266, 610, 532, 104, null);
        g.dispose();
        ImageIO.write(made, "png", to);
    }

    /** One line of blocky letters across the middle: small ones without smoothing, each dot of them made that large. */
    private static void letters(Graphics2D g, String text, int top, int dot, Color colour) {
        BufferedImage small = new BufferedImage(200, 40, BufferedImage.TYPE_INT_ARGB);
        Graphics2D s = small.createGraphics();
        s.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        s.setFont(new Font("Verdana", Font.BOLD, 14));
        s.setColor(Color.WHITE);
        s.drawString(text, 4, 24);
        s.dispose();
        int left = 200, right = 0, up = 40, down = 0;
        for (int y = 0; y < 40; y++) for (int x = 0; x < 200; x++) {
            if (small.getRGB(x, y) >>> 24 == 0) continue;
            left = Math.min(left, x);
            right = Math.max(right, x);
            up = Math.min(up, y);
            down = Math.max(down, y);
        }
        int x0 = 400 - (right - left + 1) * dot / 2;
        for (int pass = 0; pass < 2; pass++) {
            g.setColor(pass == 0 ? new Color(0x120E16) : colour);
            for (int y = up; y <= down; y++) for (int x = left; x <= right; x++) {
                if (small.getRGB(x, y) >>> 24 == 0) continue;
                int px = x0 + (x - left) * dot, py = top + (y - up) * dot;
                if (pass == 0) g.fillRect(px - dot / 2, py - dot / 2, dot * 2, dot * 2 + dot / 2);
                else g.fillRect(px, py, dot, dot);
            }
        }
    }

    private static void ring(Graphics2D g, int x, int y, int wide, int high) {
        g.setStroke(new BasicStroke(9f));
        g.setColor(new Color(0, 0, 0, 150));
        g.draw(new RoundRectangle2D.Float(x, y, wide, high, 18, 18));
        g.setStroke(new BasicStroke(5f));
        g.setColor(GOLD);
        g.draw(new RoundRectangle2D.Float(x, y, wide, high, 18, 18));
    }

    private static Graphics2D graphics(BufferedImage on) {
        Graphics2D g = on.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    /** The picture, and under it a line of words. */
    private static BufferedImage captioned(BufferedImage of, String words) {
        BufferedImage made = new BufferedImage(of.getWidth(), of.getHeight() + 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(made);
        g.setColor(PAPER);
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        g.drawImage(of, 0, 0, null);
        g.setFont(new Font("Segoe UI", Font.BOLD, 26));
        g.setColor(Color.WHITE);
        g.drawString(words, (made.getWidth() - g.getFontMetrics().stringWidth(words)) / 2, of.getHeight() + 41);
        g.dispose();
        return made;
    }

    private static BufferedImage copy(BufferedImage of) {
        BufferedImage made = new BufferedImage(of.getWidth(), of.getHeight(), BufferedImage.TYPE_INT_RGB);
        made.createGraphics().drawImage(of, 0, 0, null);
        return made;
    }
}
