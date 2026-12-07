package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.InfoModel;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.Flesh;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinService;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.form.defense.SkinHardening;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.checkForm;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.formOf;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER;
import static net.alex.guzhenren.gametest.GameTestPlayers.ground;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家的玉皮：穿上并投射效果；到期脱落（心跳亦然）；真实攻击固定减伤，整击抵消则取消该击；穿皮时的门槛；重生脱落，末
 * 地返回不脱；死亡重置永久部位。生效门槛为该蛊的临时换皮形态（{@code SkinHardening}），经
 * {@code GameTestGu.checkForm} 直接询问；玉皮蛊与白玉蛊同属临时换皮，共用「玩家 × 形态」一条冷却。永久皮、筋、骨归
 * {@code BodyTemperingGameTests}。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JadeSkinGameTests {
    private JadeSkinGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void wearingWritesTheSkinAndProjectsItsEffect(GameTestHelper helper) {
        ServerPlayer player = survival(helper);

        BodyService.wearSkin(player, Skin.JADE_SKIN, 60 * Ticks.SECOND);
        SkinService.tickSkin(player);

        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertEquals(60L * Ticks.SECOND, BodyService.getSkinTicksLeft(player));
        MobEffectInstance effect = player.getEffect(ModEffects.JADE_SKIN_GU);
        assertNotNull(effect, () -> "jade skin effect not projected");
        assertEquals(60 * Ticks.SECOND, effect.getDuration());
        assertFalse(player.hasEffect(ModEffects.WHITE_JADE_GU));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSkinThatRanOutIsShedAndItsEffectRemoved(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 60 * Ticks.SECOND);
        SkinService.tickSkin(player);
        assertTrue(player.hasEffect(ModEffects.WHITE_JADE_GU));

        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 0);
        SkinService.tickSkin(player);

        assertEquals(Skin.NATIVE, BodyService.getSkin(player));
        assertEquals(BodyData.UNTRACKED, BodyService.get(player).skinEndTick());
        assertFalse(player.hasEffect(ModEffects.WHITE_JADE_GU));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void milkCannotStrandTheSkinTheHeartbeatReappliesIt(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.JADE_SKIN, 30 * Ticks.SECOND);
        SkinService.tickSkin(player);

        player.removeAllEffects();
        assertFalse(player.hasEffect(ModEffects.JADE_SKIN_GU));
        SkinService.tickSkin(player);

        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertTrue(player.hasEffect(ModEffects.JADE_SKIN_GU));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHitLosesTheFlatReductionAndBypassingDamagePasses(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        DamageSource generic = player.damageSources().generic();
        DamageSource kill = player.damageSources().genericKill();
        DamageSource starve = player.damageSources().starve();

        assertEquals(10.0F, SkinService.reduceDamage(player, generic, 10.0F));
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 60 * Ticks.SECOND);
        assertEquals(6.0F, SkinService.reduceDamage(player, generic, 10.0F));
        assertEquals(0.0F, SkinService.reduceDamage(player, generic, 3.0F));
        assertEquals(10.0F, SkinService.reduceDamage(player, kill, 10.0F));
        assertEquals(10.0F, SkinService.reduceDamage(player, starve, 10.0F));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRealHitOnAWhiteJadeSkinCostsFourLess(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-jade-skin-gametest")
                .pastSpawnInvulnerability().at(CENTER);
        float before = player.getHealth();
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 60 * Ticks.SECOND);

        assertTrue(player.hurt(player.damageSources().generic(), 8.0F), "the hit was refused");

        assertEquals(before - 4.0F, player.getHealth(), 0.001D);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void eitherGuIsRefusedWhileAnySkinIsWorn(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        Item jade = ModItems.JADE_SKIN_GU_1.get();
        Item white = ModItems.WHITE_JADE_GU_2.get();

        assertNull(payoutGate(jade, player));
        assertNull(payoutGate(white, player));

        BodyService.wearSkin(player, Skin.JADE_SKIN, 60 * Ticks.SECOND);
        GuItem.Refusal jadeRefusal = payoutGate(jade, player);
        GuItem.Refusal whiteRefusal = payoutGate(white, player);
        assertNotNull(jadeRefusal, () -> "the jade skin Gu stacked on a worn skin");
        assertNotNull(whiteRefusal, () -> "the white jade Gu replaced a worn skin");
        assertEquals("guzhenren.item.failed.tempering_taken", jadeRefusal.key());
        assertEquals("guzhenren.item.failed.tempering_taken", whiteRefusal.key());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void respawnShedsTheSkin(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 60 * Ticks.SECOND);

        BodyService.revive(player);
        SkinService.tickSkin(player);

        assertEquals(Skin.NATIVE, BodyService.getSkin(player));
        assertFalse(player.hasEffect(ModEffects.WHITE_JADE_GU));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theTwoGuWearTheirOwnSkinForTheirOwnTime(GameTestHelper helper) {
        SkinHardening jade = formOf(ModItems.JADE_SKIN_GU_1.get(), SkinHardening.class);
        SkinHardening white = formOf(ModItems.WHITE_JADE_GU_2.get(), SkinHardening.class);

        assertEquals(Skin.JADE_SKIN, jade.getSkin());
        assertEquals(60 * Ticks.SECOND, jade.getDurationTicks());
        assertEquals(Skin.WHITE_JADE_SKIN, white.getSkin());
        assertEquals(90 * Ticks.SECOND, white.getDurationTicks());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWhiteJadeGuWearsItsOwnTimeAndCoolsThirtyTimesRankPlusOneSeconds(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        GameTestGu.awakened(player, Rank.TWO);
        ItemStack stack = hold(player, ModItems.WHITE_JADE_GU_2.get());

        click(helper, player, stack);

        assertEquals(Skin.WHITE_JADE_SKIN, BodyService.getSkin(player));
        assertEquals(90L * Ticks.SECOND, BodyService.getSkinTicksLeft(player));
        assertEquals(90 * Ticks.SECOND, GameTestGu.cooldownLeft(player, stack), "not 30 × (R + 1) seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void jadeAndWhiteJadeShareOneCooldown(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        GameTestGu.awakened(player, Rank.TWO);
        ItemStack jade = hold(player, ModItems.JADE_SKIN_GU_1.get());
        click(helper, player, jade);
        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertTrue(player.getCooldowns().isOnCooldown(ModItems.WHITE_JADE_GU_2.get()),
                "the jade skin use left the white jade Gu unmasked");

        BodyService.shedSkin(player);
        ItemStack white = hold(player, ModItems.WHITE_JADE_GU_2.get());
        long essence = ApertureEssenceService.getSpendable(player);
        click(helper, player, white);
        assertEquals(Skin.NATIVE, BodyService.getSkin(player), "the white jade Gu wore a skin through the cooldown");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused white jade use still paid");
        assertEquals(0, used(white), "a refused white jade use still ate");
        assertEquals(60 * Ticks.SECOND, GameTestGu.cooldownLeft(player, GuType.SKIN_HARDENING),
                "the shared cooldown is not the jade skin Gu's 60 seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedJadeSkinGuMultipliesItsTime(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        GameTestGu.awakened(player, Rank.THREE);
        ItemStack stack = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.JADE_SKIN_GU_1.get());

        click(helper, player, stack);

        assertEquals(3L * 60L * Ticks.SECOND, BodyService.getSkinTicksLeft(player));
        assertNull(AmplifyCharge.get(stack), "the one charge stayed on the jade skin Gu after its use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theHeartbeatShedsARunOutJadeSkin(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.JADE_SKIN, 0);
        SkinService.tickSkin(player);
        player.tickCount = Heartbeat.HEARTBEAT_TICKS;

        Heartbeat.beat(player);

        assertEquals(Skin.NATIVE, BodyService.getSkin(player));
        assertFalse(player.hasEffect(ModEffects.JADE_SKIN_GU));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRunOutSkinTurnsNothingBeforeTheHeartbeatShedsIt(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 0);

        assertEquals(10.0F, SkinService.reduceDamage(player, player.damageSources().generic(), 10.0F));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHitTurnedWholeIsCancelledWithoutKnockbackOrInvulnerability(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-jade-skin-gametest")
                .pastSpawnInvulnerability().at(CENTER);
        float before = player.getHealth();
        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 60 * Ticks.SECOND);

        assertFalse(player.hurt(player.damageSources().generic(), 3.0F), "a hit turned whole still landed");

        assertEquals(before, player.getHealth(), 0.001D);
        assertEquals(0, player.invulnerableTime);
        assertTrue(player.hurt(player.damageSources().generic(), 5.0F), "a hit the skin only dented was refused");
        assertEquals(before - 1.0F, player.getHealth(), 0.001D);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theEndReturnIsNoRespawnAndKeepsTheSkin(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.JADE_SKIN, 60 * Ticks.SECOND);

        ServerPlayer returned = GameTestPlayers.respawn(helper, player, false, false);
        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(returned));

        ServerPlayer reborn = GameTestPlayers.respawn(helper, returned, true, true);
        assertEquals(Skin.NATIVE, BodyService.getSkin(reborn));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void onlyADeathWithoutKeepInventoryResetsThePermanentParts(GameTestHelper helper) {
        ground(helper);
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-jade-skin-gametest").at(CENTER);
        BodyService.wearSkin(player, Skin.IRON_SKIN_2, 0);
        BodyService.temperBone(player, Bone.IRON_BONE_3);

        ServerPlayer kept = GameTestPlayers.respawn(helper, player, true, true);
        assertEquals(Skin.IRON_SKIN_2, BodyService.getSkin(kept));
        assertEquals(Bone.IRON_BONE_3, BodyService.getBone(kept));

        ServerPlayer wiped = GameTestPlayers.respawn(helper, kept, true, false);
        assertEquals(Skin.NATIVE, BodyService.getSkin(wiped));
        assertEquals(Bone.NATIVE, BodyService.getBone(wiped));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRefinedJadeSkinGuPaysEssenceAndHungerAndWearsTheSkin(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        GameTestGu.awakened(player, Rank.ONE);
        Item item = ModItems.JADE_SKIN_GU_1.get();
        ItemStack stack = hold(player, item, 14);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, stack);

        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertEquals(essence - 40L, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(stack));
        assertTrue(player.getCooldowns().isOnCooldown(item), "no item cooldown after the use");

        click(helper, player, stack);
        assertEquals(essence - 40L, ApertureEssenceService.getSpendable(player), "a refused use still paid");
        assertEquals(1, used(stack), "a refused use still ate");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void ironBonesSurviveJoinAndCloneAndFallWithTheReset(GameTestHelper helper) {
        ground(helper);
        ServerPlayer to = GameTestPlayers.survival(helper, "gzr-jade-skin-gametest").at(CENTER);
        double baseHealth = to.getMaxHealth();
        double baseKnockback = to.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        BodyService.temperBone(to, Bone.IRON_BONE_4);

        to = GameTestPlayers.relog(helper, to);
        assertEquals(baseHealth + 10.0D, to.getMaxHealth(), 0.001D);
        assertEquals(baseKnockback + 0.6D, to.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.001D);

        to = GameTestPlayers.respawn(helper, to, true, true);
        assertEquals(baseHealth + 10.0D, to.getMaxHealth(), 0.001D);
        assertEquals(baseKnockback + 0.6D, to.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.001D);

        to = GameTestPlayers.respawn(helper, to, true, false);
        assertEquals(baseHealth, to.getMaxHealth(), 0.001D);
        assertEquals(baseKnockback, to.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.001D);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theBodyRowsNameTheTendonsBonesSkinAndFleshInOrder(GameTestHelper helper) {
        ServerPlayer player = survival(helper);
        BodyService.wearSkin(player, Skin.IRON_SKIN_3, 0);
        BodyService.temperTendon(player, Tendon.STEEL_TENDON_3);
        BodyService.temperBone(player, Bone.IRON_BONE_3);

        List<InfoModel.Entry> entries = InfoModel.buildBodyRows(player).stream().map(InfoModel.Row::entry).toList();
        int tendon = entries.indexOf(new InfoModel.TendonRow(Tendon.STEEL_TENDON_3));

        assertTrue(tendon >= 0, "tendon row missing");
        assertEquals(List.of(new InfoModel.TendonRow(Tendon.STEEL_TENDON_3), new InfoModel.BoneRow(Bone.IRON_BONE_3),
                        new InfoModel.SkinRow(Skin.IRON_SKIN_3), new InfoModel.FleshRow(Flesh.NATIVE)),
                entries.subList(tendon, tendon + 4));
        helper.succeed();
    }

    private static GuItem.Refusal payoutGate(Item gu, ServerPlayer player) {
        return checkForm(player, new ItemStack(gu));
    }

    private static ServerPlayer survival(GameTestHelper helper) {
        return GameTestPlayers.survival(helper, "gzr-jade-skin-gametest").onGround();
    }
}
