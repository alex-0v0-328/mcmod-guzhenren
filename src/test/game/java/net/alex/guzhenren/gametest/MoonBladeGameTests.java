package net.alex.guzhenren.gametest;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.effect.BleedingEffect;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.entity.projectile.ProjectileHits;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.form.attack.MoonBlade;
import net.alex.guzhenren.item.gu.form.attack.moonblade.MoonBladeDrive;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.network.ClientIntents;
import net.alex.guzhenren.network.payload.MoonBladePayload;
import net.alex.guzhenren.registry.damage.ModDamageTypes;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.entity.ModEntityTypes;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.applyForm;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.formOf;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 月刃与流血测试。
 * <ul>
 *   <li>月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]、血月蛊[Blood Moon Gu]的月刃对无甲目标打登记伤害，类型
 *       {@code guzhenren:moon_blade}，归射手；仅血月刃留流血 {@link MoonBladeEntity#BLEEDING_TICKS}，每跳 1 点、
 *       无视护甲，类型 {@code guzhenren:bleeding}；牛奶只解流血，不解本模组其他效果。</li>
 *   <li>未命中月刃飞满最长飞行距离后消失（月光刃 16 tick、血月刃 32 tick）、不存档；测试中悬停，因场景墙挡真实飞行。</li>
 *   <li>带目标的 {@code MoonBladeEntity.shoot} 弯向视线外 2 格静止目标，也中视线上目标，追横移目标，被中间墙挡下；
 *       无目标月刃直飞越过，不锁定、不倾斜。</li>
 *   <li>服务端校验客户端目标（{@code MoonBladeDrive.resolveTarget}）：收前方活体；拒身后、本人、无实体 id。</li>
 *   <li>命中规则（{@link ProjectileHits}，气波共用）：月刃打射手自己的宠物；两道月刃相继打碎盔甲架；穿过旁观者打到身后的
 *       目标；射手不被选作锁定目标，刚发射离手时也不挨打；伤到射手自己的伤害减半、伤到别人的不减半。</li>
 *   <li>功倍增幅（挂在蛊上的 {@link AmplifyCharge}）乘月刃的直接伤害、不乘血月刃的流血（流血仍是 1 级、
 *       {@link MoonBladeEntity#BLEEDING_TICKS}）；每发一刃扣 1 次，落空也扣，扣完即移除、下一刃打原伤害。三只月刃蛊按设计表
 *       声明标签（月刃、主动、按天计高频、单体、攻击增幅）、单次真元 10 / 80 / 640、冷却 0.5 秒（三只共享「玩家 × 月刃」
 *       一条）与饱食度。</li>
 *   <li>右键轻点经 {@link MoonBladePayload} 编解码后交 {@code ClientIntents.moonBlade}：一发月刃、扣 10 真元、记 1 次饱食
 *       度并进冷却；带复验通过的目标弯飞命中视线外目标，目标在身后被服务端拒绝或不带目标都直飞；真元差 1 点即拒、不扣不
 *       记不冷却，补足即射；零真元生存玩家被拒；创造模式不看真元也不扣；野生月刃蛊什么也不发；另一只月刃蛊在冷却内被静默
 *       放过（原版冷却镜像挡下）。</li>
 *   <li>⚠ 模拟玩家的连接不逐刻推进，原版物品冷却不会自己走完；等过冷却后要手动推进 {@code getCooldowns().tick()}。</li>
 *   <li>目标为射手南方 3 格的无意识村民；射手朝南（yaw 0），经真实的月刃形态 {@link MoonBlade} 发射；月刃每 tick 飞 1.5
 *       格，数 tick 内命中，检查前先等 {@link #FLIGHT_TICKS}。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoonBladeGameTests {

    private static final Vec3 STAND = new Vec3(4.5, 1.0, 4.5);
    private static final BlockPos TARGET = new BlockPos(4, 1, 7);
    /** 视线东侧 2 格：直飞月刃（宽 0.8）打不中，锁定月刃必须命中。 */
    private static final BlockPos OFF_LINE_TARGET = new BlockPos(6, 1, 7);
    private static final int FLIGHT_TICKS = 8;
    private static final float TARGET_HEALTH = 200.0F;
    private static final double EPSILON = 1.0E-6D;
    private static final long MOONLIGHT_ESSENCE = 10L;

    private MoonBladeGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void moonlightBladeTakesSixAndLeavesNoBleeding(GameTestHelper helper) {
        shootAtTarget(helper, ModItems.MOONLIGHT_GU_1.get(), 6.0F, false);
    }

    @GameTest(template = "empty9x9x9")
    public static void moonglowBladeTakesEighteenAndLeavesNoBleeding(GameTestHelper helper) {
        shootAtTarget(helper, ModItems.MOONGLOW_GU_2.get(), 18.0F, false);
    }

    @GameTest(template = "empty9x9x9")
    public static void bloodMoonBladeTakesFiftyFourAndLeavesBleedingForFiveSeconds(GameTestHelper helper) {
        shootAtTarget(helper, ModItems.BLOOD_MOON_GU_3.get(), 54.0F, true);
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifyChargeMultipliesTheBladeDamageButNotTheBleeding(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper);
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.BLOOD_MOON_GU_3.get());
        assertEquals(20, charge(gu).usesLeft(), "an attack charge on a high-frequency Gu is not 20 uses");

        tap(player, MoonBladeDrive.NO_TARGET);
        assertEquals(19, charge(gu).usesLeft(), "a blade did not spend one charge");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(3 * 54.0F, TARGET_HEALTH - villager.getHealth(), 0.0001);
            MobEffectInstance bleeding = assertNotNull(villager.getEffect(ModEffects.BLEEDING),
                    () -> "the boosted Blood Moon Blade left no Bleeding");
            assertEquals(0, bleeding.getAmplifier(), "the boost raised the Bleeding level");
            assertTrue(bleeding.getDuration() <= MoonBladeEntity.BLEEDING_TICKS
                    && bleeding.getDuration() > MoonBladeEntity.BLEEDING_TICKS - FLIGHT_TICKS - 1,
                    "the boost changed how long Bleeding lasts");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnboostedMoonlightCastThroughTheDriveTakesTheBaseDamage(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get());

        tap(player, MoonBladeDrive.NO_TARGET);

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            helper.succeed();
        });
    }

    //region the tap [轻点]
    @GameTest(template = "empty9x9x9")
    public static void aTapFiresOneBladeBillsTheEssenceCountsAUseAndCools(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player, MoonBladeDrive.NO_TARGET);

        assertEquals(1, blades(helper, player).size(), "a tap did not fire exactly one blade");
        assertEquals(essence - MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonlight), "a tap did not count one use");
        assertTrue(player.getCooldowns().isOnCooldown(moonlight.getItem()), "a tap took no cooldown");
        assertEquals(10, cooldownLeft(player, GuType.MOON_BLADE), "the moon blade cooldown is not half a second");
        assertTrue(player.getCooldowns().isOnCooldown(ModItems.MOONGLOW_GU_2.get()), "the Moonglow Gu was not masked");
        assertTrue(player.getCooldowns().isOnCooldown(ModItems.BLOOD_MOON_GU_3.get()),
                "the Blood Moon Gu was not masked");
        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTapWithALockedTargetCurvesOntoItOffTheLine(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper, OFF_LINE_TARGET);
        hold(player, ModItems.MOONLIGHT_GU_1.get());

        tap(player, villager.getId());

        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertTrue(blade.isLocked(), "a target that passed the server check was not locked");
        assertNotNull(blade.getArc(), () -> "a locked tap flies no arc");
        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTapWhoseTargetFailsTheServerCheckFliesStraight(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager behind = target(helper, new BlockPos(4, 1, 1));
        Villager offLine = target(helper, OFF_LINE_TARGET);
        hold(player, ModItems.MOONLIGHT_GU_1.get());

        tap(player, behind.getId());

        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertFalse(blade.isLocked(), "a target behind the caster was locked");
        assertNull(blade.getArc());
        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(TARGET_HEALTH, behind.getHealth(), 0.0);
            assertEquals(TARGET_HEALTH, offLine.getHealth(), 0.0);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTapWithoutATargetFliesStraightPastOneOffTheLine(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper, OFF_LINE_TARGET);
        hold(player, ModItems.MOONLIGHT_GU_1.get());

        tap(player, MoonBladeDrive.NO_TARGET);

        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertFalse(blade.isLocked(), "a tap without a target was locked");
        assertNull(blade.getArc());
        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(TARGET_HEALTH, villager.getHealth(), 0.0);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTapShortOfTheEssenceRefusesAndBillsNothingThenFiresWhenTopped(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player) - (MOONLIGHT_ESSENCE - 1L));

        tap(player, MoonBladeDrive.NO_TARGET);

        assertTrue(blades(helper, player).isEmpty(), "a refused tap shot a blade");
        assertEquals(MOONLIGHT_ESSENCE - 1L, ApertureEssenceService.getSpendable(player), "a refused tap took essence");
        assertEquals(0, used(moonlight), "a refused tap counted a use");
        assertFalse(player.getCooldowns().isOnCooldown(moonlight.getItem()), "a refused tap took a cooldown");

        ApertureEssenceService.add(player, 1L);
        tap(player, MoonBladeDrive.NO_TARGET);

        assertEquals(1, blades(helper, player).size());
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonlight));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSurvivalTapOnAnEmptyPoolRefuses(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        tap(player, MoonBladeDrive.NO_TARGET);

        assertTrue(blades(helper, player).isEmpty());
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(moonlight));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativeTapNeedsNoEssenceAndTakesNone(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        player.getAbilities().instabuild = true;
        Villager villager = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        tap(player, MoonBladeDrive.NO_TARGET);

        assertEquals(1, blades(helper, player).size());
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "a creative tap took essence");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            villager.invulnerableTime = 0;
            clearCooldown(player, moonlight);
            ApertureEssenceService.add(player, 5L);
            tap(player, MoonBladeDrive.NO_TARGET);

            assertEquals(1, blades(helper, player).size());
            assertEquals(5L, ApertureEssenceService.getSpendable(player), "a tap short of the cost took the pool");
            helper.succeedWhen(() -> assertEquals(12.0, TARGET_HEALTH - villager.getHealth(), 0.0001));
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTapWithAWildMoonlightGuLandsNothing(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MOONLIGHT_GU_1.get()));
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player, MoonBladeDrive.NO_TARGET);

        assertTrue(blades(helper, player).isEmpty());
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertFalse(MoonBladeDrive.isBladeGu(player.getMainHandItem()), "a wild Moonlight Gu was taken");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondBladeGuSharesTheHalfSecondCooldown(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        hold(player, ModItems.MOONLIGHT_GU_1.get());
        tap(player, MoonBladeDrive.NO_TARGET);
        ItemStack moonglow = hold(player, ModItems.MOONGLOW_GU_2.get());
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player, MoonBladeDrive.NO_TARGET);

        assertEquals(1, blades(helper, player).size(), "the Moonglow Gu fired through the shared cooldown");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the cooled Moonglow Gu took 80 essence");
        assertEquals(0, used(moonglow), "the cooled Moonglow Gu counted a use");
        helper.runAfterDelay(10L, () -> {
            assertEquals(0, cooldownLeft(player, GuType.MOON_BLADE), "the shared cooldown outlived half a second");
            for (int tick = 0; tick < 10; tick++) player.getCooldowns().tick();
            tap(player, MoonBladeDrive.NO_TARGET);
            assertEquals(1, used(moonglow), "the Moonglow Gu did not fire once the cooldown ran out");
            helper.succeed();
        });
    }
    //endregion

    //region the amplify charge [功倍增幅]
    @GameTest(template = "empty9x9x9")
    public static void aMissedBladeStillSpendsOneAmplifyCharge(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.MOONLIGHT_GU_1.get());

        tap(player, MoonBladeDrive.NO_TARGET);

        assertEquals(1, blades(helper, player).size(), "no blade flew");
        assertEquals(19, charge(gu).usesLeft(), "a blade that hits nothing still spends one charge");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedBladeSpendsItsLastChargeAndThenHitsPlain(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(shooter(helper), Rank.FIVE);
        Villager villager = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get());
        moonlight.set(ModDataComponents.AMPLIFY_CHARGE, new AmplifyCharge(3, 1,
                BuiltInRegistries.ITEM.getKey(ModItems.AMPLIFY_EFFECT_GU_3.get())));

        tap(player, MoonBladeDrive.NO_TARGET);
        assertNull(AmplifyCharge.get(moonlight), "the last charge stayed on the Gu");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(18.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            villager.invulnerableTime = 0;
            clearCooldown(player, moonlight);
            tap(player, MoonBladeDrive.NO_TARGET);
            helper.succeedWhen(() -> assertEquals(24.0, TARGET_HEALTH - villager.getHealth(), 0.0001));
        });
    }
    //endregion

    @GameTest(template = "empty9x9x9")
    public static void theMoonBladeGusDeclareTheSpecTagsCostsAndSatiety(GameTestHelper helper) {
        Item[] gus = {ModItems.MOONLIGHT_GU_1.get(), ModItems.MOONGLOW_GU_2.get(), ModItems.BLOOD_MOON_GU_3.get()};
        GuPath[] paths = {GuPath.MOON, GuPath.MOON, GuPath.BLOOD};
        long[] essence = {10L, 80L, 640L};
        int[] days = {2, 5, 9};

        for (int at = 0; at < gus.length; at++) {
            Item gu = gus[at];
            GuRow row = GameTestGu.row(gu);
            GuTagSet tags = row.getTags();
            assertEquals(paths[at], tags.path(), gu + " path");
            assertEquals(GuType.MOON_BLADE, tags.type());
            assertEquals(Set.of(GuUse.ACTIVE), tags.uses());
            assertEquals(GuRaise.DAILY_HIGH, tags.raise());
            assertEquals(GuTarget.SINGLE, tags.target());
            assertEquals(GuAmplify.ATTACK, tags.amplify());
            assertEquals(InputProfile.OWN_CHAIN, row.getForm().getInput());
            assertEquals(essence[at], CastFlow.getUseEssence(row), gu + " essence");
            assertEquals(10, row.getCooldownTicks(), gu + " cooldown");
            GuRaise raise = row.getRaise();
            assertEquals(days[at], raise.getSatietyCap(row.getRank()), gu + " days");
            assertEquals(40, raise.getUsesPerDay(), gu + " uses a day");
            assertEquals(5, raise.getOverdraft(), gu + " overdraft");
            assertEquals(1, raise.getHungryDaysPerOverdraft(), gu + " hungry days per overdraft");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void bleedingPulsesOnTheSecondAndNotBetween(GameTestHelper helper) {
        BleedingEffect bleeding = ModEffects.BLEEDING.get();

        assertTrue(bleeding.isPulseTick(Ticks.SECOND), "a whole second left pulses");
        assertTrue(bleeding.isPulseTick(5 * Ticks.SECOND));
        assertFalse(bleeding.isPulseTick(Ticks.SECOND - 1), "between seconds is quiet");
        assertFalse(bleeding.isPulseTick(Ticks.SECOND + 1));
        assertEquals(1.0, BleedingEffect.DAMAGE_PER_PULSE, 0.0);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void bleedingPulseTakesOnePointPastArmor(GameTestHelper helper) {
        Villager bare = target(helper);
        Villager armored = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(2, 1, 7));
        armored.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET_HEALTH);
        armored.setHealth(TARGET_HEALTH);
        armored.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
        armored.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(12.0);
        assertTrue(armored.getArmorValue() >= 20, "the fixture really wears armor");

        for (Villager villager : List.of(bare, armored)) {
            ModEffects.BLEEDING.get().applyEffectTick(villager, 0);
            assertEquals(1.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            DamageSource source = assertNotNull(villager.getLastDamageSource(), () -> "no damage was recorded");
            assertTrue(source.is(ModDamageTypes.BLEEDING), "the pulse is Bleeding damage");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void bleedingPulsesThreeTimesInThreeSeconds(GameTestHelper helper) {
        Villager villager = target(helper);
        villager.addEffect(ModEffects.instance(ModEffects.BLEEDING, 3 * Ticks.SECOND + 1));

        helper.runAfterDelay(2L * Ticks.SECOND + 10, () -> {
            float lost = TARGET_HEALTH - villager.getHealth();
            assertEquals(3.0, lost, 0.0001);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void milkCuresBleedingButNotTheModsOtherEffects(GameTestHelper helper) {
        Villager villager = target(helper);
        villager.addEffect(ModEffects.instance(ModEffects.BLEEDING, 600));
        villager.addEffect(ModEffects.instance(ModEffects.FLOWER_BOAR_GU, 600));

        villager.removeEffectsCuredBy(EffectCures.MILK);

        assertFalse(villager.hasEffect(ModEffects.BLEEDING), "milk clears Bleeding");
        assertTrue(villager.hasEffect(ModEffects.FLOWER_BOAR_GU), "milk spares the mod's other effects");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aMissedBladeVanishesAfterItsLifetimeAndIsNeverSaved(GameTestHelper helper) {
        vanishesAfterItsLifetime(helper, MoonBladeEntity.Variant.MOONLIGHT, 16);
    }

    @GameTest(template = "empty9x9x9")
    public static void aMissedBloodBladeFliesTwiceAsLongAsAMoonlightOne(GameTestHelper helper) {
        vanishesAfterItsLifetime(helper, MoonBladeEntity.Variant.BLOOD, 32);
    }

    private static void vanishesAfterItsLifetime(GameTestHelper helper, MoonBladeEntity.Variant variant,
                                                 int lifetimeTicks) {
        ServerPlayer player = shooter(helper);
        MoonBladeEntity.shoot(player, variant, 6.0F);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        blade.setDeltaMovement(Vec3.ZERO);
        assertFalse(blade.shouldBeSaved(), "a blade is never written to a chunk");
        assertEquals(lifetimeTicks, blade.getLifetimeTicks());

        helper.runAfterDelay(lifetimeTicks - 4L, () -> {
            assertFalse(blade.isRemoved(), "still alive before its lifetime ends");
            helper.runAfterDelay(8L, () -> {
                assertTrue(blade.isRemoved(), "gone after its lifetime");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aLockedBladeCurvesToAStillTargetOffTheLine(GameTestHelper helper) {
        lockedShotLands(helper, target(helper, OFF_LINE_TARGET));
    }

    @GameTest(template = "empty9x9x9")
    public static void aLockedBladeHitsAStillTargetOnTheLine(GameTestHelper helper) {
        lockedShotLands(helper, target(helper));
    }

    @GameTest(template = "empty9x9x9")
    public static void aLockedBladeFollowsATargetWalkingSideways(GameTestHelper helper) {
        ServerPlayer player = shooter(helper, new Vec3(1.5, 1.0, 1.5));
        Villager villager = target(helper, new BlockPos(1, 1, 7));
        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F, villager);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertTrue(blade.isLocked(), "the blade is locked on");
        helper.onEachTick(() -> {
            if (!blade.isRemoved()) villager.setPos(villager.getX() + 0.5D, villager.getY(), villager.getZ());
        });

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertTrue(villager.getX() > helper.absoluteVec(new Vec3(2.5D, 0.0D, 0.0D)).x,
                    "the target really walked off the line while the blade flew");
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            assertTrue(blade.isRemoved(), "the blade ends on the hit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnlockedBladeFliesStraightPastATargetOffTheLine(GameTestHelper helper) {
        ServerPlayer player = shooter(helper);
        Villager villager = target(helper, OFF_LINE_TARGET);
        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        double x = blade.getX();
        assertFalse(blade.isLocked(), "no target, no lock");
        assertNull(blade.getArc());
        assertEquals(0.0, blade.getBankDegrees(), 0.0);

        helper.runAfterDelay(2L, () -> {
            assertTrue(Math.abs(blade.getX() - x) < EPSILON, "a straight blade keeps its line");
            assertTrue(blade.getZ() > player.getZ() + 2.0D, "and flies on");
            helper.runAfterDelay(FLIGHT_TICKS - 2L, () -> {
                assertEquals(TARGET_HEALTH, villager.getHealth(), 0.0);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aWallStopsALockedBlade(GameTestHelper helper) {
        for (int x = 1; x <= 7; x++) {
            for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
        }
        ServerPlayer player = shooter(helper);
        Villager villager = target(helper);
        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F, villager);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertTrue(blade.isLocked(), "the blade is locked on");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(TARGET_HEALTH, villager.getHealth(), 0.0);
            assertTrue(blade.isRemoved(), "the blade ended on the wall");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void theServerTakesATargetAheadAndRefusesOneBehindOrItself(GameTestHelper helper) {
        ServerPlayer player = shooter(helper);
        Villager ahead = target(helper, OFF_LINE_TARGET);
        Villager behind = target(helper, new BlockPos(4, 1, 1));

        MoonBladeEntity.Variant variant = MoonBladeEntity.Variant.MOONLIGHT;
        assertTrue(MoonBladeDrive.resolveTarget(player, variant, ahead.getId()) == ahead, "a target ahead is taken");
        assertNull(MoonBladeDrive.resolveTarget(player, variant, behind.getId()));
        assertNull(MoonBladeDrive.resolveTarget(player, variant, player.getId()));
        assertNull(MoonBladeDrive.resolveTarget(player, variant, MoonBladeDrive.NO_TARGET));
        assertNull(MoonBladeDrive.resolveTarget(player, variant, Integer.MAX_VALUE));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBladeHitsThePlayersOwnPet(GameTestHelper helper) {
        ServerPlayer player = shooter(helper);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, TARGET);
        wolf.tame(player);
        float before = wolf.getHealth();

        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F);

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, before - wolf.getHealth(), 0.0001);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void twoBladesBreakAnArmorStand(GameTestHelper helper) {
        ServerPlayer player = shooter(helper);
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, TARGET);

        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F);
        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F);

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertTrue(stand.isRemoved(), "the blades did not hurt the armor stand");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aBladeFliesThroughASpectatorAndHitsWhatIsBehind(GameTestHelper helper) {
        ServerPlayer player = shooter(helper);
        ServerPlayer watcher = GameTestPlayers.survival(helper, "gzr-moon-blade-spectator").spectator(() -> true)
                .pastSpawnInvulnerability().at(new Vec3(4.5, 1.0, 5.5));
        Villager villager = target(helper);

        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F);

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            assertEquals(watcher.getMaxHealth(), watcher.getHealth(), 0.0);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aBladeNeverLocksOntoItsCasterNorHitsThemOnLeaving(GameTestHelper helper) {
        ServerPlayer player = vulnerable(helper, STAND);

        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F, player);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertFalse(blade.isLocked(), "the blade locked onto its caster");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(player.getMaxHealth(), player.getHealth(), 0.0);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aBladeHitOnTheCasterTakesHalfAndOnAnyoneElseTakesAll(GameTestHelper helper) {
        ServerPlayer player = vulnerable(helper, STAND);
        ServerPlayer other = vulnerable(helper, new Vec3(1.5, 1.0, 1.5));
        MoonBladeEntity blade = new MoonBladeEntity(ModEntityTypes.MOON_BLADE.get(), helper.getLevel());
        blade.setOwner(player);
        DamageSource source = ModDamageTypes.source(blade, player, ModDamageTypes.MOON_BLADE);

        GameTestPlayers.withPvp(helper, true, () -> {
            assertTrue(player.hurt(source, 10.0F), "the blade did not hurt its caster");
            assertTrue(other.hurt(source, 10.0F), "the blade did not hurt another player");
        });

        assertEquals(10.0F * ProjectileHits.SELF_HIT_FACTOR, player.getMaxHealth() - player.getHealth(), 0.0001);
        assertEquals(10.0F, other.getMaxHealth() - other.getHealth(), 0.0001);
        helper.succeed();
    }

    private static void lockedShotLands(GameTestHelper helper, Villager villager) {
        ServerPlayer player = shooter(helper);
        MoonBladeEntity.shoot(player, MoonBladeEntity.Variant.MOONLIGHT, 6.0F, villager);
        MoonBladeEntity blade = blades(helper, player).getFirst();
        assertTrue(blade.isLocked(), "the blade is locked on");
        assertNotNull(blade.getArc(), () -> "a locked blade flies an arc");
        assertTrue(blade.getBankDegrees() != 0.0F, "a locked blade banks");
        assertTrue(blade.getLifetimeTicks() <= FLIGHT_TICKS, "a shot this short lands within the wait");

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(6.0, TARGET_HEALTH - villager.getHealth(), 0.0001);
            DamageSource source = assertNotNull(villager.getLastDamageSource(), () -> "no damage was recorded");
            assertTrue(source.is(ModDamageTypes.MOON_BLADE), "the hit is Moon Blade damage");
            assertTrue(blade.isRemoved(), "the blade ends on the hit");
            helper.succeed();
        });
    }

    private static void shootAtTarget(GameTestHelper helper, Item item, float damage,
                                      boolean bleeds) {
        ServerPlayer player = shooter(helper);
        Villager villager = target(helper);
        MoonBlade form = formOf(item, MoonBlade.class);
        assertEquals(bleeds, form.getVariant().bleeds(), "the variant matches the Gu");
        assertEquals(damage, form.getDamage(), 0.0);

        applyForm(player, new ItemStack(item));

        helper.runAfterDelay(FLIGHT_TICKS, () -> {
            assertEquals(damage, TARGET_HEALTH - villager.getHealth(), 0.0001);
            DamageSource source = assertNotNull(villager.getLastDamageSource(), () -> "no damage was recorded");
            assertTrue(source.is(ModDamageTypes.MOON_BLADE), "the hit is Moon Blade damage");
            assertTrue(source.getEntity() == player, "the shooter owns the hit");
            assertTrue(source.getDirectEntity() instanceof MoonBladeEntity, "the blade is the direct cause");
            MobEffectInstance bleeding = villager.getEffect(ModEffects.BLEEDING);
            if (bleeds) {
                assertNotNull(bleeding, () -> "the Blood Moon Blade leaves Bleeding");
                assertTrue(bleeding.getDuration() <= MoonBladeEntity.BLEEDING_TICKS
                        && bleeding.getDuration() > MoonBladeEntity.BLEEDING_TICKS - FLIGHT_TICKS - 1,
                        "Bleeding lasts five seconds from the hit");
            } else {
                assertFalse(villager.hasEffect(ModEffects.BLEEDING), "a plain blade leaves no Bleeding");
            }
            assertTrue(blades(helper, player).isEmpty(), "the blade ends on the hit");
            helper.succeed();
        });
    }

    /** 右键轻点：载荷照网络编解码一遍，再交给 {@code ModPayloads} 登记的同一个服务端入口。 */
    private static void tap(ServerPlayer player, int target) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MoonBladePayload.STREAM_CODEC.encode(buffer, new MoonBladePayload(target));
            ClientIntents.moonBlade(player, MoonBladePayload.STREAM_CODEC.decode(buffer).target());
        } finally {
            buffer.release();
        }
    }

    private static AmplifyCharge charge(ItemStack gu) {
        return assertNotNull(AmplifyCharge.get(gu), () -> gu + " carries no amplify charge");
    }

    private static List<MoonBladeEntity> blades(GameTestHelper helper, ServerPlayer player) {
        // Neighboring tests sit 14 blocks apart, well inside the radius: only this shooter's blades are ours.
        return helper.getLevel().getEntitiesOfClass(MoonBladeEntity.class, player.getBoundingBox().inflate(40.0),
                blade -> blade.getOwner() == player);
    }

    private static Villager target(GameTestHelper helper) { return target(helper, TARGET); }

    private static Villager target(GameTestHelper helper, BlockPos at) {
        Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, at);
        villager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET_HEALTH);
        villager.setHealth(TARGET_HEALTH);
        return villager;
    }

    private static ServerPlayer shooter(GameTestHelper helper) { return shooter(helper, STAND); }

    private static ServerPlayer shooter(GameTestHelper helper, Vec3 stand) {
        return GameTestPlayers.survival(helper, "gzr-moon-blade-mock").at(stand);
    }

    private static ServerPlayer vulnerable(GameTestHelper helper, Vec3 stand) {
        return GameTestPlayers.survival(helper, "gzr-moon-blade-mock").pastSpawnInvulnerability().at(stand);
    }
}
