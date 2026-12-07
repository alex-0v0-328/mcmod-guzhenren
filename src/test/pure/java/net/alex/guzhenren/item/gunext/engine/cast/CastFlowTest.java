package net.alex.guzhenren.item.gunext.engine.cast;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.engine.cast.CastFlow.Gate;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 催动流程的纯部分对主会话对接要求：门槛顺序为真元、冷却、饱食、形态；蓄力按玩家与蛊的转数差（高于蛊 0.25 秒、同转
 * 0.5 秒、低于蛊 1 秒）；一次性蛊免炼化即可用，其余须炼化；原地入口只认已就绪的点名形态；被动启动按形态的被动价，默认
 * 同养蛊的催动价。
 */

class CastFlowTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));

    @Test
    @DisplayName("the gates run essence, cooldown, satiety, then the form")
    void gateOrder() {
        assertEquals(List.of(Gate.ESSENCE, Gate.COOLDOWN, Gate.SATIETY, Gate.FORM), CastFlow.GATES);
    }

    @Test
    @DisplayName("the charge base follows the rank gap")
    void chargeBase() {
        assertEquals(5, CastFlow.getChargeBase(2));
        assertEquals(5, CastFlow.getChargeBase(1));
        assertEquals(10, CastFlow.getChargeBase(0));
        assertEquals(20, CastFlow.getChargeBase(-1));
    }

    @Test
    @DisplayName("a single-use Gu is ready unrefined; every other raise needs refining")
    void readiness() {
        assertTrue(CastFlow.isReady(GuRaise.SINGLE_USE, false));
        assertFalse(CastFlow.isReady(GuRaise.DAILY_HIGH, false));
        assertFalse(CastFlow.isReady(GuRaise.NO_NEED, false));
        assertTrue(CastFlow.isReady(GuRaise.BY_USAGE, true));
    }

    @Test
    @DisplayName("an in-place entry takes only a ready main hand of the named form")
    void inPlaceAcceptsOnlyItsReadyForm() {
        GuRow elder = row(GuRaise.NO_NEED, new SubForm(GuType.STORAGE) {});
        assertTrue(CastFlow.accepts(elder, GuType.STORAGE, true));
        assertFalse(CastFlow.accepts(elder, GuType.STORAGE, false));
        assertFalse(CastFlow.accepts(elder, GuType.AMPLIFY, true));
        assertFalse(CastFlow.accepts(null, GuType.STORAGE, true));
    }

    @Test
    @DisplayName("a passive start pays the form's passive price, by default the raise's use price")
    void passivePriceDefaultsToTheRaise() {
        GuRow plain = row(GuRaise.DAILY_MID, new SubForm(GuType.HARDSHIP_STRENGTH) {});
        assertEquals(plain.getUseEssence(), CastFlow.getPassiveEssence(plain));

        GuRow priced = row(GuRaise.DAILY_MID, new SubForm(GuType.HARDSHIP_STRENGTH) {
            @Override
            public long getPassiveEssence(Rank rank, GuRaise raise) { return 7L; }
        });
        assertEquals(7L, CastFlow.getPassiveEssence(priced));
        assertEquals(priced.getUseEssence(), CastFlow.getUseEssence(priced));
    }

    private static GuRow row(GuRaise raise, SubForm form) {
        GuRow row = GuRow.of(Rank.FOUR, GuPath.STRENGTH).type(form).use(GuUse.ACTIVE).raise(raise);
        return raise.eats() ? row.food(FOOD) : row;
    }
}
