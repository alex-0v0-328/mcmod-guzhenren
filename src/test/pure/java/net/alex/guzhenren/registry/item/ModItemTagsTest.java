package net.alex.guzhenren.registry.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link ModItemTags} 喂食声明的登记：类加载不触碰 {@code Items}（成员 {@code Supplier} 从不调用）；成员是否逐字节写回
 * 原标签 JSON 由 {@code runData} 证明；蛊虫自身的流派、分类、用蛊、养蛊、作用对象等标签由 {@link GuTagSet} 推导生成，两路成员都由
 * {@code ModItemTagsProvider} 一个提供者并入同一份标签构建器、每个标签文件只写一次；名字不与任何喂食标签重合，蛊虫成员
 * 才不会混进喂食标签。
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

    @Test
    @DisplayName("no feed tag shares a name with a Gu tag, leaf or parent, so no tag file mixes feeds with Gu")
    void feedTagsNeverClashWithGuTags() {
        Set<String> guTags = new HashSet<>();
        for (GuPath path : GuPath.values()) guTags.add(GuTagSet.getPathTagPath(path));
        for (GuCategory category : GuCategory.values()) guTags.add(category.getTagPath());
        for (GuType type : GuType.values()) guTags.add(type.getTagPath());
        for (GuUse use : GuUse.values()) guTags.add(use.getTagPath());
        for (GuRaise raise : GuRaise.values()) guTags.add(raise.getTagPath());
        for (GuTarget target : GuTarget.values()) guTags.add(target.getTagPath());
        for (GuAmplify amplify : GuAmplify.values()) {
            if (amplify.getTagPath() != null) guTags.add(amplify.getTagPath());
        }
        guTags.add(GuTagSet.VITAL_DENY_PATH);
        guTags.addAll(GuTagSet.getParentTags().keySet());
        for (ModItemTags.Feed feed : FEEDS) {
            assertFalse(guTags.contains(feed.tag().location().getPath()), feed.tag().location()::toString);
        }
    }
}
