package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 蚀刻类形态单测共用：照设计表蚀刻类各行（只灌注、按用计、作用自身肉体、无功倍标记）造行，并断言启动校验点名拒绝。 */

final class CarvingRowsFixture {

    static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));

    private CarvingRowsFixture() {}

    static GuRow tableRow(Rank rank, GuPath path, SubForm form) {
        return GuRow.of(rank, path).type(form).use(GuUse.INFUSE).raise(GuRaise.BY_USAGE).food(FOOD)
                .target(GuTarget.SELF_BODY);
    }

    static String refusalOf(GuRow row, String id) {
        String message = assertThrows(IllegalStateException.class, () -> row.validate(id)).getMessage();
        assertTrue(message.contains("'" + id + "'"), message);
        return message;
    }
}
