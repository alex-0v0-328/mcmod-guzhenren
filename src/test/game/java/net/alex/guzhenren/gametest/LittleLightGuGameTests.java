package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 小光蛊[Little Light Gu]的运行时覆盖：光在玩家身上，不在物品栈上。
 * <ul>
 *   <li>点一次付 40 点真元[Essence]、记 1 次催动饱食度，给玩家自己挂 120 秒 {@code LITTLE_LIGHT} 流派效果并投影小光蛊药
 *       水图标；物品栈不带任何点亮状态（点击前后组件种类不变），冷却按「玩家 × 发光」记，行声明的 20 刻（1 秒）。</li>
 *   <li>效果仍在时再点取较晚的到期时刻，不累加；功倍蛊[Amplify Effect Gu]挂上的增幅倍增时长，
 *       用完即从物品栈上移除。</li>
 *   <li>天数类的最后一次透支照常点亮、随后饿死；透支快用尽时从身上吃萤石粉。</li>
 *   <li>点击为真实 {@code use}；测试体在一 tick 内跑完，故到期时刻直接改写。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LittleLightGuGameTests {
    private static final long LIGHT_TICKS = 120L * Ticks.SECOND;
    private static final long ESSENCE_PER_USE = 40L;
    private static final int COOLDOWN_TICKS = 20;

    private LittleLightGuGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void aClickPaysFortyEssenceAndLightsThePlayerForTwoMinutes(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = hold(player, ModItems.LITTLE_LIGHT_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);
        long now = helper.getLevel().getGameTime();

        click(helper, player, gu);

        assertEquals(essence - ESSENCE_PER_USE, ApertureEssenceService.getSpendable(player),
                "one use is not 40 essence");
        PathEffect<Unit> light = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.LITTLE_LIGHT),
                () -> "the click laid no light on the player");
        assertEquals(now + LIGHT_TICKS, light.endTick(), "the light is not 120 seconds");
        assertTrue(player.hasEffect(ModEffects.LITTLE_LIGHT_GU), "the light shows no icon");
        assertEquals(1, used(gu), "the use was not counted");
        assertEquals(COOLDOWN_TICKS, GameTestGu.row(gu).getCooldownTicks(),
                "the row does not declare a 20 tick cooldown");
        assertEquals(COOLDOWN_TICKS, cooldownLeft(player, gu), "the light cooldown is not 20 ticks");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theStackCarriesNoLightState(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = hold(player, ModItems.LITTLE_LIGHT_GU_1.get());
        Set<DataComponentType<?>> before = new HashSet<>(gu.getComponents().keySet());

        click(helper, player, gu);

        Set<DataComponentType<?>> after = new HashSet<>(gu.getComponents().keySet());
        Set<DataComponentType<?>> added = new HashSet<>(after);
        added.removeAll(before);
        Set<DataComponentType<?>> dropped = new HashSet<>(before);
        dropped.removeAll(after);
        assertTrue(added.isEmpty(), () -> "the click added " + added);
        assertTrue(dropped.isEmpty(), () -> "the click dropped " + dropped);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRecastOfTheLightTakesTheLaterEndAndNeverStacks(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = hold(player, ModItems.LITTLE_LIGHT_GU_1.get());
        long now = helper.getLevel().getGameTime();
        click(helper, player, gu);

        setEnd(player, gu, now + 20L);
        clearCooldown(player, gu);
        click(helper, player, gu);
        assertEquals(now + LIGHT_TICKS, light(player).endTick(), "a recast on a dying light did not renew it");
        assertEquals(1L, PathEffectService.getEffects(player).size(), "a recast stacked a second light");

        setEnd(player, gu, now + 3L * LIGHT_TICKS);
        clearCooldown(player, gu);
        click(helper, player, gu);
        assertEquals(now + 3L * LIGHT_TICKS, light(player).endTick(), "a recast cut a longer light short");
        assertEquals(3, used(gu), "each recast is one use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedLightMultipliesItsTime(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.LITTLE_LIGHT_GU_1.get());
        long now = helper.getLevel().getGameTime();

        click(helper, player, gu);

        assertEquals(now + 3L * LIGHT_TICKS, light(player).endTick(), "the amplifier did not triple the time");
        assertTrue(AmplifyCharge.get(gu) == null, "the one charge stayed on the light after its use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLastOverdraftStillLightsThenTheGuStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, inbox);
        ItemStack gu = spent(hold(player, ModItems.LITTLE_LIGHT_GU_1.get()));

        click(helper, player, gu);

        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.LITTLE_LIGHT),
                () -> "the last overdraft refused the light");
        assertTrue(gu.isEmpty(), "the Gu outlived its last overdraft");
        assertTrue(starved(inbox), "no starved message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aNearlySpentGuEatsGlowstoneDustFromTheBag(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = setSatiety(hold(player, ModItems.LITTLE_LIGHT_GU_1.get()), 0, 0, 2);
        ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST, 20);
        player.getInventory().setItem(10, dust);

        click(helper, player, gu);

        assertFalse(gu.isEmpty(), "a fed Gu starved");
        assertEquals(0, owed(gu), "the meal did not refill the overdraft");
        assertEquals(0, hunger(gu), "one share went past the overdraft into the stock");
        assertEquals(19, dust.getCount(), "a use eats one share, the rest waits for the day turn");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void creativeLightsHungryAndKeepsTheFood(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        player.getAbilities().instabuild = true;
        ItemStack gu = spent(hold(player, ModItems.LITTLE_LIGHT_GU_1.get()));
        ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST, 20);
        player.getInventory().setItem(10, dust);

        click(helper, player, gu);

        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.LITTLE_LIGHT), () -> "creative stayed dark");
        assertFalse(gu.isEmpty(), "creative lost the Gu to hunger");
        assertEquals(20, dust.getCount(), "creative meals use nothing up");
        helper.succeed();
    }

    private static PathEffect<Unit> light(ServerPlayer player) {
        return assertNotNull(PathEffectService.find(player, ModPathEffectTypes.LITTLE_LIGHT),
                () -> "the player has no light");
    }

    /** 把在身的小光效果的到期时刻改写成 {@code endTick}。 */
    private static void setEnd(ServerPlayer player, ItemStack gu, long endTick) {
        assertTrue(PathEffectService.update(player, ModPathEffectTypes.LITTLE_LIGHT,
                BuiltInRegistries.ITEM.getKey(gu.getItem()),
                effect -> effect.withEndTick(endTick)), "no light to move");
    }

    private static ServerPlayer holder(GameTestHelper helper) { return holder(helper, null); }

    private static ServerPlayer holder(GameTestHelper helper, @Nullable List<Component> inbox) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-little-light-mock").inbox(inbox).at(STAND),
                Rank.FIVE);
    }
}
