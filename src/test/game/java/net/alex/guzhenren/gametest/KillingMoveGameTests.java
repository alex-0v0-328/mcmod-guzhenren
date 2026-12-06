package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.mind.KillingMoveData;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.killingmove.KillingMove;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveBookItem;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveService;
import net.alex.guzhenren.item.gu.mortal.path.moon.MoonBladeDrive;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoost;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoosts;
import net.alex.guzhenren.network.ClientIntents;
import net.alex.guzhenren.registry.entity.ModEntityTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.messages;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家的杀招[Killing Move]（经 {@code ClientIntents.killingMove}）：杀招不是蛊，开着它时核心蛊虫照常催动，只是主数值与
 * 单次真元各按杀招倍数乘大。
 * <ul>
 *   <li>ID 与标签：杀招 ID、杀招书注册名、翻译键三处同一个新 ID，旧 ID 查不到；核心蛊虫只看标签（月道攻伐类且功倍标签不
 *       是 {@code refuse}）：月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]是，血月蛊[Blood Moon Gu]、小光蛊[Little Light
 *       Gu]、花豕蛊不是；杀招书提示依次写核心蛊虫、辅助蛊虫、伤害倍数 2、真元倍数。</li>
 *   <li>开招：选招即开、不扣真元，只让辅助蛊虫（小光蛊）记 1 次饱食度[Satiety]；辅助蛊虫在快捷栏、主背包、副手或空窍存
 *       储皆可（存储者写回）；再选一次免费关；不领招的蛊、未知或旧 ID、野生或未炼化的辅助蛊虫都开不了。</li>
 *   <li>开招期间：月光蛊一发 20 真元、伤害 12，月芒蛊 160 真元、伤害 36，不再额外计辅助蛊虫的费，招保持开着；与功倍[Amplify
 *       Effect]连乘（月光蛊 ×5 功倍加杀招 ×2 即伤害 ×10，功倍修饰照常扣 1 次）；血月蛊轻点仍是普通月刃，不领招也不计辅
 *       助蛊虫的费。</li>
 *   <li>倍数只给主手的核心蛊虫：主手是非核心蛊虫（血月蛊、小光蛊）、核心蛊虫在副手、死亡后开关已关，倍数都读 1。</li>
 *   <li>拒绝：真元不够付翻倍后的单次价（19 点，普通一发本付得起）不射、不计费、招仍开，补到 20 点即射并清零；零真元生存玩
 *       家同样被拒；创造模式不受真元门槛限制，池不动。</li>
 *   <li>辅助蛊虫的饱食：最后一次透支开招照常生效，随后辅助蛊虫饿死而招仍可用；透支只剩 2 次且包里有石粒，开招后吃 1 份、
 *       透支回满；从满透支起手只提示一次「饿」；创造模式不饿死。</li>
 *   <li>学会：读书即学会并耗书，创造模式不耗，再读拒绝且不耗；未学会时不列、选招无效，普通催动照射；无
 *       {@code keepInventory} 死亡忘招，有则记住；开关仅同步不存档，死亡或重登都关。</li>
 *   <li>轮盘列表（{@code KillingMoveService.listUsable}）只列已学会且带辅助蛊虫或服务端标为存储支撑的招；月刃伤害读自被击
 *       中铁傀儡（100 血，无甲）。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KillingMoveGameTests {
    private KillingMoveGameTests() {}

    private static final Vec3 TARGET = new Vec3(4.5D, 1.0D, 7.5D);
    private static final BlockPos BLADE_POS = new BlockPos(4, 2, 4);
    private static final int SUPPORT_SLOT = 2;
    private static final int BAG_SLOT = 9;
    private static final String HUNGRY_KEY = "guzhenren.item.gu.satiety.hungry";
    private static final String MOVE = "mortal_killing_move_little_light_amplify";
    private static final String OLD_MOVE = "killing_move_mortal_little_light_amplify";
    private static final long MOONLIGHT_ESSENCE = 10L;
    private static final long MOONGLOW_ESSENCE = 80L;
    private static final long BLOOD_MOON_ESSENCE = 640L;

    //region the identity [标识与标签]
    @GameTest(template = "empty9x9x9")
    public static void theMoveBookAndTranslationShareOneNewId(GameTestHelper helper) {
        KillingMove move = KillingMove.LITTLE_LIGHT_AMPLIFY;

        assertEquals(MOVE, move.getId());
        assertEquals("guzhenren.killing_move." + MOVE, move.getTranslationKey());
        assertEquals(Guzhenren.id(MOVE), ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.getId());
        KillingMoveBookItem book = (KillingMoveBookItem) ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.get();
        assertEquals(move, book.getMove());
        assertSame(move, KillingMove.byId(MOVE));
        assertNull(KillingMove.byId(OLD_MOVE));
        assertTrue(BuiltInRegistries.ITEM.getOptional(Guzhenren.id(OLD_MOVE)).isEmpty(), "the old book is still registered");
        for (KillingMove each : KillingMove.values()) {
            Item registered = BuiltInRegistries.ITEM.get(Guzhenren.id(each.getId()));
            assertTrue(registered instanceof KillingMoveBookItem shelf && shelf.getMove() == each,
                    () -> each + " has no book under its own id");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theCoreGuIsJudgedByTagsAndTheNumbersAreTwoAndTwo(GameTestHelper helper) {
        KillingMove move = KillingMove.LITTLE_LIGHT_AMPLIFY;

        assertTrue(move.isCore((MortalGuItem) ModItems.MOONLIGHT_GU_1.get()), "Moonlight Gu is no core");
        assertTrue(move.isCore((MortalGuItem) ModItems.MOONGLOW_GU_2.get()), "Moonglow Gu is no core");
        assertFalse(move.isCore((MortalGuItem) ModItems.BLOOD_MOON_GU_3.get()), "Blood Moon Gu is a core");
        assertFalse(move.isCore((MortalGuItem) ModItems.LITTLE_LIGHT_GU_1.get()), "the support is a core");
        assertFalse(move.isCore((MortalGuItem) ModItems.FLOWER_BOAR_GU_1.get()), "Flower Boar Gu is a core");
        assertEquals(ModItems.LITTLE_LIGHT_GU_1.get(), move.getSupport().asItem());
        assertEquals(2, move.getValueFactor());
        assertEquals(2, move.getEssenceFactor());
        assertTrue(move.isSupport(refined(ModItems.LITTLE_LIGHT_GU_1.get())), "a refined Little Light Gu is no support");
        assertFalse(move.isSupport(new ItemStack(ModItems.LITTLE_LIGHT_GU_1.get())), "a wild Little Light Gu is a support");
        assertFalse(move.isSupport(refined(ModItems.MOONGLOW_GU_2.get())), "another Gu is a support");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void knowingAnyCoreFollowsTheLearnedMoveAndTheTags(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        MortalGuItem moonlight = (MortalGuItem) ModItems.MOONLIGHT_GU_1.get();
        MortalGuItem moonglow = (MortalGuItem) ModItems.MOONGLOW_GU_2.get();
        MortalGuItem bloodMoon = (MortalGuItem) ModItems.BLOOD_MOON_GU_3.get();
        assertFalse(KillingMoveService.knowsAnyCore(player, moonlight), "a core counted before learning");

        KillingMoveService.learn(player, KillingMove.LITTLE_LIGHT_AMPLIFY);

        assertTrue(KillingMoveService.knowsAnyCore(player, moonlight));
        assertTrue(KillingMoveService.knowsAnyCore(player, moonglow));
        assertFalse(KillingMoveService.knowsAnyCore(player, bloodMoon), "Blood Moon Gu counted as a core");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theBookTooltipListsCoreSupportDamageAndEssence(GameTestHelper helper) {
        List<Component> tooltip = new ArrayList<>();

        ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.get().appendHoverText(
                new ItemStack(ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.get()), Item.TooltipContext.EMPTY, tooltip,
                TooltipFlag.NORMAL);

        List<TranslatableContents> lines = tooltip.stream().map(line -> (TranslatableContents) line.getContents()).toList();
        assertEquals(List.of("guzhenren.killing_move.core", "guzhenren.killing_move.support",
                "guzhenren.killing_move.damage", "guzhenren.killing_move.essence"),
                lines.stream().map(TranslatableContents::getKey).toList());
        TranslatableContents support = (TranslatableContents) ((Component) lines.get(1).getArgs()[0]).getContents();
        assertEquals(ModItems.LITTLE_LIGHT_GU_1.get().getDescriptionId(), support.getKey());
        assertEquals(Integer.valueOf(2), lines.get(2).getArgs()[0]);
        helper.succeed();
    }
    //endregion

    //region the plain use and learning [普通催动与学会]
    @GameTest(template = "empty9x9x9")
    public static void aPlainUseFiresOneBladeAndLeavesTheSupportUnbilled(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonlight));
        assertEquals(0, used(light));
        assertTrue(player.getCooldowns().isOnCooldown(moonlight.getItem()), "the plain use took no cooldown");
        helper.succeedWhen(() -> assertEquals(100.0D - 6.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void readingTheBookLearnsTheMoveAndUsesItUp(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        assertFalse(KillingMoveService.knows(player, KillingMove.LITTLE_LIGHT_AMPLIFY));

        ItemStack book = read(player);

        assertTrue(KillingMoveService.knows(player, KillingMove.LITTLE_LIGHT_AMPLIFY));
        assertTrue(book.isEmpty());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondReadRefusesAndKeepsTheBook(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        KillingMoveService.learn(player, KillingMove.LITTLE_LIGHT_AMPLIFY);

        ItemStack book = read(player);

        assertEquals(1, book.getCount());
        assertFalse(KillingMoveService.learn(player, KillingMove.LITTLE_LIGHT_AMPLIFY));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativeReadLearnsAndKeepsTheBook(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        player.getAbilities().instabuild = true;

        ItemStack book = read(player);

        assertTrue(KillingMoveService.knows(player, KillingMove.LITTLE_LIGHT_AMPLIFY));
        assertEquals(1, book.getCount());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnlearnedMoveIsNotListedAndOnlyThePlainUseLands(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        PlayerData.get(player).setKillingMoves(KillingMoveData.DEFAULT);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);

        assertTrue(KillingMoveService.listUsable(player, moonlightGu()).isEmpty(), "an unlearned move was listed");
        pick(player, MOVE);
        assertEquals(0, blades(helper));
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(light));
        assertNull(KillingMoveService.getActive(player));

        tap(player);
        assertEquals(1, blades(helper));
        assertEquals(0, used(light));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void onlyADeathWithoutKeepInventoryForgetsTheMove(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        KillingMoveService.learn(player, KillingMove.LITTLE_LIGHT_AMPLIFY);

        ServerPlayer kept = GameTestPlayers.respawn(helper, player, true, true);
        assertTrue(KillingMoveService.knows(kept, KillingMove.LITTLE_LIGHT_AMPLIFY));

        ServerPlayer wiped = GameTestPlayers.respawn(helper, kept, true, false);
        assertFalse(KillingMoveService.knows(wiped, KillingMove.LITTLE_LIGHT_AMPLIFY));
        assertEquals(KillingMoveData.NONE, PlayerData.get(wiped).getKillingMoves().active());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aDeathSwitchesTheMoveOffButKeepsItLearned(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        PlayerData.get(player).setKillingMoves(KillingMoveData.DEFAULT.withLearned(MOVE).withActive(MOVE));
        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY));
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()), "the move was not reading before");

        ServerPlayer reborn = GameTestPlayers.respawn(helper, player, true, true);

        assertTrue(KillingMoveService.knows(reborn, KillingMove.LITTLE_LIGHT_AMPLIFY));
        assertNull(KillingMoveService.getActive(reborn));
        assertEquals(KillingMoveData.NONE, PlayerData.get(reborn).getKillingMoves().active());
        hold(reborn, ModItems.MOONLIGHT_GU_1.get(), 12);
        assertEquals(1, KillingMoveService.getValueFactor(reborn, moonlightGu()),
                "a core Gu in the main hand still read the switched off move");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRelogSwitchesTheMoveOffButKeepsItLearned(GameTestHelper helper) {
        ServerPlayer player = reader(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        PlayerData.get(player).setKillingMoves(KillingMoveData.DEFAULT.withLearned(MOVE).withActive(MOVE));
        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()));

        ServerPlayer back = GameTestPlayers.relog(helper, player);

        assertTrue(KillingMoveService.knows(back, KillingMove.LITTLE_LIGHT_AMPLIFY), "the relog forgot the move");
        assertNull(KillingMoveService.getActive(back));
        assertEquals(1, KillingMoveService.getValueFactor(back, moonlightGu()));
        assertEquals(1, KillingMoveService.getEssenceFactor(back, moonlightGu()));
        helper.succeed();
    }
    //endregion

    //region switching on [开招]
    @GameTest(template = "empty9x9x9")
    public static void switchingOnTakesOneSatietyUseFromTheSupportAndNoEssence(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);
        assertEquals(10L, GuCast.getEssenceCost(player, moonlightGu()));
        assertEquals(6.0D, GuCast.scaleValue(player, moonlightGu(), 6.0F), 0.0D);

        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the pick did not switch on");
        assertEquals(KillingMove.LITTLE_LIGHT_AMPLIFY, KillingMoveService.getActive(player));
        assertEquals(0, blades(helper));
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the start took essence");
        assertEquals(1, used(light));
        assertEquals(0, used(moonlight));
        assertEquals(20L, GuCast.getEssenceCost(player, moonlightGu()));
        assertEquals(12.0D, GuCast.scaleValue(player, moonlightGu(), 6.0F), 0.0D);
        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()));
        assertEquals(2, KillingMoveService.getEssenceFactor(player, moonlightGu()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void onlyTheCoreGuReadTheFactorsAndOutsideTheMoveTheyAreOne(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);
        MortalGuItem bloodMoon = (MortalGuItem) ModItems.BLOOD_MOON_GU_3.get();
        MortalGuItem little = (MortalGuItem) ModItems.LITTLE_LIGHT_GU_1.get();
        MortalGuItem moonglow = (MortalGuItem) ModItems.MOONGLOW_GU_2.get();

        assertEquals(1, KillingMoveService.getValueFactor(player, moonlightGu()));
        assertEquals(1, KillingMoveService.getEssenceFactor(player, moonlightGu()));
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(light));

        pick(player, MOVE);

        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()));
        assertEquals(20L, GuCast.getEssenceCost(player, moonlightGu()));
        assertEquals(1, KillingMoveService.getValueFactor(player, moonglow), "a core Gu out of the main hand read it");
        hold(player, ModItems.MOONGLOW_GU_2.get(), 12);
        assertEquals(2, KillingMoveService.getValueFactor(player, moonglow));
        assertEquals(160L, GuCast.getEssenceCost(player, moonglow));

        hold(player, ModItems.BLOOD_MOON_GU_3.get(), 48);
        assertEquals(1, KillingMoveService.getValueFactor(player, bloodMoon), "a non-core Gu in the main hand read it");
        assertEquals(1, KillingMoveService.getEssenceFactor(player, bloodMoon));
        assertEquals(BLOOD_MOON_ESSENCE, GuCast.getEssenceCost(player, bloodMoon));
        assertEquals(54.0D, GuCast.scaleValue(player, bloodMoon, 54.0F), 0.0D);

        hold(player, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        assertEquals(1, KillingMoveService.getValueFactor(player, little), "the support in the main hand read it");
        assertEquals(1, KillingMoveService.getEssenceFactor(player, little));
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()), "the core Gu stopped reading it");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCoreGuInTheOffhandReadsNoFactor(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        assertEquals(2, KillingMoveService.getValueFactor(player, moonlightGu()), "the move is not reading in the main hand");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, moonlight);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the move switched off");
        assertEquals(1, KillingMoveService.getValueFactor(player, moonlightGu()), "an off-hand core Gu read the move");
        assertEquals(1, KillingMoveService.getEssenceFactor(player, moonlightGu()));
        assertEquals(MOONLIGHT_ESSENCE, GuCast.getEssenceCost(player, moonlightGu()));
        assertEquals(6.0D, GuCast.scaleValue(player, moonlightGu(), 6.0F), 0.0D);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondPickSwitchesTheMoveOffForFree(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        long essence = ApertureEssenceService.getSpendable(player);

        pick(player, MOVE);
        pick(player, MOVE);

        assertNull(KillingMoveService.getActive(player));
        assertEquals(1, used(light), "switching off changed the support's satiety");
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(1, KillingMoveService.getValueFactor(player, moonlightGu()));
        tap(player);
        assertEquals(1, blades(helper));
        assertEquals(essence - MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player), "a plain tap billed more");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWrongMoveOrNoUsableSupportSwitchesNothingOn(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        player.getInventory().setItem(3, new ItemStack(ModItems.LITTLE_LIGHT_GU_1.get()));
        inSlot(player, 5, ModItems.MOONGLOW_GU_2.get(), 24);
        long essence = ApertureEssenceService.getSpendable(player);

        assertTrue(KillingMoveService.listUsable(player, moonlightGu()).isEmpty(), "a move with only a wild support was listed");
        for (String wrong : new String[] {MOVE, OLD_MOVE, "mortal_killing_move_unknown", "moonlight_gu_1"}) {
            pick(player, wrong);
        }
        assertNull(KillingMoveService.getActive(player));
        ItemStack light = inSlot(player, 20, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        player.getCooldowns().addCooldown(light.getItem(), 20);
        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY),
                "a refined support on the vanilla cooldown kept the move from switching on");
        assertEquals(0, blades(helper));
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(moonlight));
        assertEquals(1, used(light));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSupportInTheMainInventoryBacksTheMove(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, 20, ModItems.LITTLE_LIGHT_GU_1.get(), 12);

        assertEquals(List.of(KillingMove.LITTLE_LIGHT_AMPLIFY), KillingMoveService.listUsable(player, moonlightGu()));
        pick(player, MOVE);
        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(1, used(light));
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void aSupportInTheOffhandBacksTheMove(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = refined(ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        player.setItemInHand(InteractionHand.OFF_HAND, light);

        assertEquals(List.of(KillingMove.LITTLE_LIGHT_AMPLIFY), KillingMoveService.listUsable(player, moonlightGu()));
        pick(player, MOVE);
        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(1, used(light));
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void aStoredSupportBacksTheMoveAndIsWrittenBack(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ApertureStorageService.set(player, ApertureData.PRIMARY,
                List.of(new ItemStack(Items.STICK), refined(ModItems.LITTLE_LIGHT_GU_1.get(), 12)));
        long essence = ApertureEssenceService.getSpendable(player);

        assertTrue(KillingMoveService.listUsable(player, moonlightGu()).isEmpty(),
                "a stored support was listed before the server marked it");
        KillingMoveService.refreshStoreBacked(player);
        assertEquals(List.of(KillingMove.LITTLE_LIGHT_AMPLIFY), KillingMoveService.listUsable(player, moonlightGu()));
        pick(player, MOVE);
        assertEquals(1, used(ApertureStorageService.getItems(player, ApertureData.PRIMARY).get(1)),
                "the start's satiety use was not written back to the store");
        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - 2 * MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(ApertureStorageService.getItems(player, ApertureData.PRIMARY).get(1)));
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }
    //endregion

    //region casting under the move [开招催动]
    @GameTest(template = "empty9x9x9")
    public static void aMoonlightCastUnderTheMoveDoublesTheBladeAndTheEssence(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - 2 * MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonlight));
        assertEquals(1, used(light), "a cast billed the support again");
        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "a cast switched the move off");
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void aMoonglowCastUnderTheMoveDoublesTheBladeAndTheEssence(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        ItemStack moonglow = hold(player, ModItems.MOONGLOW_GU_2.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - 2 * MOONGLOW_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonglow));
        assertEquals(1, used(light));
        helper.succeedWhen(() -> assertEquals(100.0D - 36.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifyBoostMultipliesWithTheMoveSoFiveTimesTwoIsTen(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        IronGolem golem = target(helper);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_5.get(),
                ModItems.MOONLIGHT_GU_1.get());
        inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        AmplifyBoost boost = assertNotNull(AmplifyBoosts.find(player, moonlightGu()), () -> "no boost on Moonlight Gu");
        assertEquals(30, boost.usesLeft());
        assertEquals(30.0D, GuCast.scaleValue(player, moonlightGu(), 6.0F), 0.0D);
        pick(player, MOVE);
        assertEquals(60.0D, GuCast.scaleValue(player, moonlightGu(), 6.0F), 0.0D);
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - 2 * MOONLIGHT_ESSENCE, ApertureEssenceService.getSpendable(player),
                "the boost changed the essence price");
        assertEquals(1, used(moonlight));
        assertEquals(29, assertNotNull(AmplifyBoosts.find(player, moonlightGu()),
                () -> "the cast ended the boost").usesLeft());
        helper.succeedWhen(() -> assertEquals(100.0D - 60.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void anActiveMoveLeavesABloodMoonTapPlainAndBillsNoSupport(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        hold(player, ModItems.BLOOD_MOON_GU_3.get(), 48);
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(essence - BLOOD_MOON_ESSENCE, ApertureEssenceService.getSpendable(player),
                "a Blood Moon tap was billed by the move");
        assertEquals(1, used(light));
        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the move switched off");
        helper.succeed();
    }
    //endregion

    //region refusals and creative [拒绝与创造]
    @GameTest(template = "empty9x9x9")
    public static void tooLittleEssenceForTheDoublePriceRefusesAndBillsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player) - 19L);

        tap(player);

        assertEquals(0, blades(helper), "a refused cast shot a blade");
        assertEquals(19L, ApertureEssenceService.getSpendable(player), "a refused cast took essence");
        assertEquals(0, used(moonlight));
        assertEquals(1, used(light));
        assertFalse(player.getCooldowns().isOnCooldown(moonlight.getItem()), "a refused cast took a cooldown");
        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "a refused cast switched off");

        ApertureEssenceService.add(player, 1L);
        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(moonlight));
        assertEquals(1, used(light));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSurvivalCastOnAnEmptyPoolRefusesAndBillsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        tap(player);

        assertEquals(0, blades(helper));
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(moonlight));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativeCastNeedsNoEssenceAndTakesNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        IronGolem golem = target(helper);
        ItemStack moonlight = hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        pick(player, MOVE);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        tap(player);

        assertEquals(1, blades(helper));
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "a creative cast took essence");
        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the cast switched off");

        clearCooldown(player, moonlight);
        ApertureEssenceService.add(player, 5L);
        tap(player);

        assertEquals(2, blades(helper));
        assertEquals(5L, ApertureEssenceService.getSpendable(player), "a cast short of the cost took the pool");
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void aWildMainLandsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MOONLIGHT_GU_1.get()));
        long essence = ApertureEssenceService.getSpendable(player);

        tap(player);
        pick(player, MOVE);

        assertEquals(0, blades(helper));
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertNull(KillingMoveService.getActive(player));
        assertNull(MoonBladeDrive.asBladeGu(player.getMainHandItem()), "a wild Moonlight Gu was taken");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBloodMoonGuFiresItsPlainBladeButOffersNoMove(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 12);
        ItemStack bloodMoon = hold(player, ModItems.BLOOD_MOON_GU_3.get(), 48);

        assertNotNull(MoonBladeDrive.asBladeGu(bloodMoon), () -> "a refined Blood Moon Gu is not a blade Gu");
        assertTrue(KillingMoveService.listUsable(player, (MortalGuItem) bloodMoon.getItem()).isEmpty(),
                "a Blood Moon Gu listed a killing move");
        pick(player, MOVE);
        assertEquals(0, blades(helper));
        assertEquals(0, used(bloodMoon));
        assertNull(KillingMoveService.getActive(player));

        tap(player);
        assertEquals(1, blades(helper));
        assertEquals(0, used(light));
        helper.succeed();
    }
    //endregion

    //region the support's satiety [辅助蛊虫的饱食]
    @GameTest(template = "empty9x9x9")
    public static void aSupportOnItsLastOverdraftStartsTheMoveThenStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = awakened(helper, inbox);
        IronGolem golem = target(helper);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = spent(inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 0));

        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the last overdraft was refused");
        assertTrue(light.isEmpty(), "the support lived through its last overdraft");
        assertTrue(starved(inbox), "no starvation message");

        tap(player);

        assertEquals(1, blades(helper));
        helper.succeedWhen(() -> assertEquals(100.0D - 12.0D, golem.getHealth()));
    }

    @GameTest(template = "empty9x9x9")
    public static void aSupportEatsFromTheBagWhenItsOverdraftRunsLow(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = setSatiety(inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 0), 0, 0, 2);
        ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST, 2);
        player.getInventory().setItem(BAG_SLOT, dust);

        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "a fed support refused");
        assertEquals(1, dust.getCount(), "the support did not eat exactly one dust");
        assertEquals(0, owed(light), "the meal did not refill the overdraft");
        assertFalse(light.isEmpty(), "a fed support starved");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aStartFromAFullOverdraftWarnsOnce(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = awakened(helper, inbox);
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 0);

        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "the start was refused");
        assertEquals(1, owed(light), "the start did not overdraw");
        assertEquals(1, messages(inbox, HUNGRY_KEY).size(), "no hungry warning");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativeStartTakesASpentSupportWithoutKillingIt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        hold(player, ModItems.MOONLIGHT_GU_1.get(), 12);
        ItemStack light = spent(inSlot(player, SUPPORT_SLOT, ModItems.LITTLE_LIGHT_GU_1.get(), 0));

        pick(player, MOVE);

        assertTrue(KillingMoveService.isActive(player, KillingMove.LITTLE_LIGHT_AMPLIFY), "creative was refused");
        assertFalse(light.isEmpty(), "a creative start killed the support");
        assertEquals(3, owed(light));
        helper.succeed();
    }
    //endregion

    private static ServerPlayer awakened(GameTestHelper helper, @Nullable List<Component> inbox) {
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-killing-move-gametest").inbox(inbox).onGround(), Rank.FIVE);
        KillingMoveService.learn(player, KillingMove.LITTLE_LIGHT_AMPLIFY);
        return player;
    }

    private static ServerPlayer reader(GameTestHelper helper) {
        return GameTestPlayers.survival(helper, "gzr-killing-move-gametest").onGround();
    }

    private static ItemStack read(ServerPlayer player) {
        ItemStack book = new ItemStack(ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        return book;
    }

    private static MortalGuItem moonlightGu() { return (MortalGuItem) ModItems.MOONLIGHT_GU_1.get(); }

    /** 轮盘选招：客户端把杀招 ID 发给服务端，主手核心蛊虫据此开或关。 */
    private static void pick(ServerPlayer player, String move) {
        ClientIntents.killingMove(player, move, MoonBladeDrive.NO_TARGET);
    }

    /** 右键轻点：主手月刃蛊照常催动一次。 */
    private static void tap(ServerPlayer player) {
        ClientIntents.killingMove(player, MoonBladeDrive.PLAIN, MoonBladeDrive.NO_TARGET);
    }

    private static IronGolem target(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET);
    }

    private static int blades(GameTestHelper helper) {
        return helper.getEntities(ModEntityTypes.MOON_BLADE.get(), BLADE_POS, 3.0D).size();
    }
}
