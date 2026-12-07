package net.alex.guzhenren.item.gunext.tag;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 整行标签对设计表：叶标签路径的顺序与省略（无对象、无功倍标记）、多选用蛊各出一条、物品标签键的命名空间；父标签由各
 * 轴取值推出（{@code type/<分类>}、{@code raise/daily}、{@code raise/no_need}、{@code target/self}），无下属形态的分类
 * 不成父；禁本命 = 道痕蚀刻类、一次性消耗或存储型；提示行「下属形态 · 作用对象 · 养蛊」。
 */

class GuTagSetTest {

    private static final String SEPARATOR = " · ";

    private static GuTagSet moonlight() {
        return new GuTagSet(GuPath.MOON, GuType.MOON_BLADE, Set.of(GuUse.ACTIVE), GuRaise.DAILY_HIGH, GuTarget.SINGLE,
                GuAmplify.ATTACK);
    }

    private static GuTagSet primevalElder() {
        return new GuTagSet(GuPath.SPACE, GuType.STORAGE, Set.of(GuUse.ACTIVE), GuRaise.NO_NEED, null,
                GuAmplify.NONE);
    }

    private static GuTagSet vitalityLeaf() {
        return new GuTagSet(GuPath.WOOD, GuType.HEAL, Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuRaise.SINGLE_USE,
                GuTarget.SELF_BODY, GuAmplify.DURATION);
    }

    private static String flatten(Component component) {
        String self = component.getContents() instanceof TranslatableContents translatable
                ? translatable.getKey() : component.plainCopy().getString();
        StringBuilder flat = new StringBuilder(self);
        for (Component sibling : component.getSiblings()) flat.append(flatten(sibling));
        return flat.toString();
    }

    //region leaf tags [叶标签]
    @Test
    @DisplayName("a moonlight Gu carries its path, sub-form, use, raise, target and amplify tags in order")
    void moonlightTags() {
        assertEquals(List.of("path/moon", "type/attack/moon_blade", "use/active", "raise/daily/high", "target/single",
                "amplify/attack"), moonlight().getTagPaths());
    }

    @Test
    @DisplayName("a row without a target or an amplify mark leaves those tags out")
    void absentColumnsLeaveNoTag() {
        assertEquals(List.of("path/space", "type/resource/storage", "use/active", "raise/no_need", "vital_gu/deny"),
                primevalElder().getTagPaths());
    }

    @Test
    @DisplayName("each chosen use is its own tag, in the order of the use axis")
    void everyUseIsATag() {
        GuTagSet nineLeaf = new GuTagSet(GuPath.WOOD, GuType.PRODUCE, Set.of(GuUse.PASSIVE, GuUse.ACTIVE),
                GuRaise.NO_NEED, null, GuAmplify.NONE);
        assertEquals(List.of("path/wood", "type/resource/produce", "use/active", "use/passive", "raise/no_need"),
                nineLeaf.getTagPaths());
        assertEquals(List.of("path/wood", "type/restore/heal", "use/active", "use/consumable", "raise/single_use",
                "target/self/body", "amplify/duration", "vital_gu/deny"), vitalityLeaf().getTagPaths());
    }

    @Test
    @DisplayName("the tag keys are guzhenren item tags named by the tag paths")
    void tagKeys() {
        List<TagKey<Item>> keys = moonlight().getTagKeys();
        assertEquals(6, keys.size());
        assertEquals("guzhenren:type/attack/moon_blade", keys.get(1).location().toString());
        assertEquals("guzhenren:path/moon", GuTagSet.createTagKey(GuTagSet.getPathTagPath(GuPath.MOON))
                .location().toString());
    }

    @Test
    @DisplayName("the uses are copied and cannot be changed through the tag set")
    void usesAreFrozen() {
        EnumSet<GuUse> uses = EnumSet.of(GuUse.ACTIVE);
        GuTagSet tags = new GuTagSet(GuPath.MOON, GuType.MOON_BLADE, uses, GuRaise.DAILY_HIGH, GuTarget.SINGLE,
                GuAmplify.ATTACK);
        uses.add(GuUse.PASSIVE);
        assertFalse(tags.has(GuUse.PASSIVE));
        assertThrows(UnsupportedOperationException.class, () -> tags.uses().add(GuUse.INFUSE));
    }
    //endregion

