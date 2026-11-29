package net.alex.guzhenren.registry.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link ModItemTags} 喂食声明的登记：类加载不触碰 {@code Items}（成员 {@code Supplier} 从不调用）；成员是否逐字节写回
 * 原标签 JSON 由 {@code runData} 证明。
 */

class ModItemTagsTest {

    private static final List<ModItemTags.Feed> FEEDS = ModItemTags.getFeeds();

    @Test
    @DisplayName("every feed is a guzhenren feed tag declared once, with at least one default member")
    void declaresEachFeedOnce() {
        Set<TagKey<Item>> keys = FEEDS.stream().map(ModItemTags.Feed::tag).collect(Collectors.toSet());
        assertEquals(FEEDS.size(), keys.size());
        for (ModItemTags.Feed feed : FEEDS) {
            assertEquals(Guzhenren.MOD_ID, feed.tag().location().getNamespace());
            assertTrue(feed.tag().location().getPath().contains("_feed"), feed.tag().location()::toString);
            assertFalse(feed.items().isEmpty() && feed.tags().isEmpty(), feed.tag().location()::toString);
        }
    }

    @Test
    @DisplayName("feeds keep declaration order and leave mod-item feeds to the item chain")
    void keepsDeclarationOrder() {
        List<TagKey<Item>> keys = FEEDS.stream().map(ModItemTags.Feed::tag).toList();
        assertEquals(ModItemTags.AMPLIFY_EFFECT_FEED, keys.getFirst());
        assertEquals(ModItemTags.ZOMBIE_FEED, keys.getLast());
        assertTrue(keys.indexOf(ModItemTags.BOAR_FEED) < keys.indexOf(ModItemTags.OX_FEED));
        assertFalse(keys.contains(ModItemTags.JADE_SKIN_FEED));
        assertFalse(keys.contains(ModItemTags.LIQUOR_FEED));
        assertFalse(keys.contains(ModItemTags.MOONLIGHT_FEED));
        assertFalse(keys.contains(ModItemTags.INGOTS_STEEL));
    }

    @Test
    @DisplayName("a feed fed by another tag declares that tag, not an item")
    void declaresTagMembers() {
        ModItemTags.Feed steel = FEEDS.stream().filter(feed -> feed.tag() == ModItemTags.STEEL_TENDON_FEED)
                .findFirst().orElseThrow();
        assertTrue(steel.items().isEmpty());
        assertEquals(ModItemTags.INGOTS_STEEL, steel.tags().getFirst().get());
    }
}
