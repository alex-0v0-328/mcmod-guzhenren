package net.alex.guzhenren.registry.item;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.effect.timed.BruteForceLonghornBeetleGuEffect;
import net.alex.guzhenren.effect.timed.FlowerBoarGuEffect;
import net.alex.guzhenren.effect.timed.VitalityLeafGuEffect;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BigStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.rewind.ChunkKind;
import net.alex.guzhenren.gameplay.secretrealm.SoulsunderMountain;
import net.alex.guzhenren.item.AdvancementIconItem;
import net.alex.guzhenren.item.Booklet;
import net.alex.guzhenren.item.BookletItem;
import net.alex.guzhenren.item.Chronicle;
import net.alex.guzhenren.item.armor.ClothingItem;
import net.alex.guzhenren.item.armor.Outfit;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.form.amplify.AmplifyForm;
import net.alex.guzhenren.item.gu.form.attack.MoonBlade;
import net.alex.guzhenren.item.gu.form.carving.BeastStrengthCarving;
import net.alex.guzhenren.item.gu.form.carving.BoneEnhancement;
import net.alex.guzhenren.item.gu.form.carving.HumanStrengthCarving;
import net.alex.guzhenren.item.gu.form.carving.SkinEnhancement;
import net.alex.guzhenren.item.gu.form.carving.Tempering;
import net.alex.guzhenren.item.gu.form.carving.TendonEnhancement;
import net.alex.guzhenren.item.gu.form.defense.Shield;
import net.alex.guzhenren.item.gu.form.defense.SkinHardening;
import net.alex.guzhenren.item.gu.form.effect.ChargedPunch;
import net.alex.guzhenren.item.gu.form.effect.CritBoost;
import net.alex.guzhenren.item.gu.form.effect.EssenceRefine;
import net.alex.guzhenren.item.gu.form.effect.HardshipStrengthForm;
import net.alex.guzhenren.item.gu.form.effect.Light;
import net.alex.guzhenren.item.gu.form.effect.RangedPunch;
import net.alex.guzhenren.item.gu.form.effect.TemporaryBeastStrength;
import net.alex.guzhenren.item.gu.form.effect.TemporaryStrength;
import net.alex.guzhenren.item.gu.form.effect.TemporaryZombie;
import net.alex.guzhenren.item.gu.form.effect.ThoughtGeneration;
import net.alex.guzhenren.item.gu.form.effect.TimeAcceleration;
import net.alex.guzhenren.item.gu.form.movement.Crash;
import net.alex.guzhenren.item.gu.form.resource.LeafYield;
import net.alex.guzhenren.item.gu.form.resource.LotusYield;
import net.alex.guzhenren.item.gu.form.resource.Storage;
import net.alex.guzhenren.item.gu.form.restore.Heal;
import net.alex.guzhenren.item.gu.form.restore.SelfReliance;
import net.alex.guzhenren.item.gu.form.restore.TerrainRestore;
import net.alex.guzhenren.item.gu.form.restore.TimeRewind;
import net.alex.guzhenren.item.gu.form.special.Guts;
import net.alex.guzhenren.item.gu.form.special.Hope;
import net.alex.guzhenren.item.gu.form.special.Lifespan;
import net.alex.guzhenren.item.gu.form.special.Relics;
import net.alex.guzhenren.item.gu.form.special.SecondAperture;
import net.alex.guzhenren.item.gu.form.special.StoneAperture;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tag.MortalRank;
import net.alex.guzhenren.item.material.GuMaterialItem;
import net.alex.guzhenren.item.material.LiquorItem;
import net.alex.guzhenren.item.material.PrimevalStoneItem;
import net.alex.guzhenren.item.material.RottenFrozenMudItem;
import net.alex.guzhenren.refinement.GuRecipeItem;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.builder.ItemModel;
import net.alex.guzhenren.registry.builder.ItemRegistrar;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.fluid.ModFluids;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * 本模组全部物品的 {@code DeferredRegister} 注册表，也是全仓每只蛊行声明（{@link GuRow}）的唯一来源。
 * <ul>
 *   <li>每只蛊一条
 *       {@code new MortalGuItem(GuRow.of(转数, 流派).type(形态).use(…).raise(…).food(…).target(…).amplify(…))}（吃永久
 *       道痕时长加成的再接 {@code .bonusDuration()}），对应设
 *       计表一行；真元（炼化、单次、一轮）与饱食度由 {@code GuRaise} 推，冷却由形态的 {@code GuType} 推，不在这里另写。
 *       形态的本蛊参数（伤害、时长、点数、容量、档位）经形态构造传入，数值常量写在本类（故本类有意超过 300 行）。</li>
 *   <li>每件物品经 {@link ItemRegistrar} 链依次绑定工厂、简体中文名称、模型、标签与可选创造栏，注册顺序即创造栏展示顺
 *       序；{@code GuRows} 反查也按此顺序（同形态取第一只）。</li>
 *   <li>⚠ 蛊虫区段必须严格按 {@link GuPath} 顺序组织（一道一区、道内按分支或蛊族划分），蛊材、书册与图标收尾；物品 ID
 *       须与 Java 常量名及贴图文件名一致，蛊虫默认带转数后缀（{@code _1} 至 {@code _5}，唯寿蛊[Lifespan Gu]、希望蛊
 *       [Hope Gu]、舍利蛊[Relics Gu]不带后缀），蛊材用裸 ID 以跨转通用。</li>
 *   <li>⚠ 行声明在构造时校验（{@code GuRow.validate}），与设计表不搭即点名抛异常阻止启动；九叶生机草的形态引用
 *       {@link #VITALITY_LEAF_GU_1}，后者须声明在前。</li>
 *   <li>{@link #SPIRIT_SPRING} 为元泉[Spirit Spring]的 {@code BlockItem}，与方块共用翻译键并平铺流体静止贴图；
 *       {@link #INTIMATE_GRASS_SEEDS} 与 {@link #BLUE_DEGREE_GRASS_SEEDS} 为 {@link ItemNameBlockItem}，名字归物品，作
 *       物方块另有独立键。</li>
 * </ul>
 */

public final class ModItems {

    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Guzhenren.MOD_ID);
    private static final ItemRegistrar REGISTRAR = ItemRegistrar.of(ITEMS);
    private static final long PRIMEVAL_STONE_ESSENCE = 100L;
    private static final float MOONLIGHT_DAMAGE = 6.0F;
    private static final float HEAVENLY_MUGWORT_POINTS = 360.0F;
    private static final int LADDER_SECONDS_PER_STEP = 15;
    private static final int LADDER_DOUBLE = 2;
    private static final int LADDER_AUTO_DIVISOR = 3;
    private static final int LITTLE_LIGHT_TICKS = 120 * Ticks.SECOND;
    private static final int VITALITY_LEAF_TICKS = 32 * Ticks.SECOND;
    private static final int THOUGHT_TICKS = 10 * Ticks.SECOND;

    //region Ladder durations [阶梯时长]
    private static int getLadderTicks(Rank rank) {
        return LADDER_SECONDS_PER_STEP * (MortalRank.getNumber(rank) + 1) * Ticks.SECOND;
    }

    private static int getDoubledLadderTicks(Rank rank) { return LADDER_DOUBLE * getLadderTicks(rank); }

    private static int getAutoLadderTicks(Rank rank) { return getLadderTicks(rank) / LADDER_AUTO_DIVISOR; }
    //endregion

    //region Heaven Path [天道]
    public static final DeferredItem<Item> LIFESPAN_GU = REGISTRAR.item("lifespan_gu",
            () -> createLifespanGu(1, 9))
            .lang("寿蛊").register();
    public static final DeferredItem<Item> TENS_LIFESPAN_GU = REGISTRAR.item("tens_lifespan_gu",
            () -> createLifespanGu(10, 19))
            .lang("十年寿蛊").register();
    public static final DeferredItem<Item> HUNDREDS_LIFESPAN_GU = REGISTRAR.item("hundreds_lifespan_gu",
            () -> createLifespanGu(100, 199))
            .lang("百年寿蛊").register();
    public static final DeferredItem<Item> THOUSANDS_LIFESPAN_GU = REGISTRAR.item("thousands_lifespan_gu",
            () -> createLifespanGu(1000, 1999))
            .lang("千年寿蛊").register();
    public static final DeferredItem<Item> COPPER_RELICS_GU = REGISTRAR.item("copper_relics_gu",
            () -> createRelicsGu(Rank.ONE))
            .lang("青铜舍利蛊").register();
    public static final DeferredItem<Item> STEEL_RELICS_GU = REGISTRAR.item("steel_relics_gu",
            () -> createRelicsGu(Rank.TWO))
            .lang("赤铁舍利蛊").register();
    public static final DeferredItem<Item> SILVER_RELICS_GU = REGISTRAR.item("silver_relics_gu",
            () -> createRelicsGu(Rank.THREE))
            .lang("白银舍利蛊").register();
    public static final DeferredItem<Item> GOLD_RELICS_GU = REGISTRAR.item("gold_relics_gu",
            () -> createRelicsGu(Rank.FOUR))
            .lang("黄金舍利蛊").register();
    public static final DeferredItem<Item> CRYSTAL_RELICS_GU = REGISTRAR.item("crystal_relics_gu",
            () -> createRelicsGu(Rank.FIVE))
            .lang("紫晶舍利蛊").register();

    private static MortalGuItem createLifespanGu(int minYears, int maxYears) {
        return new MortalGuItem(GuRow.of(Rank.ONE, GuPath.HEAVEN)
                .type(new Lifespan(minYears, maxYears))
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_BODY));
    }

    private static MortalGuItem createRelicsGu(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.HEAVEN)
                .type(new Relics())
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_APERTURE));
    }
    //endregion

    //region Rule Path [律道]
    public static final DeferredItem<Item> AMPLIFY_EFFECT_GU_2 = REGISTRAR.item("amplify_effect_gu_2",
            () -> createAmplifyEffectGu(Rank.TWO))
            .lang("二转功倍蛊").register();
    public static final DeferredItem<Item> AMPLIFY_EFFECT_GU_3 = REGISTRAR.item("amplify_effect_gu_3",
            () -> createAmplifyEffectGu(Rank.THREE))
            .lang("三转功倍蛊").register();
    public static final DeferredItem<Item> AMPLIFY_EFFECT_GU_4 = REGISTRAR.item("amplify_effect_gu_4",
            () -> createAmplifyEffectGu(Rank.FOUR))
            .lang("四转功倍蛊").register();
    public static final DeferredItem<Item> AMPLIFY_EFFECT_GU_5 = REGISTRAR.item("amplify_effect_gu_5",
            () -> createAmplifyEffectGu(Rank.FIVE))
            .lang("五转功倍蛊").register();

    private static MortalGuItem createAmplifyEffectGu(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.RULE)
                .type(new AmplifyForm())
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.AMPLIFY_EFFECT_FEED)
                .target(GuTarget.GU));
    }
    //endregion

    //region Space Path [空道]
    public static final DeferredItem<Item> PRIMEVAL_ELDER_GU_1 = REGISTRAR.item("primeval_elder_gu_1",
            () -> createPrimevalElderGu(Rank.ONE, 1_000L))
            .lang("一转元老蛊").register();
    public static final DeferredItem<Item> PRIMEVAL_ELDER_GU_2 = REGISTRAR.item("primeval_elder_gu_2",
            () -> createPrimevalElderGu(Rank.TWO, 10_000L))
            .lang("二转元老蛊").register();
    public static final DeferredItem<Item> PRIMEVAL_ELDER_GU_3 = REGISTRAR.item("primeval_elder_gu_3",
            () -> createPrimevalElderGu(Rank.THREE, 100_000L))
            .lang("三转元老蛊").register();
    public static final DeferredItem<Item> PRIMEVAL_ELDER_GU_4 = REGISTRAR.item("primeval_elder_gu_4",
            () -> createPrimevalElderGu(Rank.FOUR, 10_000_000L))
            .lang("四转元老蛊").register();
    public static final DeferredItem<Item> PRIMEVAL_ELDER_GU_5 = REGISTRAR.item("primeval_elder_gu_5",
            () -> createPrimevalElderGu(Rank.FIVE, 100_000_000L))
            .lang("五转元老蛊").register();

    private static MortalGuItem createPrimevalElderGu(Rank rank, long capacity) {
        return new MortalGuItem(GuRow.of(rank, GuPath.SPACE)
                .type(new Storage(capacity))
                .use(GuUse.ACTIVE).raise(GuRaise.NO_NEED));
    }
    //endregion

    //region Time Path [宙道]
    public static final DeferredItem<Item> SECOND_WATCH_GU_4 = REGISTRAR.item("second_watch_gu_4",
            () -> new MortalGuItem(GuRow.of(Rank.FOUR, GuPath.TIME)
                    .type(new TimeAcceleration(ModEffects.SECOND_WATCH_GU, 5 * Ticks.MINUTE))
                    .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION)))
            .lang("四转两更蛊").register();
    public static final DeferredItem<Item> THIRD_WATCH_GU_5 = REGISTRAR.item("third_watch_gu_5",
            () -> new MortalGuItem(GuRow.of(Rank.FIVE, GuPath.TIME)
                    .type(new TimeAcceleration(ModEffects.THIRD_WATCH_GU, 5 * Ticks.MINUTE))
                    .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION)))
            .lang("五转三更蛊").register();
    public static final DeferredItem<Item> MAN_AS_BEFORE_GU_5 = REGISTRAR.item("man_as_before_gu_5",
            () -> new MortalGuItem(GuRow.of(Rank.FIVE, GuPath.TIME)
                    .type(new TimeRewind())
                    .use(GuUse.ACTIVE).raise(GuRaise.NO_NEED_DAILY)
                    .target(GuTarget.SELF)))
            .lang("五转人如故").register();
    public static final DeferredItem<Item> MOUNTAIN_AS_BEFORE_GU_5 = REGISTRAR.item("mountain_as_before_gu_5",
            () -> new MortalGuItem(GuRow.of(Rank.FIVE, GuPath.TIME)
                    .type(new TerrainRestore(ChunkKind.LAND))
                    .use(GuUse.ACTIVE).raise(GuRaise.NO_NEED_DAILY)
                    .target(GuTarget.TERRAIN)))
            .lang("五转山如故").register();
    public static final DeferredItem<Item> RIVER_AS_BEFORE_GU_5 = REGISTRAR.item("river_as_before_gu_5",
            () -> new MortalGuItem(GuRow.of(Rank.FIVE, GuPath.TIME)
                    .type(new TerrainRestore(ChunkKind.WATER))
                    .use(GuUse.ACTIVE).raise(GuRaise.NO_NEED_DAILY)
                    .target(GuTarget.TERRAIN)))
            .lang("五转江如故").register();
    //endregion

    //region Human Path [人道]
    public static final DeferredItem<Item> HOPE_GU = REGISTRAR.item("hope_gu",
            () -> new MortalGuItem(GuRow.of(Rank.ONE, GuPath.HUMAN)
                    .type(new Hope())
                    .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                    .target(GuTarget.SELF_APERTURE)))
            .lang("希望蛊").register();
    public static final DeferredItem<Item> SECOND_APERTURE_GU_1 = REGISTRAR.item("second_aperture_gu_1",
            () -> createSecondApertureGu(Rank.ONE))
            .lang("一转第二空窍蛊").register();
    public static final DeferredItem<Item> SECOND_APERTURE_GU_2 = REGISTRAR.item("second_aperture_gu_2",
            () -> createSecondApertureGu(Rank.TWO))
            .lang("二转第二空窍蛊").register();
    public static final DeferredItem<Item> SECOND_APERTURE_GU_3 = REGISTRAR.item("second_aperture_gu_3",
            () -> createSecondApertureGu(Rank.THREE))
            .lang("三转第二空窍蛊").register();
    public static final DeferredItem<Item> SECOND_APERTURE_GU_4 = REGISTRAR.item("second_aperture_gu_4",
            () -> createSecondApertureGu(Rank.FOUR))
            .lang("四转第二空窍蛊").register();
    public static final DeferredItem<Item> SECOND_APERTURE_GU_5 = REGISTRAR.item("second_aperture_gu_5",
            () -> createSecondApertureGu(Rank.FIVE))
            .lang("五转第二空窍蛊").register();

    private static MortalGuItem createSecondApertureGu(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.HUMAN)
                .type(new SecondAperture())
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_APERTURE));
    }
    //endregion

    //region Metal Path [金道]
    public static final DeferredItem<Item> BRONZE_SKIN_GU_1 = REGISTRAR.item("bronze_skin_gu_1",
            () -> createTemperingGu(Rank.ONE, ModItemTags.BRONZE_SKIN_FEED,
                    new SkinEnhancement(Skin.BRONZE_SKIN_1)))
            .lang("一转铜皮蛊").register();
    public static final DeferredItem<Item> BRONZE_SKIN_GU_2 = REGISTRAR.item("bronze_skin_gu_2",
            () -> createTemperingGu(Rank.TWO, ModItemTags.BRONZE_SKIN_FEED,
                    new SkinEnhancement(Skin.BRONZE_SKIN_2)))
            .lang("二转铜皮蛊").register();
    public static final DeferredItem<Item> BRONZE_SKIN_GU_3 = REGISTRAR.item("bronze_skin_gu_3",
            () -> createTemperingGu(Rank.THREE, ModItemTags.BRONZE_SKIN_FEED,
                    new SkinEnhancement(Skin.BRONZE_SKIN_3)))
            .lang("三转铜皮蛊").register();
    public static final DeferredItem<Item> ANCIENT_BRONZE_SKIN_GU_4 = REGISTRAR.item("ancient_bronze_skin_gu_4",
            () -> createTemperingGu(Rank.FOUR, ModItemTags.BRONZE_SKIN_FEED,
                    new SkinEnhancement(Skin.BRONZE_SKIN_4)))
            .lang("四转古铜皮蛊").register();
    public static final DeferredItem<Item> IRON_SKIN_GU_1 = REGISTRAR.item("iron_skin_gu_1",
            () -> createTemperingGu(Rank.ONE, ModItemTags.IRON_SKIN_FEED,
                    new SkinEnhancement(Skin.IRON_SKIN_1)))
            .lang("一转铁皮蛊").register();
    public static final DeferredItem<Item> IRON_SKIN_GU_2 = REGISTRAR.item("iron_skin_gu_2",
            () -> createTemperingGu(Rank.TWO, ModItemTags.IRON_SKIN_FEED,
                    new SkinEnhancement(Skin.IRON_SKIN_2)))
            .lang("二转铁皮蛊").register();
    public static final DeferredItem<Item> IRON_SKIN_GU_3 = REGISTRAR.item("iron_skin_gu_3",
            () -> createTemperingGu(Rank.THREE, ModItemTags.IRON_SKIN_FEED,
                    new SkinEnhancement(Skin.IRON_SKIN_3)))
            .lang("三转铁皮蛊").register();
    public static final DeferredItem<Item> ESSENCE_IRON_SKIN_GU_4 = REGISTRAR.item("essence_iron_skin_gu_4",
            () -> createTemperingGu(Rank.FOUR, ModItemTags.IRON_SKIN_FEED,
                    new SkinEnhancement(Skin.IRON_SKIN_4)))
            .lang("四转精铁皮蛊").register();
    public static final DeferredItem<Item> STEEL_TENDON_GU_3 = REGISTRAR.item("steel_tendon_gu_3",
            () -> createTemperingGu(Rank.THREE, ModItemTags.STEEL_TENDON_FEED,
                    new TendonEnhancement(Tendon.STEEL_TENDON_3)))
            .lang("三转钢筋蛊").register();
    public static final DeferredItem<Item> STEEL_TENDON_GU_4 = REGISTRAR.item("steel_tendon_gu_4",
            () -> createTemperingGu(Rank.FOUR, ModItemTags.STEEL_TENDON_FEED,
                    new TendonEnhancement(Tendon.STEEL_TENDON_4)))
            .lang("四转钢筋蛊").register();
    public static final DeferredItem<Item> IRON_BONE_GU_3 = REGISTRAR.item("iron_bone_gu_3",
            () -> createTemperingGu(Rank.THREE, ModItemTags.IRON_BONE_FEED,
                    new BoneEnhancement(Bone.IRON_BONE_3)))
            .lang("三转铁骨蛊").register();
    public static final DeferredItem<Item> IRON_BONE_GU_4 = REGISTRAR.item("iron_bone_gu_4",
            () -> createTemperingGu(Rank.FOUR, ModItemTags.IRON_BONE_FEED,
                    new BoneEnhancement(Bone.IRON_BONE_4)))
            .lang("四转铁骨蛊").register();

    private static MortalGuItem createTemperingGu(Rank rank, TagKey<Item> feed, Tempering<?> tempering) {
        return new MortalGuItem(GuRow.of(rank, GuPath.METAL)
                .type(tempering)
                .use(GuUse.INFUSE).raise(GuRaise.BY_USAGE).food(feed)
                .target(GuTarget.SELF_BODY));
    }
    //endregion

    //region Wood Path [木道]
    public static final DeferredItem<Item> VITALITY_LEAF_GU_1 = REGISTRAR.item("vitality_leaf_gu_1",
            () -> new MortalGuItem(GuRow.of(Rank.ONE, GuPath.WOOD)
                    .type(new Heal(VITALITY_LEAF_TICKS, VitalityLeafGuEffect.HEAL_PER_PULSE))
                    .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION)))
            .lang("一转生机叶蛊").register();
    public static final DeferredItem<Item> HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3 = REGISTRAR.item(
            "heavenly_essence_treasure_lotus_gu_3",
            () -> createTreasureLotusGu(Rank.THREE, 1))
            .lang("三转天元宝莲").register();
    public static final DeferredItem<Item> HEAVENLY_ESSENCE_TREASURE_MONARCH_LOTUS_GU_4 = REGISTRAR.item(
            "heavenly_essence_treasure_monarch_lotus_gu_4",
            () -> createTreasureLotusGu(Rank.FOUR, 10))
            .lang("四转天元宝君莲").register();
    public static final DeferredItem<Item> HEAVENLY_ESSENCE_TREASURE_KING_LOTUS_GU_5 = REGISTRAR.item(
            "heavenly_essence_treasure_king_lotus_gu_5",
            () -> createTreasureLotusGu(Rank.FIVE, 100))
            .lang("五转天元宝王莲").register();
    public static final DeferredItem<Item> NINE_LEAF_VITALITY_GRASS_3 = REGISTRAR.item("nine_leaf_vitality_grass_3",
            () -> new MortalGuItem(GuRow.of(Rank.THREE, GuPath.WOOD)
                    .type(new LeafYield(3 * Ticks.MINUTE, VITALITY_LEAF_GU_1))
                    .use(GuUse.ACTIVE, GuUse.PASSIVE).raise(GuRaise.NO_NEED)))
            .lang("三转九叶生机草").model(ItemModel.LEAF_STAGES).register();

    private static MortalGuItem createTreasureLotusGu(Rank rank, int stonesPerSecond) {
        return new MortalGuItem(GuRow.of(rank, GuPath.WOOD)
                .type(new LotusYield(stonesPerSecond))
                .use(GuUse.PASSIVE).raise(GuRaise.NO_NEED));
    }
    //endregion

    //region Water Path [水道]
    public static final DeferredItem<Item> HEAVENLY_MUGWORT_GU_3 = REGISTRAR.item("heavenly_mugwort_gu_3",
            () -> new MortalGuItem(GuRow.of(Rank.THREE, GuPath.WATER)
                    .type(new Shield(ShieldType.HEAVENLY_MUGWORT, HEAVENLY_MUGWORT_POINTS,
                            getDoubledLadderTicks(Rank.THREE)))
                    .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.SMOOTH_STONE_FEED)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.SHIELD)))
            .lang("三转天蓬蛊").register();
    //endregion

    //region Earth Path [土道]
    public static final DeferredItem<Item> JADE_SKIN_GU_1 = REGISTRAR.item("jade_skin_gu_1",
            () -> createJadeSkinGu(Rank.ONE, ModItemTags.JADE_SKIN_FEED, Skin.JADE_SKIN))
            .lang("一转玉皮蛊").register();
    public static final DeferredItem<Item> WHITE_JADE_GU_2 = REGISTRAR.item("white_jade_gu_2",
            () -> createJadeSkinGu(Rank.TWO, ModItemTags.WHITE_JADE_FEED, Skin.WHITE_JADE_SKIN))
            .lang("二转白玉蛊").register();
    public static final DeferredItem<Item> STONE_APERTURE_GU_3 = REGISTRAR.item("stone_aperture_gu_3",
            () -> createStoneApertureGu(Rank.THREE))
            .lang("三转石窍蛊").register();
    public static final DeferredItem<Item> STONE_APERTURE_GU_4 = REGISTRAR.item("stone_aperture_gu_4",
            () -> createStoneApertureGu(Rank.FOUR))
            .lang("四转石窍蛊").register();
    public static final DeferredItem<Item> STONE_APERTURE_GU_5 = REGISTRAR.item("stone_aperture_gu_5",
            () -> createStoneApertureGu(Rank.FIVE))
            .lang("五转石窍蛊").register();

    private static MortalGuItem createJadeSkinGu(Rank rank, TagKey<Item> feed, Skin skin) {
        return new MortalGuItem(GuRow.of(rank, GuPath.EARTH)
                .type(new SkinHardening(skin, getDoubledLadderTicks(rank)))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(feed)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION));
    }

    private static MortalGuItem createStoneApertureGu(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.EARTH)
                .type(new StoneAperture(rank))
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_APERTURE));
    }
    //endregion

    //region Qi Path [气道]
    public static final DeferredItem<Item> STRENGTH_QI_GU_3 = REGISTRAR.item("strength_qi_gu_3",
            () -> new MortalGuItem(GuRow.of(Rank.THREE, GuPath.QI)
                    .type(new RangedPunch(getLadderTicks(Rank.THREE)))
                    .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.BEEF_FEED)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION)))
            .lang("三转力气蛊").register();
    //endregion

    //region Light Path [光道]
    public static final DeferredItem<Item> LITTLE_LIGHT_GU_1 = REGISTRAR.item("little_light_gu_1",
            () -> new MortalGuItem(GuRow.of(Rank.ONE, GuPath.LIGHT)
                    .type(new Light(LITTLE_LIGHT_TICKS))
                    .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.LITTLE_LIGHT_FEED)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION)))
            .lang("一转小光蛊").register();
    //endregion

    //region Moon Path [月道]
    public static final DeferredItem<Item> MOONLIGHT_GU_1 = REGISTRAR.item("moonlight_gu_1",
            () -> createMoonBladeGu(Rank.ONE, GuPath.MOON, ModItemTags.MOONLIGHT_FEED,
                    MoonBladeEntity.Variant.MOONLIGHT, MOONLIGHT_DAMAGE))
            .lang("一转月光蛊").register();
    public static final DeferredItem<Item> MOONGLOW_GU_2 = REGISTRAR.item("moonglow_gu_2",
            () -> createMoonBladeGu(Rank.TWO, GuPath.MOON, ModItemTags.MOONLIGHT_FEED,
                    MoonBladeEntity.Variant.MOONGLOW, 3 * MOONLIGHT_DAMAGE))
            .lang("二转月芒蛊").register();

    private static MortalGuItem createMoonBladeGu(Rank rank, GuPath path, TagKey<Item> feed,
                                                  MoonBladeEntity.Variant variant, float damage) {
        return new MortalGuItem(GuRow.of(rank, path)
                .type(new MoonBlade(variant, damage))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_HIGH).food(feed)
                .target(GuTarget.SINGLE).amplify(GuAmplify.ATTACK));
    }
    //endregion

    //region Strength Path [力道]
    //region Beast Strength Phantom Branch [兽力虚影流]
    public static final DeferredItem<Item> WHITE_BOAR_GU_1 = REGISTRAR.item("white_boar_gu_1",
            () -> createBeastStrengthGu(Rank.ONE, ModItemTags.BOAR_FEED, BeastStrength.WHITE_BOAR))
            .lang("一转白豕蛊").register();
    public static final DeferredItem<Item> BLACK_BOAR_GU_1 = REGISTRAR.item("black_boar_gu_1",
            () -> createBeastStrengthGu(Rank.ONE, ModItemTags.BOAR_FEED, BeastStrength.BLACK_BOAR))
            .lang("一转黑豕蛊").register();
    public static final DeferredItem<Item> BEAR_STRENGTH_GU_1 = REGISTRAR.item("bear_strength_gu_1",
            () -> createBeastStrengthGu(Rank.ONE, ModItemTags.BEAR_FEED, BeastStrength.BEAR))
            .lang("一转熊力蛊").register();
    public static final DeferredItem<Item> TIGER_STRENGTH_GU_2 = REGISTRAR.item("tiger_strength_gu_2",
            () -> createBeastStrengthGu(Rank.TWO, ModItemTags.TIGER_FEED, BeastStrength.TIGER))
            .lang("二转虎力蛊").register();
    public static final DeferredItem<Item> STONE_TURTLE_STRENGTH_GU_3 = REGISTRAR.item("stone_turtle_strength_gu_3",
            () -> createBeastStrengthGu(Rank.THREE, ModItemTags.TURTLE_FEED, BeastStrength.STONE_TURTLE))
            .lang("三转石龟负力蛊").register();
    public static final DeferredItem<Item> GALLOPING_HORSE_STRENGTH_GU_3 = REGISTRAR.item(
            "galloping_horse_strength_gu_3",
            () -> createBeastStrengthGu(Rank.THREE, ModItemTags.HORSE_FEED, BeastStrength.GALLOPING_HORSE))
            .lang("三转驰马骏力蛊").register();
    public static final DeferredItem<Item> GREEN_BULL_LABOR_GU_3 = REGISTRAR.item("green_bull_labor_gu_3",
            () -> createBeastStrengthGu(Rank.THREE, ModItemTags.OX_FEED, BeastStrength.GREEN_BULL))
            .lang("三转青牛劳力蛊").register();
    public static final DeferredItem<Item> BROWN_BEAR_INNATE_STRENGTH_GU_3 = REGISTRAR.item(
            "brown_bear_innate_strength_gu_3",
            () -> createBeastStrengthGu(Rank.THREE, ModItemTags.BEAR_FEED, BeastStrength.BROWN_BEAR))
            .lang("三转棕熊本力蛊").register();
    public static final DeferredItem<Item> FLOWER_BOAR_GU_1 = REGISTRAR.item("flower_boar_gu_1",
            () -> createBeastBuffGu(ModItemTags.BOAR_FEED, ModEffects.FLOWER_BOAR_GU, FlowerBoarGuEffect.POINTS))
            .lang("一转花豕蛊").register();
    public static final DeferredItem<Item> BRUTE_FORCE_LONGHORN_BEETLE_GU_1 = REGISTRAR.item(
            "brute_force_longhorn_beetle_gu_1",
            () -> createBeastBuffGu(ModItemTags.BEEF_FEED, ModEffects.BRUTE_FORCE_LONGHORN_BEETLE_GU,
                    BruteForceLonghornBeetleGuEffect.POINTS))
            .lang("一转蛮力天牛蛊").register();

    private static MortalGuItem createBeastStrengthGu(Rank rank, TagKey<Item> feed, BeastStrength beast) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new BeastStrengthCarving(beast))
                .use(GuUse.INFUSE).raise(GuRaise.BY_USAGE).food(feed)
                .target(GuTarget.SELF_BODY));
    }

    private static MortalGuItem createBeastBuffGu(TagKey<Item> feed, Holder<MobEffect> buff, int points) {
        return new MortalGuItem(GuRow.of(Rank.ONE, GuPath.STRENGTH)
                .type(new TemporaryBeastStrength(buff, points, getLadderTicks(Rank.ONE)))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(feed)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION).bonusDuration());
    }
    //endregion

    //region Human Jun Strength Branch [人力钧力流]
    public static final DeferredItem<Item> JIN_STRENGTH_GU_1 = REGISTRAR.item("jin_strength_gu_1",
            () -> createHumanStrengthGu(Rank.ONE, ModItemTags.IRON_FEED, HumanStrength.JIN))
            .lang("一转斤力蛊").register();
    public static final DeferredItem<Item> TENS_JIN_STRENGTH_GU_2 = REGISTRAR.item("tens_jin_strength_gu_2",
            () -> createHumanStrengthGu(Rank.TWO, ModItemTags.IRON_FEED, HumanStrength.TEN_JIN))
            .lang("二转十斤力蛊").register();
    public static final DeferredItem<Item> JUN_STRENGTH_GU_3 = REGISTRAR.item("jun_strength_gu_3",
            () -> createHumanStrengthGu(Rank.THREE, ModItemTags.IRON_FEED_SMELTED, HumanStrength.JUN))
            .lang("三转钧力蛊").register();
    public static final DeferredItem<Item> TENS_JUN_STRENGTH_GU_4 = REGISTRAR.item("tens_jun_strength_gu_4",
            () -> createHumanStrengthGu(Rank.FOUR, ModItemTags.IRON_FEED_SMELTED, HumanStrength.TEN_JUN))
            .lang("四转十钧力蛊").register();
    public static final DeferredItem<Item> HUNDREDS_JUN_STRENGTH_GU_5 = REGISTRAR.item("hundreds_jun_strength_gu_5",
            () -> createHumanStrengthGu(Rank.FIVE, ModItemTags.IRON_FEED_SMELTED, HumanStrength.HUNDRED_JUN))
            .lang("五转百钧之力蛊").register();

    private static MortalGuItem createHumanStrengthGu(Rank rank, TagKey<Item> feed, HumanStrength kind) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new HumanStrengthCarving(kind))
                .use(GuUse.INFUSE).raise(GuRaise.BY_USAGE).food(feed)
                .target(GuTarget.SELF_BODY));
    }
    //endregion

    //region Normal [基础力道]
    public static final DeferredItem<Item> HORIZONTAL_CRASH_GU_3 = REGISTRAR.item("horizontal_crash_gu_3",
            () -> createCrashGu(Rank.THREE, Crash.Axis.LEFT_RIGHT, 0))
            .lang("三转横冲蛊").register();
    public static final DeferredItem<Item> VERTICAL_CRASH_GU_3 = REGISTRAR.item("vertical_crash_gu_3",
            () -> createCrashGu(Rank.THREE, Crash.Axis.FORWARD_BACK, 0))
            .lang("三转直撞蛊").register();
    public static final DeferredItem<Item> CHARGING_CRASH_GU_4 = REGISTRAR.item("charging_crash_gu_4",
            () -> createCrashGu(Rank.FOUR, Crash.Axis.EVERY_WAY, 3))
            .lang("四转横冲直撞蛊").register();
    public static final DeferredItem<Item> CHARGING_CRASH_GU_5 = REGISTRAR.item("charging_crash_gu_5",
            () -> createCrashGu(Rank.FIVE, Crash.Axis.EVERY_WAY, 4))
            .lang("五转横冲直撞蛊").register();
    public static final DeferredItem<Item> SELF_RELIANCE_GU_2 = REGISTRAR.item("self_reliance_gu_2",
            () -> createSelfRelianceGu(Rank.TWO, 1, 0.03F))
            .lang("二转自力更生蛊").register();
    public static final DeferredItem<Item> SELF_RELIANCE_GU_3 = REGISTRAR.item("self_reliance_gu_3",
            () -> createSelfRelianceGu(Rank.THREE, 2, 0.04F))
            .lang("三转自力更生蛊").register();
    public static final DeferredItem<Item> SELF_RELIANCE_GU_4 = REGISTRAR.item("self_reliance_gu_4",
            () -> createSelfRelianceGu(Rank.FOUR, 3, 0.05F))
            .lang("四转自力更生蛊").register();
    public static final DeferredItem<Item> HARDSHIP_STRENGTH_GU_4 = REGISTRAR.item("hardship_strength_gu_4",
            () -> new MortalGuItem(GuRow.of(Rank.FOUR, GuPath.STRENGTH)
                    .type(new HardshipStrengthForm(getAutoLadderTicks(Rank.FOUR)))
                    .use(GuUse.PASSIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.POTATO_FEED)
                    .target(GuTarget.SELF_BODY).bonusDuration()))
            .lang("四转苦力蛊").register();
    public static final DeferredItem<Item> ALL_OUT_EFFORT_GU_3 = REGISTRAR.item("all_out_effort_gu_3",
            () -> createAllOutEffortGu(Rank.THREE))
            .lang("三转全力以赴蛊").register();
    public static final DeferredItem<Item> ALL_OUT_EFFORT_GU_4 = REGISTRAR.item("all_out_effort_gu_4",
            () -> createAllOutEffortGu(Rank.FOUR))
            .lang("四转全力以赴蛊").register();
    public static final DeferredItem<Item> ALL_OUT_EFFORT_GU_5 = REGISTRAR.item("all_out_effort_gu_5",
            () -> createAllOutEffortGu(Rank.FIVE))
            .lang("五转全力以赴蛊").register();
    public static final DeferredItem<Item> STORE_STRENGTH_GU_3 = REGISTRAR.item("store_strength_gu_3",
            () -> createChargedPunchGu(Rank.THREE, false))
            .lang("三转蓄力蛊").register();
    public static final DeferredItem<Item> HABITUAL_STRENGTH_GU_4 = REGISTRAR.item("habitual_strength_gu_4",
            () -> createChargedPunchGu(Rank.FOUR, true))
            .lang("四转惯力蛊").register();
    public static final DeferredItem<Item> BIG_STRENGTH_GU_2 = REGISTRAR.item("big_strength_gu_2",
            () -> new MortalGuItem(GuRow.of(Rank.TWO, GuPath.STRENGTH)
                    .type(new TemporaryStrength(BigStrength.POINTS, getLadderTicks(Rank.TWO)))
                    .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.IRON_FEED)
                    .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION).bonusDuration()))
            .lang("二转大力蛊").register();

    private static MortalGuItem createChargedPunchGu(Rank rank, boolean mobile) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new ChargedPunch(mobile, getLadderTicks(rank)))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.ALL_OUT_FEED)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION));
    }

    private static MortalGuItem createCrashGu(Rank rank, Crash.Axis axis, int amplifier) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new Crash(axis, amplifier, getLadderTicks(rank)))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.ANVIL_FEED)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION).bonusDuration());
    }

    private static MortalGuItem createSelfRelianceGu(Rank rank, int grade, float pulseHeal) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new SelfReliance(grade, pulseHeal, getAutoLadderTicks(rank)))
                .use(GuUse.PASSIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.COBBLESTONE_FEED)
                .target(GuTarget.SELF_BODY).bonusDuration());
    }

    private static MortalGuItem createAllOutEffortGu(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.STRENGTH)
                .type(new CritBoost(getLadderTicks(rank)))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.ALL_OUT_FEED)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION).bonusDuration());
    }
    //endregion
    //endregion

    //region Wisdom Path [智道]
    public static final DeferredItem<Item> CASUAL_GU_1 = REGISTRAR.item("casual_gu_1",
            () -> createThoughtGu(Rank.ONE, ThoughtGeneration.casual(THOUGHT_TICKS)))
            .lang("一转随意蛊").register();
    public static final DeferredItem<Item> CASUAL_GU_2 = REGISTRAR.item("casual_gu_2",
            () -> createThoughtGu(Rank.TWO, ThoughtGeneration.casual(THOUGHT_TICKS)))
            .lang("二转随意蛊").register();
    public static final DeferredItem<Item> MALICIOUS_THOUGHT_GU_2 = REGISTRAR.item("malicious_thought_gu_2",
            () -> createThoughtGu(Rank.TWO, ThoughtGeneration.malicious(64L, THOUGHT_TICKS)))
            .lang("二转恶念蛊").register();
    public static final DeferredItem<Item> MALICIOUS_THOUGHT_GU_3 = REGISTRAR.item("malicious_thought_gu_3",
            () -> createThoughtGu(Rank.THREE, ThoughtGeneration.malicious(640L, THOUGHT_TICKS)))
            .lang("三转恶念蛊").register();
    public static final DeferredItem<Item> MALICIOUS_THOUGHT_GU_4 = REGISTRAR.item("malicious_thought_gu_4",
            () -> createThoughtGu(Rank.FOUR, ThoughtGeneration.malicious(6_400L, THOUGHT_TICKS)))
            .lang("四转恶念蛊").register();
    public static final DeferredItem<Item> MALICIOUS_THOUGHT_GU_5 = REGISTRAR.item("malicious_thought_gu_5",
            () -> createThoughtGu(Rank.FIVE, ThoughtGeneration.malicious(64_000L, THOUGHT_TICKS)))
            .lang("五转恶念蛊").register();

    private static MortalGuItem createThoughtGu(Rank rank, ThoughtGeneration thought) {
        return new MortalGuItem(GuRow.of(rank, GuPath.WISDOM)
                .type(thought)
                .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_MIND).amplify(GuAmplify.DURATION));
    }
    //endregion

    //region Blood Path [血道]
    public static final DeferredItem<Item> BLOOD_MOON_GU_3 = REGISTRAR.item("blood_moon_gu_3",
            () -> createMoonBladeGu(Rank.THREE, GuPath.BLOOD, ModItemTags.BLOOD_MOON_FEED,
                    MoonBladeEntity.Variant.BLOOD, 9 * MOONLIGHT_DAMAGE))
            .lang("三转血月蛊").register();
    //endregion

    //region Soul Path [魂道]
    public static final DeferredItem<Item> GUTS_GU_1 = REGISTRAR.item("guts_gu_1",
            () -> new MortalGuItem(GuRow.of(Rank.ONE, GuPath.SOUL)
                    .type(new Guts(SoulsunderMountain.GUTS_GU_SOUL_BONUS))
                    .use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                    .target(GuTarget.SELF_SOUL)))
            .lang("一转胆识蛊").register();
    //endregion

    //region Food Path [食道]
    public static final DeferredItem<Item> LIQUOR_WORM_1 = REGISTRAR.item("liquor_worm_1",
            () -> createLiquorWorm(Rank.ONE))
            .lang("一转酒虫").register();
    public static final DeferredItem<Item> FOUR_FLAVORS_LIQUOR_WORM_2 = REGISTRAR.item("four_flavors_liquor_worm_2",
            () -> createLiquorWorm(Rank.TWO))
            .lang("二转四味酒虫").register();
    public static final DeferredItem<Item> SEVEN_FRAGRANCES_LIQUOR_WORM_3 = REGISTRAR.item(
            "seven_fragrances_liquor_worm_3",
            () -> createLiquorWorm(Rank.THREE))
            .lang("三转七香酒虫").register();
    public static final DeferredItem<Item> NINE_EYES_LIQUOR_WORM_4 = REGISTRAR.item("nine_eyes_liquor_worm_4",
            () -> createLiquorWorm(Rank.FOUR))
            .lang("四转九眼酒虫").register();

    private static MortalGuItem createLiquorWorm(Rank rank) {
        return new MortalGuItem(GuRow.of(rank, GuPath.FOOD)
                .type(new EssenceRefine(Ticks.DAY))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(ModItemTags.LIQUOR_FEED)
                .target(GuTarget.SELF_APERTURE));
    }
    //endregion

    //region Transformation Path [变化道]
    public static final DeferredItem<Item> ROAMING_ZOMBIE_GU_2 = REGISTRAR.item("roaming_zombie_gu_2",
            () -> createZombieGu(Rank.TWO, "roaming", 2 * Ticks.MINUTE))
            .lang("二转游僵蛊").register();
    public static final DeferredItem<Item> HAIRY_ZOMBIE_GU_3 = REGISTRAR.item("hairy_zombie_gu_3",
            () -> createZombieGu(Rank.THREE, "hairy", 4 * Ticks.MINUTE))
            .lang("三转毛僵蛊").register();
    public static final DeferredItem<Item> HOPPING_ZOMBIE_GU_4 = REGISTRAR.item("hopping_zombie_gu_4",
            () -> createZombieGu(Rank.FOUR, "hopping", 6 * Ticks.MINUTE))
            .lang("四转跳僵蛊").register();
    public static final DeferredItem<Item> HEAVENLY_DEMON_ZOMBIE_GU_5 = REGISTRAR.item("heavenly_demon_zombie_gu_5",
            () -> createFifthRankZombieGu("heavenly_demon"))
            .lang("五转天魔尸蛊").register();
    public static final DeferredItem<Item> NIGHTMARE_ZOMBIE_GU_5 = REGISTRAR.item("nightmare_zombie_gu_5",
            () -> createFifthRankZombieGu("nightmare"))
            .lang("五转梦魇尸蛊").register();
    public static final DeferredItem<Item> ASURA_ZOMBIE_GU_5 = REGISTRAR.item("asura_zombie_gu_5",
            () -> createFifthRankZombieGu("asura"))
            .lang("五转修罗尸蛊").register();
    public static final DeferredItem<Item> EARTH_CHIEF_ZOMBIE_GU_5 = REGISTRAR.item("earth_chief_zombie_gu_5",
            () -> createFifthRankZombieGu("earth_chief"))
            .lang("五转地魁尸蛊").register();
    public static final DeferredItem<Item> PLAGUE_ZOMBIE_GU_5 = REGISTRAR.item("plague_zombie_gu_5",
            () -> createFifthRankZombieGu("plague"))
            .lang("五转病瘟尸蛊").register();
    public static final DeferredItem<Item> BLOOD_WIGHT_GU_5 = REGISTRAR.item("blood_wight_gu_5",
            () -> createFifthRankZombieGu("blood_wight"))
            .lang("五转血鬼尸蛊").register();

    private static MortalGuItem createZombieGu(Rank rank, String strain, int zombieTicks) {
        return new MortalGuItem(GuRow.of(rank, GuPath.TRANSFORMATION)
                .type(new TemporaryZombie(strain, zombieTicks))
                .use(GuUse.ACTIVE).raise(GuRaise.DAILY_LOW).food(ModItemTags.ZOMBIE_FEED)
                .target(GuTarget.SELF_BODY));
    }

    private static MortalGuItem createFifthRankZombieGu(String strain) {
        return createZombieGu(Rank.FIVE, strain, 8 * Ticks.MINUTE);
    }
    //endregion

    //region Gu materials [蛊材]
    public static final DeferredItem<Item> PRIMEVAL_STONE = REGISTRAR.item("primeval_stone",
            () -> new PrimevalStoneItem(new Item.Properties(), PRIMEVAL_STONE_ESSENCE))
            .lang("元石").register();
    public static final DeferredItem<Item> LIQUOR = REGISTRAR.item("liquor",
            () -> new LiquorItem(new Item.Properties()))
            .lang("酒").tag(ModItemTags.LIQUOR_FEED).register();
    public static final DeferredItem<Item> SOUR_LIQUOR = REGISTRAR.item("sour_liquor",
            () -> new LiquorItem(new Item.Properties()))
            .lang("酸酒").tag(ModItemTags.LIQUOR_FEED).register();
    public static final DeferredItem<Item> SWEET_LIQUOR = REGISTRAR.item("sweet_liquor",
            () -> new LiquorItem(new Item.Properties()))
            .lang("甜酒").tag(ModItemTags.LIQUOR_FEED).register();
    public static final DeferredItem<Item> BITTER_LIQUOR = REGISTRAR.item("bitter_liquor",
            () -> new LiquorItem(new Item.Properties()))
            .lang("苦酒").tag(ModItemTags.LIQUOR_FEED).register();
    public static final DeferredItem<Item> SPICY_LIQUOR = REGISTRAR.item("spicy_liquor",
            () -> new LiquorItem(new Item.Properties()))
            .lang("辣酒").tag(ModItemTags.LIQUOR_FEED).register();
    public static final DeferredItem<Item> SPIRIT_SPRING = REGISTRAR.item("spirit_spring",
            () -> new BlockItem(ModBlocks.SPIRIT_SPRING.get(), new Item.Properties()))
            .lang("元泉").model(ItemModel.FLUID).tab(ModCreativeTabs.GU_MATERIAL).register();
    public static final DeferredItem<Item> PURE_WATER_BUCKET = REGISTRAR.item("pure_water_bucket",
            () -> new BucketItem(ModFluids.PURE_WATER.get(),
                    new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)))
            .lang("纯水桶").tab(ModCreativeTabs.GU_MATERIAL).register();
    //endregion

    //region Herb materials [草木蛊材]
    public static final DeferredItem<Item> INTIMATE_GRASS_BUNDLE = REGISTRAR.item("intimate_grass_bundle",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.WOOD))
            .lang("知心草束").register();
    public static final DeferredItem<Item> INTIMATE_GRASS_SEEDS = REGISTRAR.item("intimate_grass_seeds",
            () -> new ItemNameBlockItem(ModBlocks.INTIMATE_GRASS_CROP.get(), new Item.Properties()))
            .lang("知心草籽").model(ItemModel.CLOTH_BAG).tag(Tags.Items.SEEDS).tab(ModCreativeTabs.GU_MATERIAL)
            .register();
    public static final DeferredItem<Item> BLUE_DEGREE_GRASS_BUNDLE = REGISTRAR.item("blue_degree_grass_bundle",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.POISON))
            .lang("蓝度草束").register();
    public static final DeferredItem<Item> BLUE_DEGREE_GRASS_SEEDS = REGISTRAR.item("blue_degree_grass_seeds",
            () -> new ItemNameBlockItem(ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), new Item.Properties()))
            .lang("蓝度草籽").model(ItemModel.CLOTH_BAG).tag(Tags.Items.SEEDS).tab(ModCreativeTabs.GU_MATERIAL)
            .register();
    public static final DeferredItem<Item> MOON_ORCHID_PETALS = REGISTRAR.item("moon_orchid_petals",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.WOOD))
            .lang("月兰花瓣").tag(ModItemTags.MOONLIGHT_FEED).register();
    //endregion

    //region Earth materials [土道蛊材]
    public static final DeferredItem<Item> ROTTEN_FROZEN_MUD = REGISTRAR.item("rotten_frozen_mud",
            () -> new RottenFrozenMudItem(new Item.Properties()))
            .lang("腐泥冻土").register();
    public static final DeferredItem<Item> JADE = REGISTRAR.item("jade",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.EARTH))
            .lang("玉").tag(ModItemTags.JADE_SKIN_FEED, ModItemTags.WHITE_JADE_FEED).register();
    public static final DeferredItem<Item> ROUGH_JADE = REGISTRAR.item("rough_jade",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.EARTH))
            .lang("玉原石").register();
    public static final DeferredItem<Item> JADEITE = REGISTRAR.item("jadeite",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.EARTH))
            .lang("翡翠").tag(ModItemTags.JADE_SKIN_FEED, ModItemTags.WHITE_JADE_FEED).register();
    public static final DeferredItem<Item> ROUGH_JADEITE = REGISTRAR.item("rough_jadeite",
            () -> new GuMaterialItem(new Item.Properties(), Rank.ONE, GuPath.EARTH))
            .lang("翡翠原石").register();
    //endregion

    //region Blood materials [血道蛊材]
    public static final DeferredItem<Item> BLOOD_BOTTLE = REGISTRAR.item("blood_bottle",
            () -> new GuMaterialItem(new Item.Properties().craftRemainder(Items.GLASS_BOTTLE).stacksTo(16),
                    Rank.ONE, GuPath.BLOOD))
            .lang("血瓶").tag(ModItemTags.BLOOD_MOON_FEED).register();
    //endregion

    //region Metal [金属]
    public static final DeferredItem<Item> STEEL_INGOT = REGISTRAR.item("steel_ingot",
            () -> new Item(new Item.Properties()))
            .lang("钢锭").tag(ModItemTags.INGOTS_STEEL).tab(ModCreativeTabs.GU_MATERIAL).register();
    public static final DeferredItem<Item> STEEL_BLOCK = REGISTRAR.item("steel_block",
            () -> new BlockItem(ModBlocks.STEEL_BLOCK.get(), new Item.Properties()))
            .lang("钢块").model(ItemModel.BLOCK).tag(ModItemTags.STORAGE_BLOCKS_STEEL)
            .tab(ModCreativeTabs.GU_MATERIAL).register();
    //endregion

    //region Farmland [耕地]
    public static final DeferredItem<Item> BLACK_SOIL_FARMLAND = REGISTRAR.item("black_soil_farmland",
            () -> new BlockItem(ModBlocks.BLACK_SOIL_FARMLAND.get(), new Item.Properties()))
            .lang("黑土耕地").model(ItemModel.BLOCK).tab(ModCreativeTabs.GU_MATERIAL)
            .register();
    //endregion

    //region Human Aperture [人窍]
    public static final DeferredItem<Item> HUMAN_APERTURE_1 =
            registerHumanAperture("human_aperture_1", Rank.ONE, "一转人窍");
    public static final DeferredItem<Item> HUMAN_APERTURE_2 =
            registerHumanAperture("human_aperture_2", Rank.TWO, "二转人窍");
    public static final DeferredItem<Item> HUMAN_APERTURE_3 =
            registerHumanAperture("human_aperture_3", Rank.THREE, "三转人窍");
    public static final DeferredItem<Item> HUMAN_APERTURE_4 =
            registerHumanAperture("human_aperture_4", Rank.FOUR, "四转人窍");
    public static final DeferredItem<Item> HUMAN_APERTURE_5 =
            registerHumanAperture("human_aperture_5", Rank.FIVE, "五转人窍");

    private static DeferredItem<Item> registerHumanAperture(String id, Rank rank, String simplified) {
        return REGISTRAR.item(id, () -> new GuMaterialItem(new Item.Properties().stacksTo(64), rank, GuPath.HUMAN))
                .lang(simplified).register();
    }

    public static @Nullable Item getHumanAperture(Rank rank) {
        return switch (rank) {
            case ONE -> HUMAN_APERTURE_1.get();
            case TWO -> HUMAN_APERTURE_2.get();
            case THREE -> HUMAN_APERTURE_3.get();
            case FOUR -> HUMAN_APERTURE_4.get();
            case FIVE -> HUMAN_APERTURE_5.get();
            default -> null;
        };
    }
    //endregion

    //region Booklets [书册]
    public static final DeferredItem<Item> GU_ATLAS_HOPE = REGISTRAR.item("gu_atlas_hope",
            () -> new BookletItem(new Item.Properties(), Booklet.GU_ATLAS_HOPE))
            .lang("蛊虫图说：希望").register();
    public static final List<DeferredItem<Item>> HUMAN_ANCESTOR_LEGEND =
            registerChronicle(Chronicle.Book.HUMAN_ANCESTOR_LEGEND);
    public static final DeferredItem<Item> GU_RECIPE = REGISTRAR.item("gu_recipe",
            () -> new GuRecipeItem(new Item.Properties()))
            .lang("蛊方").register();

    private static List<DeferredItem<Item>> registerChronicle(Chronicle.Book book) {
        return Chronicle.sections(book).stream().map(section -> REGISTRAR.item(book.id() + "_" + section.section(),
                        () -> new BookletItem(new Item.Properties(), section))
                .lang(section.itemName(false))
                .model(ItemModel.SERIES).register()).toList();
    }
    //endregion

    //region Advancement Icon [进度图标]
    public static final DeferredItem<AdvancementIconItem> ADVANCEMENT_ICON = REGISTRAR.typedItem("advancement_icon",
            () -> new AdvancementIconItem(new Item.Properties().stacksTo(1)))
            .lang("进度图标").model(ItemModel.NUMERALS).tag(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)
            .register();
    //endregion

    //region Clothing [服饰]
    public static final DeferredItem<ClothingItem> SCHOOL_UNIFORM_CHESTPLATE = registerClothing(
            "school_uniform_chestplate", Outfit.SCHOOL_UNIFORM, ArmorItem.Type.CHESTPLATE, "学堂制服上衣", true);
    public static final DeferredItem<ClothingItem> SCHOOL_UNIFORM_LEGGINGS = registerClothing(
            "school_uniform_leggings", Outfit.SCHOOL_UNIFORM, ArmorItem.Type.LEGGINGS, "学堂制服下装", true);
    public static final DeferredItem<ClothingItem> SCHOOL_UNIFORM_BOOTS = registerClothing(
            "school_uniform_boots", Outfit.SCHOOL_UNIFORM, ArmorItem.Type.BOOTS, "学堂布鞋", false);
    public static final DeferredItem<ClothingItem> DUANDA = registerClothing(
            "duanda", Outfit.DUANDA, ArmorItem.Type.CHESTPLATE, "短打", true);
    public static final DeferredItem<ClothingItem> DACHANG = registerClothing(
            "dachang", Outfit.DACHANG, ArmorItem.Type.CHESTPLATE, "大氅", true);

    private static DeferredItem<ClothingItem> registerClothing(
            String id, Outfit outfit, ArmorItem.Type type, String simplified, boolean dyeable) {
        var builder = REGISTRAR.typedItem(id, () -> new ClothingItem(
                        outfit, ModArmorMaterials.CLOTH, type,
                        new Item.Properties().durability(
                                type.getDurability(ModArmorMaterials.CLOTH_DURABILITY_MULTIPLIER)),
                        dyeable))
                .lang(simplified);
        if (dyeable) builder.model(ItemModel.LAYERED);
        return builder.register();
    }
    //endregion

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
