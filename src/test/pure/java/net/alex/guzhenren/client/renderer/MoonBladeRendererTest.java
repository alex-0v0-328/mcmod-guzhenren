package net.alex.guzhenren.client.renderer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity.Variant;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoonBladeRendererTest {

    @Test
    @DisplayName("every variant has its own packaged frame strip")
    void eachVariantHasItsOwnStrip() throws IOException {
        Set<ResourceLocation> seen = new HashSet<>();
        for (Variant variant : Variant.values()) {
            ResourceLocation texture = MoonBladeRenderer.getTexture(variant);
            assertTrue(seen.add(texture), variant + " shares a texture");
            BufferedImage strip = read(texture);
            assertEquals(16, strip.getWidth(), variant.name());
            assertEquals(16 * MoonBladeRenderer.FRAMES, strip.getHeight(), variant.name());
        }
    }

    @Test
    @DisplayName("the moonlight blade reads lighter than the moonglow blade")
    void moonlightIsLighterThanMoonglow() throws IOException {
        assertTrue(lightness(Variant.MOONLIGHT) > lightness(Variant.MOONGLOW));
    }

    @Test
    @DisplayName("every moon blade lights its surroundings at 10 under LambDynamicLights")
    void bladeIsADynamicLight() throws IOException {
        String path = "/assets/guzhenren/dynamiclights/entity/moon_blade.json";
        try (InputStream input = MoonBladeRendererTest.class.getResourceAsStream(path)) {
            assertNotNull(input, "Missing packaged resource " + path);
            JsonObject light = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertEquals("guzhenren:moon_blade", light.getAsJsonObject("match").get("type").getAsString());
            assertEquals(10, light.get("luminance").getAsInt());
        }
    }

    private static double lightness(Variant variant) throws IOException {
        BufferedImage strip = read(MoonBladeRenderer.getTexture(variant));
        long sum = 0;
        int count = 0;
        for (int y = 0; y < strip.getHeight(); y++) {
            for (int x = 0; x < strip.getWidth(); x++) {
                int argb = strip.getRGB(x, y);
                if ((argb >>> 24) == 0) continue;
                sum += ((argb >> 16) & 0xFF) + ((argb >> 8) & 0xFF) + (argb & 0xFF);
                count++;
            }
        }
        return sum / (double) count;
    }

    private static BufferedImage read(ResourceLocation texture) throws IOException {
        String path = "/assets/" + texture.getNamespace() + "/" + texture.getPath();
        try (InputStream input = MoonBladeRendererTest.class.getResourceAsStream(path)) {
            assertNotNull(input, "Missing packaged resource " + path);
            return ImageIO.read(input);
        }
    }
}
