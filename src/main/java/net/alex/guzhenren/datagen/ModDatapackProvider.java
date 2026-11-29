package net.alex.guzhenren.datagen;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.damage.ModDamageTypes;
import net.alex.guzhenren.registry.entity.ModEntityTypes;
import net.alex.guzhenren.registry.world.ModBiomeTags;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 主模组数据包内置注册表条目的唯一生成器。
 * <ul>
 *   <li>通过 {@link #BUILDER} 汇总注册全部自定义伤害类型（{@link ModDamageTypes}）以及野生蛊与野兽的自然刷怪群系修改
 *       器；维度与元泉[Spirit Spring]世界生成则归属配套模组 Gu World。</li>
 *   <li>下游伤害类型与生物群系标签生成器必须使用本实例的 {@link #getRegistryProvider()}，才能解析本次运行生成的注册表条
 *       目。</li>
 *   <li>⚠ {@link DatapackBuiltinEntriesProvider} 的任务名称固定，单次数据生成只能注册一个实例；新增数据包注册表必须并
 *       入 {@link #BUILDER}。</li>
 * </ul>
 */

public class ModDatapackProvider extends DatapackBuiltinEntriesProvider {

    private static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.DAMAGE_TYPE, ModDatapackProvider::registerDamageTypes)
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, ModDatapackProvider::registerBiomeModifiers);

    public ModDatapackProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, BUILDER, Set.of(Guzhenren.MOD_ID));
    }

    //region Damage types [伤害类型]
    private static void registerDamageTypes(BootstrapContext<DamageType> context) {
        context.register(ModDamageTypes.LIFESPAN_EXHAUSTED, new DamageType("guzhenren.lifespan_exhausted", 0.0F));
        context.register(ModDamageTypes.SOUL_COLLAPSE, new DamageType("guzhenren.soul_collapse", 0.0F));
        context.register(ModDamageTypes.MIND_OCEAN_SHATTERED, new DamageType("guzhenren.mind_ocean_shattered", 0.0F));
        context.register(ModDamageTypes.APERTURE_PRESSURE_EXPLOSION,
                new DamageType("guzhenren.aperture_pressure_explosion", 0.0F));
        context.register(ModDamageTypes.TEN_EXTREME_DISASTER,
                new DamageType("guzhenren.ten_extreme_disaster", 0.0F));
        context.register(ModDamageTypes.VITAL_GU_LOST, new DamageType("guzhenren.vital_gu_lost", 0.0F));
        context.register(ModDamageTypes.MOON_BLADE, new DamageType("guzhenren.moon_blade", 0.1F));
        context.register(ModDamageTypes.BLEEDING, new DamageType("guzhenren.bleeding", 0.0F));
        context.register(ModDamageTypes.AREA_DAMAGE, new DamageType("guzhenren.area_damage", 0.1F));
        context.register(ModDamageTypes.QI_WAVE, new DamageType("guzhenren.qi_wave", 0.1F));
        context.register(ModDamageTypes.BODY_OVERLOAD, new DamageType("guzhenren.body_overload", 0.0F));
        context.register(ModDamageTypes.CHARGED_PUNCH, new DamageType("guzhenren.charged_punch", 0.1F));
        context.register(ModDamageTypes.CRASH_STRIKE, new DamageType("guzhenren.crash_strike", 0.1F));
        context.register(ModDamageTypes.SOULSUNDER, new DamageType("guzhenren.soulsunder", 0.0F));
    }
    //endregion

    //region Biome modifiers [生态修改]
    private static final ResourceKey<BiomeModifier> SPAWN_HOPE_GU = createModifierKey("spawn_hope_gu");
    private static final ResourceKey<BiomeModifier> SPAWN_WHITE_BOAR_GU = createModifierKey("spawn_white_boar_gu");
    private static final ResourceKey<BiomeModifier> SPAWN_BLACK_BOAR_GU = createModifierKey("spawn_black_boar_gu");
    private static final ResourceKey<BiomeModifier> SPAWN_FLOWER_BOAR_GU = createModifierKey("spawn_flower_boar_gu");
    private static final ResourceKey<BiomeModifier> SPAWN_RHINOCEROS_BEETLE_GU =
            createModifierKey("spawn_rhinoceros_beetle_gu");
    private static final ResourceKey<BiomeModifier> SPAWN_WILD_BOAR = createModifierKey("spawn_wild_boar");
    private static final ResourceKey<BiomeModifier> SPAWN_BROWN_BEAR = createModifierKey("spawn_brown_bear");
    private static final ResourceKey<BiomeModifier> SPAWN_ASIAN_BLACK_BEAR =
            createModifierKey("spawn_asian_black_bear");
    private static final ResourceKey<BiomeModifier> SPAWN_AMERICAN_BLACK_BEAR =
            createModifierKey("spawn_american_black_bear");
    private static final ResourceKey<BiomeModifier> SPAWN_ALBINO_BEAR = createModifierKey("spawn_albino_bear");
    private static final ResourceKey<BiomeModifier> SPAWN_TIGER = createModifierKey("spawn_tiger");
    private static final ResourceKey<BiomeModifier> SPAWN_WHITE_TIGER = createModifierKey("spawn_white_tiger");
    private static final ResourceKey<BiomeModifier> SPAWN_TORTOISE = createModifierKey("spawn_tortoise");
    private static final ResourceKey<BiomeModifier> SPAWN_STONE_TORTOISE = createModifierKey("spawn_stone_tortoise");
    private static final ResourceKey<BiomeModifier> SPAWN_YELLOW_OX = createModifierKey("spawn_yellow_ox");
    private static final ResourceKey<BiomeModifier> SPAWN_WATER_BUFFALO = createModifierKey("spawn_water_buffalo");
    private static final ResourceKey<BiomeModifier> SPAWN_AZURE_OX = createModifierKey("spawn_azure_ox");
    private static final ResourceKey<BiomeModifier> SPAWN_ELEPHANT = createModifierKey("spawn_elephant");
    private static final ResourceKey<BiomeModifier> SPAWN_WHITE_ELEPHANT = createModifierKey("spawn_white_elephant");
    private static final int HOPE_GU_SPAWN_WEIGHT = 8;
    private static final int HOPE_GU_PACK_MINIMUM = 1;
    private static final int HOPE_GU_PACK_MAXIMUM = 2;
    private static final int BOAR_SPAWN_WEIGHT = 4;
    private static final int BOAR_PACK_MINIMUM = 1;
    private static final int BOAR_PACK_MAXIMUM = 1;
    private static final int BEETLE_SPAWN_WEIGHT = 4;
    private static final int BEETLE_RANK_FOUR_SPAWN_WEIGHT = 2;
    private static final int BEETLE_RANK_FIVE_SPAWN_WEIGHT = 1;
    private static final int BEETLE_PACK_MINIMUM = 1;
    private static final int BEETLE_PACK_MAXIMUM = 1;
    private static final int WILD_BOAR_SPAWN_WEIGHT = 8;
    private static final int WILD_BOAR_PACK_MINIMUM = 1;
    private static final int WILD_BOAR_PACK_MAXIMUM = 3;
    private static final int BEAR_SPAWN_WEIGHT = 4;
    private static final int ALBINO_BEAR_SPAWN_WEIGHT = 1;
    private static final int TIGER_SPAWN_WEIGHT = 3;
    private static final int WHITE_TIGER_SPAWN_WEIGHT = 1;
    private static final int TORTOISE_SPAWN_WEIGHT = 4;
    private static final int TORTOISE_PACK_MAXIMUM = 2;
    private static final int STONE_TORTOISE_SPAWN_WEIGHT = 1;
    private static final int YELLOW_OX_SPAWN_WEIGHT = 4;
    private static final int YELLOW_OX_PACK_MINIMUM = 2;
    private static final int YELLOW_OX_PACK_MAXIMUM = 4;
    private static final int WATER_BUFFALO_SPAWN_WEIGHT = 2;
    private static final int WATER_BUFFALO_PACK_MAXIMUM = 3;
    private static final int AZURE_OX_SPAWN_WEIGHT = 1;
    private static final int ELEPHANT_SPAWN_WEIGHT = 2;
    private static final int ELEPHANT_PACK_MINIMUM = 2;
    private static final int ELEPHANT_PACK_MAXIMUM = 3;
    private static final int WHITE_ELEPHANT_SPAWN_WEIGHT = 1;
    private static final int BEAST_PACK_MINIMUM = 1;
    private static final int BEAST_PACK_MAXIMUM = 1;

    private static void registerBiomeModifiers(BootstrapContext<BiomeModifier> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        registerGuSpawns(context, biomes);
        registerBeastSpawns(context, biomes);
    }

    private static void registerGuSpawns(BootstrapContext<BiomeModifier> context, HolderGetter<Biome> biomes) {
        context.register(SPAWN_HOPE_GU, createSpawns(biomes, ModBiomeTags.HOPE_GU_SPAWNS, createSpawner(
                ModEntityTypes.HOPE_GU_ENTITY.get(), HOPE_GU_SPAWN_WEIGHT,
                HOPE_GU_PACK_MINIMUM, HOPE_GU_PACK_MAXIMUM)));
        context.register(SPAWN_WHITE_BOAR_GU, createBoarSpawns(biomes, ModEntityTypes.WHITE_BOAR_GU_ENTITY.get()));
        context.register(SPAWN_BLACK_BOAR_GU, createBoarSpawns(biomes, ModEntityTypes.BLACK_BOAR_GU_ENTITY.get()));
        context.register(SPAWN_FLOWER_BOAR_GU, createBoarSpawns(biomes, ModEntityTypes.FLOWER_BOAR_GU_ENTITY.get()));
        context.register(SPAWN_RHINOCEROS_BEETLE_GU, createSpawns(biomes, ModBiomeTags.RHINOCEROS_BEETLE_GU_SPAWNS,
                createBeetleSpawner(ModEntityTypes.HORIZONTAL_CRASH_GU_ENTITY.get(), BEETLE_SPAWN_WEIGHT),
                createBeetleSpawner(ModEntityTypes.VERTICAL_CRASH_GU_ENTITY.get(), BEETLE_SPAWN_WEIGHT),
                createBeetleSpawner(ModEntityTypes.CHARGING_CRASH_GU_4_ENTITY.get(), BEETLE_RANK_FOUR_SPAWN_WEIGHT),
                createBeetleSpawner(ModEntityTypes.CHARGING_CRASH_GU_5_ENTITY.get(), BEETLE_RANK_FIVE_SPAWN_WEIGHT)));
    }

    private static void registerBeastSpawns(BootstrapContext<BiomeModifier> context, HolderGetter<Biome> biomes) {
        context.register(SPAWN_WILD_BOAR, createSpawns(biomes, ModBiomeTags.WILD_BOAR_SPAWNS, createSpawner(
                ModEntityTypes.WILD_BOAR.get(), WILD_BOAR_SPAWN_WEIGHT,
                WILD_BOAR_PACK_MINIMUM, WILD_BOAR_PACK_MAXIMUM)));
        context.register(SPAWN_BROWN_BEAR, createBeastSpawns(biomes, ModBiomeTags.BEAR_SPAWNS,
                ModEntityTypes.BROWN_BEAR.get(), BEAR_SPAWN_WEIGHT));
        context.register(SPAWN_ASIAN_BLACK_BEAR, createBeastSpawns(biomes, ModBiomeTags.BEAR_SPAWNS,
                ModEntityTypes.ASIAN_BLACK_BEAR.get(), BEAR_SPAWN_WEIGHT));
        context.register(SPAWN_AMERICAN_BLACK_BEAR, createBeastSpawns(biomes, ModBiomeTags.BEAR_SPAWNS,
                ModEntityTypes.AMERICAN_BLACK_BEAR.get(), BEAR_SPAWN_WEIGHT));
        context.register(SPAWN_ALBINO_BEAR, createBeastSpawns(biomes, ModBiomeTags.BEAR_SPAWNS,
                ModEntityTypes.ALBINO_BEAR.get(), ALBINO_BEAR_SPAWN_WEIGHT));
        context.register(SPAWN_TIGER, createBeastSpawns(biomes, ModBiomeTags.TIGER_SPAWNS,
                ModEntityTypes.TIGER.get(), TIGER_SPAWN_WEIGHT));
        context.register(SPAWN_WHITE_TIGER, createBeastSpawns(biomes, ModBiomeTags.TIGER_SPAWNS,
                ModEntityTypes.WHITE_TIGER.get(), WHITE_TIGER_SPAWN_WEIGHT));
        context.register(SPAWN_TORTOISE, createSpawns(biomes, ModBiomeTags.TORTOISE_SPAWNS, createSpawner(
                ModEntityTypes.TORTOISE.get(), TORTOISE_SPAWN_WEIGHT, BEAST_PACK_MINIMUM, TORTOISE_PACK_MAXIMUM)));
        context.register(SPAWN_STONE_TORTOISE, createBeastSpawns(biomes, ModBiomeTags.TORTOISE_SPAWNS,
                ModEntityTypes.STONE_TORTOISE.get(), STONE_TORTOISE_SPAWN_WEIGHT));
        context.register(SPAWN_YELLOW_OX, createSpawns(biomes, ModBiomeTags.CATTLE_SPAWNS, createSpawner(
                ModEntityTypes.YELLOW_OX.get(), YELLOW_OX_SPAWN_WEIGHT, YELLOW_OX_PACK_MINIMUM, YELLOW_OX_PACK_MAXIMUM)));
        context.register(SPAWN_WATER_BUFFALO, createSpawns(biomes, ModBiomeTags.CATTLE_SPAWNS, createSpawner(
                ModEntityTypes.WATER_BUFFALO.get(), WATER_BUFFALO_SPAWN_WEIGHT, BEAST_PACK_MINIMUM,
                WATER_BUFFALO_PACK_MAXIMUM)));
        context.register(SPAWN_AZURE_OX, createBeastSpawns(biomes, ModBiomeTags.CATTLE_SPAWNS,
                ModEntityTypes.AZURE_OX.get(), AZURE_OX_SPAWN_WEIGHT));
        context.register(SPAWN_ELEPHANT, createSpawns(biomes, ModBiomeTags.ELEPHANT_SPAWNS, createSpawner(
                ModEntityTypes.ELEPHANT.get(), ELEPHANT_SPAWN_WEIGHT, ELEPHANT_PACK_MINIMUM, ELEPHANT_PACK_MAXIMUM)));
        context.register(SPAWN_WHITE_ELEPHANT, createBeastSpawns(biomes, ModBiomeTags.ELEPHANT_SPAWNS,
                ModEntityTypes.WHITE_ELEPHANT.get(), WHITE_ELEPHANT_SPAWN_WEIGHT));
    }

    private static ResourceKey<BiomeModifier> createModifierKey(String id) {
        return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Guzhenren.id(id));
    }

    private static BiomeModifier createSpawns(HolderGetter<Biome> biomes, TagKey<Biome> where,
                                              MobSpawnSettings.SpawnerData... spawners) {
        return new BiomeModifiers.AddSpawnsBiomeModifier(biomes.getOrThrow(where), List.of(spawners));
    }

    private static MobSpawnSettings.SpawnerData createSpawner(EntityType<?> type, int weight, int minimum,
                                                              int maximum) {
        return new MobSpawnSettings.SpawnerData(type, weight, minimum, maximum);
    }

    private static MobSpawnSettings.SpawnerData createBeetleSpawner(EntityType<?> type, int weight) {
        return createSpawner(type, weight, BEETLE_PACK_MINIMUM, BEETLE_PACK_MAXIMUM);
    }

    private static BiomeModifier createBoarSpawns(HolderGetter<Biome> biomes, EntityType<?> type) {
        return createSpawns(biomes, ModBiomeTags.BOAR_GU_SPAWNS,
                createSpawner(type, BOAR_SPAWN_WEIGHT, BOAR_PACK_MINIMUM, BOAR_PACK_MAXIMUM));
    }

    private static BiomeModifier createBeastSpawns(HolderGetter<Biome> biomes, TagKey<Biome> where, EntityType<?> type,
                                                   int weight) {
        return createSpawns(biomes, where, createSpawner(type, weight, BEAST_PACK_MINIMUM, BEAST_PACK_MAXIMUM));
    }
    //endregion
}
