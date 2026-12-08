package net.alex.guzhenren.item.gu.row;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.form.PassiveStacking;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 行声明的链与启动校验护栏逐条：一至五转以外、缺下属形态、缺用蛊、缺养蛊各点名拒绝；吃食物的养蛊缺食物、不吃的带食物
 * 拒绝；灌注与按用计、一次性消耗与一次性养蛊必须成对；攻击增幅只许按天计三档；灌注的行、只被动且叠加或各算各的行不得带
 * 功倍标记；形态模块报的不搭点名转出；下属形态与养蛊
 * 再声明当场抛异常；派生费用与冷却按表；整行标签随链再改而更新。
 */

class GuRowTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));

    private static SubForm form(GuType type) {
        return new SubForm(type) {};
    }

    private static GuRow moonlight() {
        return GuRow.of(Rank.ONE, GuPath.MOON).type(form(GuType.MOON_BLADE)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_HIGH).food(FOOD).target(GuTarget.SINGLE).amplify(GuAmplify.ATTACK);
    }

    private static GuRow bronzeSkin(Rank rank) {
        return GuRow.of(rank, GuPath.METAL).type(form(GuType.SKIN_ENHANCEMENT)).use(GuUse.INFUSE)
                .raise(GuRaise.BY_USAGE).food(FOOD).target(GuTarget.SELF_BODY);
    }

    private static GuRow vitalityLeaf() {
        return GuRow.of(Rank.ONE, GuPath.WOOD).type(form(GuType.HEAL)).use(GuUse.ACTIVE, GuUse.CONSUMABLE)
                .raise(GuRaise.SINGLE_USE).target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION);
    }

    private static String refusalOf(GuRow row, String id) {
        String message = assertThrows(IllegalStateException.class, () -> row.validate(id)).getMessage();
        assertTrue(message.contains("'" + id + "'"), message);
        return message;
    }

    //region rows that pass [合规行]
    @Test
    @DisplayName("rows as the table declares them pass the startup check")
    void tableRowsPass() {
        assertDoesNotThrow(() -> moonlight().validate("moonlight_gu_1"));
        assertDoesNotThrow(() -> bronzeSkin(Rank.THREE).validate("bronze_skin_gu_3"));
        assertDoesNotThrow(() -> vitalityLeaf().validate("vitality_leaf_gu_1"));
        assertDoesNotThrow(() -> GuRow.of(Rank.THREE, GuPath.WOOD).type(form(GuType.PRODUCE))
                .use(GuUse.ACTIVE, GuUse.PASSIVE).raise(GuRaise.NO_NEED).validate("nine_leaf_vitality_grass"));
        assertDoesNotThrow(() -> GuRow.of(Rank.FIVE, GuPath.TIME).type(form(GuType.TIME_REWIND)).use(GuUse.ACTIVE)
                .raise(GuRaise.NO_NEED_DAILY).target(GuTarget.SELF).validate("man_as_before_gu"));
        assertDoesNotThrow(() -> GuRow.of(Rank.TWO, GuPath.TRANSFORMATION).type(form(GuType.TEMPORARY_ZOMBIE))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_LOW).food(FOOD).target(GuTarget.SELF_BODY)
                .validate("roaming_zombie_gu"));
    }
    //endregion

    //region declarations [声明]
    @Test
    @DisplayName("a rank no mortal Gu has is refused")
    void mortalRanksOnly() {
        GuRow none = GuRow.of(Rank.NONE, GuPath.MOON).type(form(GuType.MOON_BLADE)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_HIGH).food(FOOD);
        assertTrue(refusalOf(none, "no_rank").contains("is not of a mortal rank"));
        GuRow six = GuRow.of(Rank.SIX, GuPath.MOON).type(form(GuType.MOON_BLADE)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_HIGH).food(FOOD);
        assertTrue(refusalOf(six, "rank_six").contains("is not of a mortal rank"));
    }

    @Test
    @DisplayName("a row without a sub-form, a use or a raise is refused by id")
    void requiredDeclarations() {
        GuRow noForm = GuRow.of(Rank.ONE, GuPath.MOON).use(GuUse.ACTIVE).raise(GuRaise.DAILY_HIGH).food(FOOD);
        assertTrue(refusalOf(noForm, "no_form").contains("declares no sub-form"));
        GuRow noUse = GuRow.of(Rank.ONE, GuPath.MOON).type(form(GuType.MOON_BLADE)).raise(GuRaise.DAILY_HIGH)
                .food(FOOD);
        assertTrue(refusalOf(noUse, "no_use").contains("declares no use"));
        GuRow noRaise = GuRow.of(Rank.ONE, GuPath.MOON).type(form(GuType.MOON_BLADE)).use(GuUse.ACTIVE);
        assertTrue(refusalOf(noRaise, "no_raise").contains("declares no raise"));
        assertThrows(IllegalStateException.class, noForm::getForm);
        assertThrows(IllegalStateException.class, noRaise::getRaise);
    }

    @Test
    @DisplayName("declaring a second sub-form or a second raise throws on the chain")
    void singleFormAndRaise() {
        assertThrows(IllegalStateException.class, () -> moonlight().type(form(GuType.SHIELD)));
        assertThrows(IllegalStateException.class, () -> moonlight().raise(GuRaise.DAILY_MID));
    }
    //endregion

    //region food [食物]
    @Test
    @DisplayName("a daily or usage Gu must declare a food")
    void eatersNeedFood() {
        for (GuRaise raise : new GuRaise[] {GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW}) {
            GuRow hungry = GuRow.of(Rank.ONE, GuPath.STRENGTH).type(form(GuType.TEMPORARY_STRENGTH))
                    .use(GuUse.ACTIVE).raise(raise);
            assertTrue(refusalOf(hungry, "hungry").contains("declares no food"), raise.name());
        }
        GuRow carving = GuRow.of(Rank.ONE, GuPath.METAL).type(form(GuType.SKIN_ENHANCEMENT)).use(GuUse.INFUSE)
                .raise(GuRaise.BY_USAGE);
        assertTrue(refusalOf(carving, "carving").contains("declares no food"));
    }

    @Test
    @DisplayName("a no-need, daily-capped or single-use Gu must not declare a food")
    void othersEatNothing() {
        GuRow elder = GuRow.of(Rank.ONE, GuPath.SPACE).type(form(GuType.STORAGE)).use(GuUse.ACTIVE)
                .raise(GuRaise.NO_NEED).food(FOOD);
        assertTrue(refusalOf(elder, "elder").contains("declares a food"));
        GuRow rewind = GuRow.of(Rank.FIVE, GuPath.TIME).type(form(GuType.TIME_REWIND)).use(GuUse.ACTIVE)
                .raise(GuRaise.NO_NEED_DAILY).food(FOOD);
        assertTrue(refusalOf(rewind, "rewind").contains("declares a food"));
        assertTrue(refusalOf(vitalityLeaf().food(FOOD), "leaf").contains("declares a food"));
    }
    //endregion

    //region uses against raises [用蛊与养蛊]
    @Test
    @DisplayName("infusing pairs with raising by usage, both ways")
    void infusePairsWithUsage() {
        GuRow activeCarving = GuRow.of(Rank.ONE, GuPath.METAL).type(form(GuType.SKIN_ENHANCEMENT)).use(GuUse.ACTIVE)
                .raise(GuRaise.BY_USAGE).food(FOOD);
        assertTrue(refusalOf(activeCarving, "active_carving").contains("is raised by usage but does not infuse"));
        GuRow dailyInfuse = GuRow.of(Rank.ONE, GuPath.METAL).type(form(GuType.SKIN_ENHANCEMENT)).use(GuUse.INFUSE)
                .raise(GuRaise.DAILY_MID).food(FOOD);
        assertTrue(refusalOf(dailyInfuse, "daily_infuse").contains("infuses but is raised"));
    }

    @Test
    @DisplayName("being consumable pairs with the single-use raise, both ways")
    void consumablePairsWithSingleUse() {
        GuRow notConsumed = GuRow.of(Rank.ONE, GuPath.WOOD).type(form(GuType.HEAL)).use(GuUse.ACTIVE)
                .raise(GuRaise.SINGLE_USE);
        assertTrue(refusalOf(notConsumed, "kept").contains("is raised for a single use but is not consumable"));
        GuRow fedConsumable = GuRow.of(Rank.ONE, GuPath.WOOD).type(form(GuType.HEAL))
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.NO_NEED);
        assertTrue(refusalOf(fedConsumable, "fed").contains("is consumable but is raised"));
    }
    //endregion

    //region amplify [功倍]
    @Test
    @DisplayName("an attack amplify mark is allowed only on the three daily frequencies")
    void attackAmplifyNeedsADailyRaise() {
        for (GuRaise raise : new GuRaise[] {GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW}) {
            GuRow row = GuRow.of(Rank.ONE, GuPath.MOON).type(form(GuType.MOON_BLADE)).use(GuUse.ACTIVE).raise(raise)
                    .food(FOOD).amplify(GuAmplify.ATTACK);
            assertDoesNotThrow(() -> row.validate("daily_attack"), raise.name());
        }
        GuRow capped = GuRow.of(Rank.FIVE, GuPath.TIME).type(form(GuType.TIME_REWIND)).use(GuUse.ACTIVE)
                .raise(GuRaise.NO_NEED_DAILY).amplify(GuAmplify.ATTACK);
        assertTrue(refusalOf(capped, "capped_attack").contains("amplifies attacks"));
        GuRow single = vitalityLeaf().amplify(GuAmplify.ATTACK);
        assertTrue(refusalOf(single, "single_attack").contains("amplifies attacks"));
    }

    @Test
    @DisplayName("an infusing row, or a passive-only row that stacks or runs each copy, takes no amplify mark")
    void unamplifiableRowsTakeNoMark() {
        GuRow carving = bronzeSkin(Rank.THREE).amplify(GuAmplify.DURATION);
        assertTrue(refusalOf(carving, "marked_carving").contains("infuses but takes the amplify mark"));
        for (PassiveStacking stacking : new PassiveStacking[] {PassiveStacking.STACKS, PassiveStacking.EACH}) {
            GuRow marked = passiveRow(GuType.PRODUCE, stacking).amplify(GuAmplify.DURATION);
            assertTrue(refusalOf(marked, "marked_" + stacking).contains("is passive only"), stacking.name());
            assertDoesNotThrow(() -> passiveRow(GuType.PRODUCE, stacking).validate("unmarked"), stacking.name());
            assertDoesNotThrow(() -> passiveRow(GuType.PRODUCE, stacking).use(GuUse.ACTIVE)
                    .amplify(GuAmplify.DURATION).validate("also_cast"), stacking.name());
        }
        GuRow highestOnly = GuRow.of(Rank.FOUR, GuPath.STRENGTH).type(form(GuType.HARDSHIP_STRENGTH))
                .use(GuUse.PASSIVE).raise(GuRaise.DAILY_MID).food(FOOD).amplify(GuAmplify.DURATION);
        assertDoesNotThrow(() -> highestOnly.validate("highest_only"), "the shared rule leaves it to the form");
    }
    //endregion

    //region the form's own check [形态自查]
    @Test
    @DisplayName("a mismatch the sub-form reports is refused by id")
    void formMismatchIsRefused() {
        SubForm picky = new SubForm(GuType.SHIELD) {
            @Override
            public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
                return tags.amplify() == GuAmplify.SHIELD ? null : "raises a shield but is not amplified as one";
            }
        };
        GuRow row = GuRow.of(Rank.THREE, GuPath.WATER).type(picky).use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID)
                .food(FOOD).target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION);
        assertTrue(refusalOf(row, "heavenly_mugwort_gu").contains("raises a shield but is not amplified as one"));
        assertDoesNotThrow(() -> row.amplify(GuAmplify.SHIELD).validate("heavenly_mugwort_gu"));
    }
    //endregion

    //region derived [派生]
    @Test
    @DisplayName("costs and the cooldown come from the raise, the sub-form and the row's rank")
    void derivedCosts() {
        GuRow moonlight = moonlight();
        assertEquals(800L, moonlight.getRefineEssence());
        assertEquals(10L, moonlight.getUseEssence());
        assertEquals(0L, moonlight.getRoundEssence());
        assertEquals(10, moonlight.getCooldownTicks());

        GuRow bronze = bronzeSkin(Rank.THREE);
        assertEquals(51_200L, bronze.getRefineEssence());
        assertEquals(0L, bronze.getUseEssence());
        assertEquals(160_000L, bronze.getRoundEssence());
        assertEquals(0, bronze.getCooldownTicks());

        GuRow leaf = vitalityLeaf();
        assertEquals(0L, leaf.getRefineEssence());
        assertEquals(0L, leaf.getUseEssence());

        GuRow shield = GuRow.of(Rank.THREE, GuPath.WATER).type(form(GuType.SHIELD)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_MID).food(FOOD);
        assertEquals(2_560L, shield.getUseEssence());
        assertEquals(1_200, shield.getCooldownTicks());
    }

    @Test
    @DisplayName("the tag set mirrors the row and follows a later change on the chain")
    void tagsFollowTheChain() {
        GuRow row = vitalityLeaf();
        GuTagSet before = row.getTags();
        assertEquals(GuType.HEAL, before.type());
        assertEquals(GuAmplify.DURATION, before.amplify());
        assertTrue(before.deniesVital());
        assertEquals(GuAmplify.NONE, row.amplify(GuAmplify.NONE).getTags().amplify());
        assertNull(GuRow.of(Rank.ONE, GuPath.SPACE).getFood());
    }

    @Test
    @DisplayName("only a row with the passive use and neither active nor infuse is passive only")
    void passiveOnly() {
        GuRow hardship = GuRow.of(Rank.FOUR, GuPath.STRENGTH).type(form(GuType.HARDSHIP_STRENGTH))
                .use(GuUse.PASSIVE).raise(GuRaise.DAILY_MID).food(FOOD);
        assertTrue(hardship.isPassiveOnly());
        assertFalse(hardship.use(GuUse.PASSIVE, GuUse.ACTIVE).isPassiveOnly());
        assertFalse(bronzeSkin(Rank.ONE).isPassiveOnly());
        assertFalse(moonlight().isPassiveOnly());
    }

    @Test
    @DisplayName("every row but a passive-only one that stacks or runs each copy records a cooldown")
    void recordsCooldown() {
        GuRow hardship = GuRow.of(Rank.FOUR, GuPath.STRENGTH).type(form(GuType.HARDSHIP_STRENGTH))
                .use(GuUse.PASSIVE).raise(GuRaise.DAILY_MID).food(FOOD);
        assertTrue(hardship.recordsCooldown(), "a highest-only passive keeps its cooldown on the item");
        assertFalse(passiveRow(GuType.PRODUCE, PassiveStacking.STACKS).recordsCooldown(), "the lotus");
        assertFalse(passiveRow(GuType.PRODUCE, PassiveStacking.EACH).recordsCooldown(), "the grass's passive");
        assertTrue(passiveRow(GuType.PRODUCE, PassiveStacking.EACH).use(GuUse.ACTIVE).recordsCooldown(),
                "a row that is also cast records its cooldown");
        assertTrue(moonlight().recordsCooldown());
        assertTrue(bronzeSkin(Rank.ONE).recordsCooldown());
    }

    private static GuRow passiveRow(GuType type, PassiveStacking stacking) {
        SubForm form = new SubForm(type) {
            @Override
            public PassiveStacking getStacking() { return stacking; }
        };
        return GuRow.of(Rank.THREE, GuPath.WOOD).type(form).use(GuUse.PASSIVE).raise(GuRaise.NO_NEED);
    }
    //endregion
}