    //region parent tags [父标签]
    @Test
    @DisplayName("parent tags come from the axes: categories with sub-forms, daily and no-need raises, the self")
    void parentTags() {
        Map<String, List<String>> parents = GuTagSet.getParentTags();
        assertEquals(Set.of("type/attack", "type/defense", "type/movement", "type/restore", "type/effect",
                "type/carving_marks", "type/resource", "raise/daily", "raise/no_need", "target/self"),
                parents.keySet());
        assertEquals(List.of("type/defense/shield", "type/defense/skin_hardening"), parents.get("type/defense"));
        assertEquals(11, parents.get("type/effect").size());
        assertEquals(5, parents.get("type/carving_marks").size());
        assertEquals(List.of("raise/daily/high", "raise/daily/mid", "raise/daily/low"), parents.get("raise/daily"));
        assertEquals(List.of("raise/no_need/daily"), parents.get("raise/no_need"));
        assertEquals(List.of("target/self/body", "target/self/aperture", "target/self/mind", "target/self/soul"),
                parents.get("target/self"));
        assertFalse(parents.containsKey("type/amplify"));
        assertFalse(parents.containsKey("type/hope"));
        assertFalse(parents.containsKey("vital_gu"));
    }
    //endregion

    //region the Vital Gu [本命]
    @Test
    @DisplayName("carving marks, consumables and the storage Gu deny the Vital Gu; the rest allow it")
    void deniesVital() {
        GuTagSet bronzeSkin = new GuTagSet(GuPath.METAL, GuType.SKIN_ENHANCEMENT, Set.of(GuUse.INFUSE),
                GuRaise.BY_USAGE, GuTarget.SELF_BODY, GuAmplify.NONE);
        GuTagSet hope = new GuTagSet(GuPath.HUMAN, GuType.HOPE, Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE),
                GuRaise.SINGLE_USE, GuTarget.SELF_APERTURE, GuAmplify.NONE);
        GuTagSet lotus = new GuTagSet(GuPath.WOOD, GuType.PRODUCE, Set.of(GuUse.PASSIVE), GuRaise.NO_NEED, null,
                GuAmplify.NONE);
        assertTrue(bronzeSkin.deniesVital());
        assertTrue(hope.deniesVital());
        assertTrue(vitalityLeaf().deniesVital());
        assertTrue(primevalElder().deniesVital());
        assertFalse(moonlight().deniesVital());
        assertFalse(lotus.deniesVital());
        assertTrue(bronzeSkin.getTagPaths().contains(GuTagSet.VITAL_DENY_PATH));
        assertFalse(lotus.getTagPaths().contains(GuTagSet.VITAL_DENY_PATH));
    }
    //endregion

    //region the tooltip line [提示行]
    @Test
    @DisplayName("the tooltip line reads sub-form, target, raise")
    void tooltipLine() {
        assertEquals("guzhenren.enum.gu.type.attack.moon_blade" + SEPARATOR + "guzhenren.enum.gu.target.single"
                + SEPARATOR + "guzhenren.enum.gu.raise.daily.high", flatten(GuTagLine.format(moonlight())));
    }

    @Test
    @DisplayName("a row without a target skips the target; a single-use Gu ends in its single-use raise")
    void tooltipLineGaps() {
        assertEquals("guzhenren.enum.gu.type.resource.storage" + SEPARATOR + "guzhenren.enum.gu.raise.no_need",
                flatten(GuTagLine.format(primevalElder())));
        String leaf = flatten(GuTagLine.format(vitalityLeaf()));
        assertTrue(leaf.endsWith(SEPARATOR + "guzhenren.enum.gu.raise.single_use"), leaf);
    }
    //endregion
}
