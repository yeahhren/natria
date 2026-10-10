package net.caffeinemc.mods.sodium.client.gui;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resource.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Map;

public class TextureSizes {
    private static final Map<Identifier, int[]> SIZES = new Object2ObjectOpenHashMap<>();

    public static int[] get(Identifier texture) {
        return SIZES.computeIfAbsent(texture, TextureSizes::load);
    }

    public static void invalidate() {
        SIZES.clear();
    }

    private static int[] load(Identifier texture) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().getResource(texture).asStream()) {
            BufferedImage image = ImageIO.read(stream);
            return new int[] { image.getWidth(), image.getHeight() };
        } catch (Exception e) {
            return new int[] { 16, 16 };
        }
    }
}
