package net.alex.guzhenren.item.gu.mortal.path.light;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 小光蛊[Little Light Gu]的 LambDynamicLights 资源：光源是带小光效果的玩家，亮度 15；{@code dynamiclights} 下没有任何
 * 光源按物品 ID 或物品标签匹配到小光蛊物品（未点亮时拿在手上不发光）。扫描本身用 {@code fixtures/dynamiclights} 里的
 * 物品光源夹具做正向对照。
 */

class LittleLightDynamicLightTest {

    private static final String ROOT = "/assets/guzhenren/dynamiclights";
    private static final String FIXTURES = "/fixtures/dynamiclights";
    private static final String ENTITY = ROOT + "/entity/little_light_gu_player.json";
    private static final String GU = "guzhenren:little_light_gu_1";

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
    @DisplayName("no light source matches the little light Gu item, by id or through an item tag")
    void noLightSourceMatchesTheItem() throws IOException, URISyntaxException {
        assertEquals(List.of(), findSourcesOfTheItem(ROOT), "a light source lights the item in the hand");
    }

    @Test
    @DisplayName("the scan finds fixture sources that match the item by id and through an item tag")
    void theScanFindsTheFixtureSources() throws IOException, URISyntaxException {
        assertEquals(List.of("by_id.json", "by_tag.json"), findSourcesOfTheItem(FIXTURES),
                "the scan read the item light sources wrong");
    }

    @Test
    @DisplayName("an item tag that holds the little light Gu counts as a match")
    void aTagThatHoldsTheItemCounts() throws IOException {
        assertTrue(matchesGu(GU, new HashSet<>()));
        assertTrue(matchesGu("#guzhenren:path_light", new HashSet<>()), "the tag walk missed the light path tag");
        assertFalse(matchesGu("minecraft:torch", new HashSet<>()));
        assertFalse(matchesGu("#planks", new HashSet<>()), "a tag without a namespace is a minecraft tag");
    }

    /** {@code root} 下按物品匹配到小光蛊的光源文件名，按名排序；一个 JSON 都没扫到即失败。 */
    private static List<String> findSourcesOfTheItem(String root) throws IOException, URISyntaxException {
        URL folder = LittleLightDynamicLightTest.class.getResource(root);
        assertNotNull(folder, "Missing packaged folder " + root);
        List<Path> files;
        try (Stream<Path> walk = Files.walk(Path.of(folder.toURI()))) {
            files = walk.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(files.isEmpty(), "the walk found no light source under " + root);

        List<String> sources = new ArrayList<>();
        for (Path file : files) {
            JsonObject light = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonElement items = light.has("match") ? light.getAsJsonObject("match").get("items") : null;
            if (items == null) continue;

            List<JsonElement> entries = items.isJsonArray() ? items.getAsJsonArray().asList() : List.of(items);
            for (JsonElement entry : entries) {
                if (!matchesGu(entry.getAsString(), new HashSet<>())) continue;

                sources.add(file.getFileName().toString());
                break;
            }
        }
        return sources;
    }

    /** 条目是物品 ID 或 {@code #} 开头的物品标签；标签沿打包的标签文件逐层展开，别的模组的标签不在包里，按不匹配算。 */
    private static boolean matchesGu(String entry, Set<String> seen) throws IOException {
        if (!entry.startsWith("#")) return entry.equals(GU);
        if (!seen.add(entry)) return false;

        String id = entry.substring(1);
        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
        String tag = "/data/" + namespace + "/tags/item/" + id.substring(colon + 1) + ".json";
        try (InputStream input = LittleLightDynamicLightTest.class.getResourceAsStream(tag)) {
            if (input == null) return false;

            JsonObject json = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            for (JsonElement value : json.getAsJsonArray("values")) {
                String next = value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString()
                        : value.getAsString();
                if (matchesGu(next, seen)) return true;
            }
        }
        return false;
    }
}
