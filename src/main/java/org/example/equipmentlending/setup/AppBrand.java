package org.example.equipmentlending.setup;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import javax.swing.*;
public final class AppBrand {
    private AppBrand() {}
    public static BufferedImage image() {
        try (var in = AppBrand.class.getResourceAsStream("/branding/app.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (java.io.IOException e) { return null; }
    }
    public static void apply(Window window) {
        var image = image();
        if (image == null) return;
        var icons = new ArrayList<Image>();
        for (int size : new int[]{16,24,32,48,64,128,256}) icons.add(image.getScaledInstance(size,size,Image.SCALE_SMOOTH));
        window.setIconImages(icons);
    }
}
