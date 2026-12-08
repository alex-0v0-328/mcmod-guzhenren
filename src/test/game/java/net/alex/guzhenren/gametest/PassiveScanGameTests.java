package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.engine.cast.GuUsedEvent;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.engine.passive.PassiveScan;
import net.alex.guzhenren.item.gu.engine.passive.PassiveScan.Held;
import net.alex.guzhenren.item.gu.form.PassiveContext.Where;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 被动心跳（{@code GuHeartbeat.tickPassive}）的扫描范围与启动规则。
 * <ul>
 *   <li>本命槽、随身、空窍存储三处的凡蛊都参与扫描：放在本命槽的自力更生蛊[Self-Reliance Gu]与苦力蛊[Hardship Strength
 *       Gu]照样启动，记次写回本命槽。</li>
 *   <li>同 {@code GuType} 只启动最高转的一只：二转在背包、三转在空窍存储时只启动三转，并记 60 秒类型冷却；冷却内二转也不
 *       启动、不扣费。</li>
 *   <li>被动启动发 {@code GuUsedEvent}，{@code isPassive()} 为真。</li>
 *   <li>按行另挑的扫描（人如故快照采样用）认已炼化的时间回溯形态蛊、不认未炼化的；默认扫描不收这只主动蛊。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PassiveScanGameTests {

    private static final int BAG_SLOT = 9;
    private static final long RANK_THREE_ESSENCE = 2_560L;

    private PassiveScanGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void aVitalSelfRelianceGuStartsIsWrittenBackAndPostsAPassiveUseEvent(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        vital(player, ModItems.SELF_RELIANCE_GU_2.get());
        player.setHealth(player.getMaxHealth() * 0.5F);
        List<GuUsedEvent> posted = new ArrayList<>();

        GameTestWorld.whileListening(GuUsedEvent.class, event -> {
            if (event.getPlayer() == player) posted.add(event);
        }, () -> GuHeartbeat.tickPassive(player));

        PathEffect<?> heal = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE),
                () -> "a vital Self-Reliance Gu did not start");
        assertEquals(BuiltInRegistries.ITEM.getKey(ModItems.SELF_RELIANCE_GU_2.get()), heal.source());
        assertEquals(1, used(ApertureStorageService.getVital(player, ApertureData.PRIMARY)),
                "the vital copy's use was not written back");
        assertEquals(60 * Ticks.SECOND, cooldownLeft(player, GuType.SELF_RELIANCE));
        assertEquals(1L, posted.size(), "a passive start posted no use event or more than one");
        GuUsedEvent event = posted.getFirst();
        assertTrue(event.isPassive(), "a passive start posted an active use");
        assertEquals(GuType.SELF_RELIANCE, event.getType());
        assertTrue(event.getStack().is(ModItems.SELF_RELIANCE_GU_2.get()), () -> "the event named " + event.getStack());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHardshipStrengthGuInTheVitalSlotStarts(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 2), "the jun was refused");
        vital(player, ModItems.HARDSHIP_STRENGTH_GU_4.get());
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.HARDSHIP_STRENGTH),
                () -> "a vital Hardship Strength Gu did not start");
        assertEquals(1, used(ApertureStorageService.getVital(player, ApertureData.PRIMARY)),
                "the vital copy's use was not written back");
        assertEquals(60 * Ticks.SECOND, cooldownLeft(player, GuType.HARDSHIP_STRENGTH));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aStoredHigherRankStartsAloneAndItsCooldownHoldsTheLowerOne(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack second = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get());
        ApertureStorageService.set(player, ApertureData.PRIMARY,
                new ArrayList<>(List.of(refined(ModItems.SELF_RELIANCE_GU_3.get()))));
        assertEquals(1, ApertureStorageService.count(player, ApertureData.PRIMARY), "the aperture refused the copy");
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        PathEffect<?> heal = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE),
                () -> "nothing started");
        assertEquals(BuiltInRegistries.ITEM.getKey(ModItems.SELF_RELIANCE_GU_3.get()), heal.source(),
                "the lower rank started");
        assertEquals(essence - RANK_THREE_ESSENCE, ApertureEssenceService.getSpendable(player), "not billed at III");
        assertEquals(1, used(stored(player)), "the stored rank III copy's use was not written back");
        assertEquals(0, used(second), "the rank II copy paid");

        ApertureStorageService.set(player, ApertureData.PRIMARY, new ArrayList<>());
        PathEffectService.removeType(player, ModPathEffectTypes.SELF_RELIANCE);
        player.getCooldowns().removeCooldown(second.getItem());
        GuHeartbeat.tickPassive(player);

        assertNull(PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE),
                "the rank II copy started inside the rank III copy's cooldown");
        assertEquals(0, used(second), "the rank II copy paid inside the cooldown");
        assertEquals(essence - RANK_THREE_ESSENCE, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aPickedScanFindsARefinedStoredRewindGuButNotAnUnrefinedCarriedOne(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        Predicate<GuRow> rewind = row -> row.getType() == GuType.TIME_REWIND;
        player.getInventory().setItem(BAG_SLOT, new ItemStack(ModItems.MAN_AS_BEFORE_GU_5.get()));

        assertTrue(PassiveScan.find(player, rewind).isEmpty(), "an unrefined Man As Before Gu counted");

        ApertureStorageService.set(player, ApertureData.PRIMARY,
                new ArrayList<>(List.of(refined(ModItems.MAN_AS_BEFORE_GU_5.get()))));
        List<Held> held = PassiveScan.find(player, rewind);

        assertEquals(1L, held.size(), "the stored refined Man As Before Gu was not found once");
        assertEquals(Where.STORED, held.getFirst().where());
        assertTrue(PassiveScan.find(player).isEmpty(), "the passive scan took an active-only Gu");
        helper.succeed();
    }

    private static void vital(ServerPlayer player, Item gu) {
        ItemStack stack = refined(gu);
        VitalGuState.bind(stack, player, ApertureData.PRIMARY);
        assertTrue(ApertureStorageService.setVital(player, ApertureData.PRIMARY, stack),
                () -> "the vital slot refused " + gu);
    }

    private static ItemStack stored(ServerPlayer player) {
        return ApertureStorageService.getView(player, ApertureData.PRIMARY).getFirst();
    }

    private static ServerPlayer awakened(GameTestHelper helper) {
        return GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-passive-scan-gametest").onGround(), Rank.FIVE);
    }
}
