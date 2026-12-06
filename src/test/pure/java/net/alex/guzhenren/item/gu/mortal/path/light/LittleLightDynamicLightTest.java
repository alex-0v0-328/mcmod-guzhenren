package net.alex.guzhenren.item.gu.mortal.path.light;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 小光蛊[Little Light Gu]的 LambDynamicLights 资源：光源是带小光效果的玩家，亮度 15；小光蛊物品本身不声明光源。 */

class LittleLightDynamicLightTest {

    private static final String ENTITY = "/assets/guzhenren/dynamiclights/entity/little_light_gu_player.json";
    private static final String ITEM = "/assets/guzhenren/dynamiclights/item/little_light_gu.json";

    @Test
    @DisplayName("the player source matches a player carrying the little light effect at luminance 15")
    void thePlayerSourceMatchesTheLightEffectAtFifteen() throws IOException {
        try (InputStream input = LittleLightDynamicLightTest.class.getResourceAsStream(ENTITY)) {
            assertNotNull(input, "Missing packaged resource " + ENTITY);
            JsonObject light = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonObject match = light.getAsJsonObject("match");
            assertEquals("minecraft:player", match.get("type").getAsString());
            JsonObject effects = match.getAsJsonObject("effects");
            assertEquals(Set.of("guzhenren:little_light_gu"), effects.keySet());
            assertEquals(0, effects.getAsJsonObject("guzhenren:little_light_gu").size(),
                    "the match narrows the effect further");
            assertEquals(15, light.get("luminance").getAsInt());
        }
    }

    @Test
    @DisplayName("the little light Gu item declares no light source of its own")
    void theItemDeclaresNoLightSource() {
        assertNull(LittleLightDynamicLightTest.class.getResource(ITEM), "the item gained a light source: " + ITEM);
    }
}
