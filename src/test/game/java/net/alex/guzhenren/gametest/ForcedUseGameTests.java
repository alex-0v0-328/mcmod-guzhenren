package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.effect.timed.FlowerBoarGuEffect;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindData;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.killingmove.KillingMove;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveService;
import net.alex.guzhenren.item.gu.mortal.path.moon.MoonBladeDrive;
import net.alex.guzhenren.item.gu.mortal.path.strength.AutoUse;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.network.ClientIntents;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.charge;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.GameTestPlayers.exhausted;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家的强行催动[Forced Use]。
 * <ul>
 *   <li>天数条蛊（{@code GuHunger.DayBar}）透支用满后再催不警告：效果落地后力竭而死（Alex 定）；背包食物先还透支，够一次
 *       就照常催动。</li>
 *   <li>每日次数条（如故蛊[As Before Gu]）今日用尽且透支用满同样不警告：再催即落地后力竭（Alex 定）。</li>
 *   <li>一次性用完的随意蛊[Casual Gu]没有饱食条，照常用掉、不算力竭。</li>
 *   <li>现任本命蛊只拒绝，作功倍后援同样只拒、主手蛊按原倍率落地；换绑后的旧本命照常强行；创造模式不警告、不死；自动催
 *       动静默跳过。</li>
 *   <li>功倍蛊[Amplify Effect Gu]驱动的蛊与杀招[Killing Move]主蛊同流程，力竭的只有那只付不起的蛊。</li>
 *   <li>花豕蛊[Flower Boar Gu]为普通催动（一转，40 真元[Essence]，猪排每块 1 天）；二转自力更生蛊[Self Reliance Gu]生命低
 *       于 75% 自启；人如故[Man As Before Gu]每天 5 次、透支 2 次。</li>
 *   <li>动作栏不捕获，警告由未发生的事推断，死亡由收件箱力竭消息判断。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForcedUseGameTests {
    private static final int BAG_SLOT = 9;
    private static final long BOAR_COST = 40L;
    private static final long MAN_COST = 163_840L;
    private static final long AMPLIFIER_COST = 2_560L;
    private static final long BLADE_COST = 10L;
    private static final int HOTBAR_SLOT = 2;

    private ForcedUseGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void aSpentDayBarGuLandsOnceWithoutWarningAndExhausts(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.ONE, inbox);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the use past the overdraft did not land");
        assertEquals(essence - BOAR_COST, ApertureEssenceService.getSpendable(player), "the forced use paid nothing");
        assertTrue(boar.isEmpty(), "the forced Gu outlived its use");
        assertTrue(exhausted(inbox), "no exhaustion message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneUseGuWithoutABarIsUsedUpWithoutExhausting(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.ONE, inbox);
        ItemStack casual = refined(ModItems.CASUAL_GU_1.get(), 0);

        click(helper, player, casual);

        assertTrue(player.hasEffect(ModEffects.CASUAL_GU), "the one-use Gu's use did not land");
        assertTrue(casual.isEmpty(), "the one-use Gu outlived its use");
        assertFalse(exhausted(inbox), "a one-use Gu was exhausted");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAsBeforeGuPastItsOverdraftLandsOnceWithoutWarningAndExhausts(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.FIVE, inbox);
        ItemStack gu = shortAsBefore(helper, player);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, gu);

        assertEquals(player.getMaxHealth(), player.getHealth(), 0.001);
        assertEquals(essence - MAN_COST, ApertureEssenceService.getSpendable(player), "the forced use paid no essence");
        assertTrue(gu.isEmpty(), "the forced Gu outlived its use");
        assertTrue(exhausted(inbox), "no exhaustion message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void foodInTheBagClearsTheOverdraftAndTheUseLands(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.ONE, inbox);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));
        ItemStack pork = new ItemStack(Items.PORKCHOP, 2);
        player.getInventory().setItem(BAG_SLOT, pork);

        click(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "two porkchops did not cover a use");
        assertFalse(boar.isEmpty() || exhausted(inbox), "a Gu fed to the use died");
        assertEquals(0, owed(boar), "the first porkchop did not clear the overdraft");
        assertEquals(1, used(boar), "the second porkchop's day did not pay the use");
        assertTrue(pork.isEmpty());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aVitalGuIsOnlyRefusedAndLives(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.ONE, inbox);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));
        vital(player, boar);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, boar);
        click(helper, player, boar);

        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "a spent Vital Gu was forced");
        assertFalse(boar.isEmpty() || exhausted(inbox), "a spent Vital Gu died");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused Vital Gu paid essence");
        assertEquals(3, owed(boar));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSpentVitalAmplifierIsRefusedAndTheMainGuLandsPlain(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.FIVE, inbox);
        ItemStack amplifier = spent(refined(ModItems.AMPLIFY_EFFECT_GU_2.get(), 0));
        vital(player, amplifier);
        player.setItemInHand(InteractionHand.OFF_HAND, amplifier);
        ItemStack boar = refined(ModItems.FLOWER_BOAR_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, boar);

        MobEffectInstance buff = assertNotNull(player.getEffect(ModEffects.FLOWER_BOAR_GU),
                () -> "the main Gu did not land");
        assertEquals(FlowerBoarGuEffect.DURATION_TICKS, buff.getDuration(), "a refused amplifier still amplified");
        assertEquals(essence - BOAR_COST, ApertureEssenceService.getSpendable(player), "the refused amplifier paid");
        assertFalse(player.getOffhandItem().isEmpty() || exhausted(inbox), "a spent Vital amplifier was forced");
        assertEquals(3, owed(amplifier));
        assertEquals(1, used(boar));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aFormerVitalGuIsForcedLikeAnyOther(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.ONE, inbox);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));
        vital(player, boar);
        vital(player, refined(ModItems.WHITE_BOAR_GU_1.get(), 4));

        click(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "a former Vital Gu was refused");
        assertTrue(boar.isEmpty(), "a former Vital Gu outlived its forced use");
        assertTrue(exhausted(inbox), "no exhaustion message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void creativeIsNeverWarnedAndNeverDies(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = creativeHolder(helper, Rank.ONE, inbox);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));

        click(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "creative was refused");
        assertFalse(boar.isEmpty() || exhausted(inbox), "a creative use killed the Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAutomaticUseSkipsASpentGuInSilence(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.FIVE, inbox);
        ItemStack gu = spent(refined(ModItems.SELF_RELIANCE_GU_2.get(), 0));
        player.getInventory().setItem(BAG_SLOT, gu);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.24F);

        AutoUse.tryStart(player);
        AutoUse.tryStart(player);

        assertFalse(player.hasEffect(ModEffects.SELF_RELIANCE_GU), "a spent Gu drove itself");
        assertFalse(gu.isEmpty() || exhausted(inbox), "a spent Gu drove itself to death");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a skipped use paid essence");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedDriveOfASpentGuLandsAndExhaustsOnlyIt(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.FIVE, inbox);
        ItemStack amplifier = refined(ModItems.AMPLIFY_EFFECT_GU_3.get(), 9);
        player.setItemInHand(InteractionHand.MAIN_HAND, amplifier);
        ItemStack boar = spent(refined(ModItems.FLOWER_BOAR_GU_1.get(), 0));
        player.getInventory().setItem(HOTBAR_SLOT, boar);
        long essence = ApertureEssenceService.getSpendable(player);

        ClientIntents.amplifyDrive(player, HOTBAR_SLOT);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the forced drive did not land");
        assertEquals(essence - BOAR_COST - AMPLIFIER_COST, ApertureEssenceService.getSpendable(player));
        assertTrue(boar.isEmpty(), "the forced Gu outlived its use");
        assertTrue(exhausted(inbox), "no exhaustion message");
        assertFalse(amplifier.isEmpty(), "the amplifier died with the driven Gu");
        assertEquals(1, used(amplifier), "the amplifier did not pay its own use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aKillingMoveCastOfASpentMainGuLandsAndExhaustsOnlyIt(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, Rank.FIVE, inbox);
        KillingMove move = KillingMove.LITTLE_LIGHT_AMPLIFY;
        KillingMoveService.learn(player, move);
        ItemStack moonlight = refined(ModItems.MOONLIGHT_GU_1.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, moonlight);
        ItemStack light = refined(ModItems.LITTLE_LIGHT_GU_1.get(), 2);
        player.getInventory().setItem(HOTBAR_SLOT, light);
        KillingMoveService.toggle(player, move);
        assertTrue(KillingMoveService.isActive(player, move), "the move did not switch on");
        spent(moonlight);
        long essence = ApertureEssenceService.getSpendable(player);

        assertTrue(MoonBladeDrive.drive(player, MoonBladeDrive.PLAIN) != null, "the forced cast did not land");
        assertEquals(essence - BLADE_COST - move.getPartnerEssence(), ApertureEssenceService.getSpendable(player));
        assertTrue(moonlight.isEmpty(), "the forced main Gu outlived its cast");
        assertTrue(exhausted(inbox), "no exhaustion message");
        assertFalse(light.isEmpty(), "the partner died with the main Gu");
        helper.succeed();
    }

    // Man As Before with today's uses and overdraft spent, a day-old snapshot and the holder at 4 health.
    private static ItemStack shortAsBefore(GameTestHelper helper, ServerPlayer player) {
        ItemStack gu = spent(refined(ModItems.MAN_AS_BEFORE_GU_5.get(), 0));
        long now = helper.getLevel().getGameTime();
        player.setHealth(player.getMaxHealth());
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT
                .with(PlayerSnapshot.capture(player, now - RewindClock.DAY_TICKS)));
        player.setHealth(4.0F);
        return gu;
    }

    private static void click(GameTestHelper helper, ServerPlayer player, ItemStack gu) {
        player.setItemInHand(InteractionHand.MAIN_HAND, gu);
        charge(helper, player, gu);
    }

    private static void vital(ServerPlayer player, ItemStack gu) {
        VitalGuState.bind(gu, player, ApertureData.PRIMARY);
        ApertureStorageService.adoptVital(player, ApertureData.PRIMARY, gu);
    }

    private static ServerPlayer holder(GameTestHelper helper, Rank rank, List<Component> inbox) {
        return GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-forced-use-mock").inbox(inbox).at(STAND), rank);
    }

    private static ServerPlayer creativeHolder(GameTestHelper helper, Rank rank, List<Component> inbox) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-forced-use-mock").creative(() -> true)
                .inbox(inbox).at(STAND);
        player.getAbilities().instabuild = true;
        return GameTestGu.awakened(player, rank);
    }
}
