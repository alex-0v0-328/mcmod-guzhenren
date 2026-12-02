package net.alex.guzhenren.gametest;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FarmRules;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FarmState;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FarmWork;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FieldKind;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FieldPlans;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FieldPlot;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.MapPart;
import net.alex.guzhenren.gameplay.immortalaperture.plot.Siting;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.gameplay.secretrealm.SoulsunderMountain;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 福地标准田：开垦取列数最多的地面层（花不算地面）、铺土径、水与耕地并按新田作物播种（坡里切出、光照还没重算的格子也
 * 种得住），收割补种与托管，开面板补种与生长进度，选中田种植补满、骨粉每株 1 份催熟（不够催到用完）、只收所选，
 * 单田改作物熟一株换一株，蛊植田扣腐泥冻土换黑土、被踩补回、改回不退，拆田收作物换回泥土，规划队列按序开垦、不合格
 * 取消、主人不在线保留；蓝度草排第 6 种作物，两阶段照常清点、催熟与收割补种。田都取测试区里的小田（边长 9 或 7，同整区块田的布局），不碰别的测试；
 * 自建存档，规划用例另建疆域罩住测试区的福地。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlissfulFarmGameTests {

    private static final int WHOLE = 9;
    private static final int FARMLAND_CELLS = 45;

    private BlissfulFarmGameTests() {}

    private static FieldPlot plot(GameTestHelper helper, int min, int max) {
        BlockPos low = helper.absolutePos(new BlockPos(min, 0, min));
        BlockPos high = helper.absolutePos(new BlockPos(max, 0, max));
        return new FieldPlot(Math.min(low.getX(), high.getX()), low.getY(), Math.min(low.getZ(), high.getZ()),
                max - min + 1);
    }

    private static BlockPos at(FieldPlot field, int localX, int dy, int localZ) {
        return new BlockPos(field.minX() + localX, field.y() + dy, field.minZ() + localZ);
    }

    private static ServerPlayer owner(GameTestHelper helper, String name) {
        return GameTestPlayers.survival(helper, name).at(new Vec3(4.5D, 3.0D, 4.5D));
    }

    private static int sow(ServerLevel level, BlissfulLandData data, FieldPlot field, Block crop) {
        FarmState.of(data).setCrop(field, FarmRules.crops().indexOf(crop));
        return FarmWork.sow(level, data, List.of(field));
    }

    private static void ripen(ServerLevel level, FieldPlot field, Block block) {
        BlockState ripe = ((CropBlock) block).getStateForAge(((CropBlock) block).getMaxAge());
        for (BlockPos pos : field.cells()) level.setBlock(pos, ripe, Block.UPDATE_CLIENTS);
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void reclaimingLaysPathsWaterAndFarmlandAndHarvestReplants(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 100));
        ServerPlayer owner = owner(helper, "gzr-farm-lay-mock");
        FieldPlot plot = plot(helper, 0, WHOLE - 1);
        FieldPlot field = null;
        try {
            helper.setBlock(new BlockPos(4, 1, 4), Blocks.WATER);
            helper.assertTrue(FarmWork.reclaim(level, data, plot, owner) == null,
                    "a pool on the plot is not reclaimed");
            helper.setBlock(new BlockPos(4, 1, 4), Blocks.AIR);
            helper.assertFalse(FarmWork.isSeed(new ItemStack(Items.TORCHFLOWER_SEEDS)), "other crop seeds are refused");
            field = FarmWork.reclaim(level, data, plot, owner);
            helper.assertTrue(field != null, "the field is laid");
            helper.assertValueEqual(field.y(), plot.y(), "the layer is the commonest ground");
            helper.assertTrue(level.getBlockState(at(field, 0, 0, 0)).is(Blocks.DIRT_PATH), "the rim is a path");
            helper.assertTrue(level.getBlockState(at(field, 2, 0, 6)).is(Blocks.WATER), "a quarter line is water");
            helper.assertTrue(level.getBlockState(at(field, 1, 0, 1)).is(Blocks.FARMLAND), "the inside is farmland");
            helper.assertTrue(level.getBlockState(at(field, 7, 1, 7)).isAir(), "reclaiming sows nothing");
            helper.assertValueEqual(FarmState.of(data).crop(field), FarmState.NO_CROP, "the new field has no crop");
            helper.assertValueEqual(field.cells().size(), FARMLAND_CELLS, "seven by seven less four water holes");
            helper.assertValueEqual(sow(level, data, field, Blocks.WHEAT), FARMLAND_CELLS, "planting fills the field");
            helper.assertTrue(level.getBlockState(at(field, 7, 1, 7)).is(Blocks.WHEAT), "the farmland is sown");
            helper.assertValueEqual(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT_SEEDS)),
                    100L - FARMLAND_CELLS, "one seed per farmland cell");

            ripen(level, field, Blocks.WHEAT);
            helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.WHEAT),
                    new FarmWork.Count(FARMLAND_CELLS, 0), "every ripe wheat is counted");
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).reaped(), FARMLAND_CELLS,
                    "all are cut");
            helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.WHEAT),
                    new FarmWork.Count(0, FARMLAND_CELLS), "every cell is replanted");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void reclaimingLevelsToTheCommonestGroundAndSkipsPlants(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int z = 0; z < WHOLE; z++) {
            level.setBlock(helper.absolutePos(new BlockPos(0, 1, z)), Blocks.POPPY.defaultBlockState(), quiet);
            for (int x = 4; x < WHOLE; x++) helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
            for (int x = 6; x < WHOLE; x++) helper.setBlock(new BlockPos(x, 2, z), Blocks.DIRT);
        }
        FieldPlot plot = plot(helper, 0, WHOLE - 1);
        FieldPlot field = FarmWork.reclaim(level, data, plot, owner(helper, "gzr-farm-layer-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid");
            helper.assertValueEqual(field.y(), plot.y(),
                    "36 columns on the floor beat 27 two up and 18 one up, flowers not counted as ground");
            helper.assertTrue(level.getBlockState(at(field, 0, 0, 3)).is(Blocks.DIRT_PATH), "the path is on the floor");
            helper.assertTrue(level.getBlockState(at(field, 0, 1, 3)).isAir(), "the flower is cleared");
            helper.assertTrue(level.getBlockState(at(field, 7, 0, 7)).is(Blocks.FARMLAND), "the high side is cut down");
            helper.assertTrue(level.getBlockState(at(field, 7, 1, 7)).isAir()
                    && level.getBlockState(at(field, 7, 2, 7)).isAir(), "nothing is left above the cut");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void cellsCutOutOfAHillAreSownBeforeTheirLightCatchesUp(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        for (int z = 0; z < WHOLE; z++) {
            for (int x = 5; x < WHOLE; x++) helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        }
        helper.runAfterDelay(10, () -> {
            ServerLevel level = helper.getLevel();
            BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
            BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 100));
            FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                    owner(helper, "gzr-farm-dark-mock"));
            try {
                helper.assertTrue(field != null, "the field is laid");
                sow(level, data, field, Blocks.WHEAT);
                helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.WHEAT),
                        new FarmWork.Count(0, FARMLAND_CELLS), "45 floor columns beat 36 one up; cells still dark from the cut dirt keep their wheat");
                helper.assertValueEqual(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT_SEEDS)),
                        100L - FARMLAND_CELLS, "one seed per farmland cell");
                helper.assertEntityNotPresent(EntityType.ITEM);
                helper.succeed();
            } finally {
                if (field != null) FarmWork.setForced(level, field, false);
            }
        });
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void aFieldIsSownOnlyOnceItsCropIsChosen(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1), owner(helper, "gzr-farm-sow-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid with an empty storage");
            BlissfulStorage.of(data).insert(new ItemStack(Items.CARROT, 30));
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).sown(), 0,
                    "a field with no crop chosen is not sown");
            helper.assertValueEqual(FarmWork.topUp(level, data), 0, "nor topped up");
            FarmState.of(data).setCrop(field, FarmRules.crops().indexOf(Blocks.CARROTS));
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).sown(), 30,
                    "once carrots are chosen, thirty carrots sow thirty");
            BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 100));
            BlissfulStorage.of(data).insert(new ItemStack(Items.CARROT, 100));
            BlockPos trampled = field.cells().getLast().below();
            level.setBlock(trampled, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertValueEqual(FarmWork.harvest(level, data, 0), new FarmWork.Harvest(0, 0, 0),
                    "no field in the budget, nothing is sown");
            helper.assertValueEqual(FarmWork.harvest(level, data, 1), new FarmWork.Harvest(0, FARMLAND_CELLS - 30, 1),
                    "one field in the budget is filled whole");
            helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.CARROTS),
                    new FarmWork.Count(0, FARMLAND_CELLS), "the field fills with its own crop, trampled cell included");
            helper.assertTrue(level.getBlockState(trampled).is(Blocks.FARMLAND), "trampled farmland is tilled again");
            helper.assertValueEqual(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT_SEEDS)), 100L,
                    "seeds of another crop are left alone");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void anOpenPanelTopsUpBareCells(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                owner(helper, "gzr-farm-topup-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid bare");
            FarmState.of(data).setCrop(field, FarmRules.crops().indexOf(Blocks.WHEAT));
            helper.assertValueEqual(FarmWork.topUp(level, data), 0, "nothing to sow with an empty storage");
            BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 20));
            helper.assertValueEqual(FarmWork.topUp(level, data), 20, "twenty seeds sow twenty cells");
            BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 100));
            helper.assertValueEqual(FarmWork.topUp(level, data), FARMLAND_CELLS - 20, "the rest fills in one go");
            helper.assertValueEqual(FarmWork.topUp(level, data), 0, "a full field is left alone");
            helper.assertValueEqual(FarmWork.look(level, field),
                    new FarmWork.Look(0, FARMLAND_CELLS, 0, FarmRules.crops().indexOf(Blocks.WHEAT)),
                    "fresh wheat is all growing at age zero, wheat the main crop");

            ripen(level, field, Blocks.WHEAT);
            helper.assertValueEqual(FarmWork.look(level, field).growth(), 100, "ripe wheat is fully grown");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void selectedFieldsAreSownRipenedWithBoneMealAndHarvested(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                owner(helper, "gzr-farm-select-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid bare");
            List<FieldPlot> chosen = List.of(field);
            BlissfulStorage.of(data).insert(new ItemStack(Items.CARROT, 100));
            helper.assertValueEqual(sow(level, data, field, Blocks.CARROTS), FARMLAND_CELLS,
                    "sowing the selection fills every bare cell at once");
            helper.assertValueEqual(FarmWork.ripen(level, data, chosen), new FarmWork.Ripen(0, FARMLAND_CELLS),
                    "no bone meal ripens nothing");

            BlissfulStorage.of(data).insert(new ItemStack(Items.BONE_MEAL, 10));
            helper.assertValueEqual(FarmWork.ripen(level, data, chosen), new FarmWork.Ripen(10, FARMLAND_CELLS),
                    "ten bone meal ripen ten plants");
            helper.assertValueEqual(FarmWork.count(level, field), new FarmWork.Count(10, FARMLAND_CELLS - 10),
                    "one bone meal grows one plant to full age");
            BlissfulStorage.of(data).insert(new ItemStack(Items.BONE_MEAL, 64));
            helper.assertValueEqual(FarmWork.ripen(level, data, chosen),
                    new FarmWork.Ripen(FARMLAND_CELLS - 10, FARMLAND_CELLS - 10), "the rest ripen");
            helper.assertValueEqual(BlissfulStorage.of(data).count(FarmWork::isBoneMeal), 74L - FARMLAND_CELLS,
                    "ripe plants cost nothing");
            helper.assertValueEqual(FarmWork.harvest(level, data, chosen, Integer.MAX_VALUE).reaped(),
                    FARMLAND_CELLS, "the selection is cut");
            helper.assertValueEqual(FarmWork.count(level, field), new FarmWork.Count(0, FARMLAND_CELLS),
                    "and replanted");
            helper.assertValueEqual(FarmWork.harvest(level, data, List.of(), Integer.MAX_VALUE).reaped(), 0,
                    "an empty selection cuts nothing");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void theChosenCropIsSownAndHostingReportsTheRound(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, 100));
        BlissfulStorage.of(data).insert(new ItemStack(Items.CARROT, 100));
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                owner(helper, "gzr-farm-crop-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid");
            helper.assertTrue(FarmWork.census(level, data).isEmpty(), "reclaiming sows nothing");
            sow(level, data, field, Blocks.CARROTS);
            helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.CARROTS),
                    new FarmWork.Count(0, FARMLAND_CELLS), "the chosen carrots are sown, not the first seed");
            helper.assertValueEqual(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT_SEEDS)), 100L,
                    "the wheat seeds stay");

            BlockState ripe = ((CropBlock) Blocks.CARROTS).getStateForAge(((CropBlock) Blocks.CARROTS).getMaxAge());
            for (int localX = 1; localX <= 5; localX++) level.setBlock(at(field, localX, 1, 1), ripe, 2);
            helper.assertValueEqual(FarmWork.host(level, data, null), 1,
                    "hosting, always on, works the one field with ripe carrots");
            helper.assertValueEqual(FarmState.of(data).lastReaped(), 5, "the round is reported");
            helper.assertValueEqual(FarmState.of(data).lastSown(), 0, "nothing was bare");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void aPlantedFieldMustBeUprootedBeforeItsCropChanges(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        BlissfulStorage.of(data).insert(new ItemStack(Items.WHEAT_SEEDS, FARMLAND_CELLS));
        BlissfulStorage.of(data).insert(new ItemStack(ModItems.INTIMATE_GRASS_SEEDS.get(), 100));
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                owner(helper, "gzr-farm-uproot-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid");
            int wheat = FarmRules.crops().indexOf(Blocks.WHEAT);
            int grass = FarmRules.crops().indexOf(ModBlocks.INTIMATE_GRASS_CROP.get());
            helper.assertTrue(FarmWork.accepts(level, field, grass), "a bare field takes any crop");
            sow(level, data, field, Blocks.WHEAT);
            helper.assertTrue(FarmWork.accepts(level, field, wheat), "a wheat field takes more wheat");
            helper.assertFalse(FarmWork.accepts(level, field, grass), "but not another crop");

            helper.assertValueEqual(FarmWork.uproot(level, data, List.of(field)), FARMLAND_CELLS,
                    "every plant is cleared, unripe ones too");
            helper.assertTrue(FarmWork.census(level, data).isEmpty(), "nothing is left standing");
            helper.assertTrue(level.getBlockState(at(field, 1, 0, 1)).is(Blocks.FARMLAND), "the farmland stays");
            helper.assertValueEqual(FarmState.of(data).crop(field), FarmState.NO_CROP, "the crop is unchosen again");
            helper.assertTrue(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT_SEEDS)) >= FARMLAND_CELLS,
                    "the cleared wheat goes to storage");
            helper.assertValueEqual(FarmWork.topUp(level, data), 0, "an open panel does not plant the old crop back");
            helper.assertTrue(FarmWork.accepts(level, field, grass), "the cleared field takes another crop");

            BlockState ripe = ((CropBlock) Blocks.WHEAT).getStateForAge(((CropBlock) Blocks.WHEAT).getMaxAge());
            for (int localX = 1; localX <= 5; localX++) level.setBlock(at(field, localX, 1, 1), ripe, 2);
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE), new FarmWork.Harvest(5, 0, 1),
                    "ripe plants on an unchosen field are cut and not replanted");
            helper.assertTrue(FarmWork.census(level, data).isEmpty(), "the field stays bare");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void aGuPlantFieldCostsMudAndKeepsItsBlackSoil(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        BlissfulStorage storage = BlissfulStorage.of(data);
        storage.insert(new ItemStack(Items.WHEAT_SEEDS, FARMLAND_CELLS + 10));
        ServerPlayer owner = owner(helper, "gzr-farm-gu-plant-mock");
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1), owner);
        Block blackSoil = ModBlocks.BLACK_SOIL_FARMLAND.get();
        try {
            helper.assertTrue(field != null, "the field is laid");
            sow(level, data, field, Blocks.WHEAT);
            helper.assertValueEqual(field.farmland(), FARMLAND_CELLS, "the cost is one mud per farmland cell");
            storage.insert(new ItemStack(ModItems.ROTTEN_FROZEN_MUD.get(), FARMLAND_CELLS - 1));
            helper.assertValueEqual(FarmWork.retype(level, data, field, FieldKind.GU_PLANT, owner),
                    FarmWork.Retype.SHORT, "one mud short refuses");
            helper.assertValueEqual(storage.count(FarmWork::isMud), (long) FARMLAND_CELLS - 1, "nothing is taken");
            helper.assertValueEqual(FarmState.of(data).kind(field), FieldKind.PLAIN, "the field stays plain");

            storage.insert(new ItemStack(ModItems.ROTTEN_FROZEN_MUD.get(), 1));
            helper.assertValueEqual(FarmWork.retype(level, data, field, FieldKind.GU_PLANT, owner),
                    FarmWork.Retype.CHANGED, "enough mud turns it");
            helper.assertValueEqual(storage.count(FarmWork::isMud), 0L, "all the mud is taken at once");
            helper.assertValueEqual(FarmState.of(data).kind(field), FieldKind.GU_PLANT, "the field is a gu plant field");
            for (BlockPos cell : field.cells()) {
                helper.assertTrue(level.getBlockState(cell.below()).is(blackSoil), "every farmland is black soil");
            }
            helper.assertValueEqual(FarmWork.census(level, data).get(Blocks.WHEAT),
                    new FarmWork.Count(0, FARMLAND_CELLS), "the crops stay on the new soil");

            BlockPos trampled = field.cells().getLast();
            level.setBlock(trampled, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(trampled.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).sown(), 1,
                    "the trampled cell is sown again");
            helper.assertTrue(level.getBlockState(trampled.below()).is(Blocks.FARMLAND),
                    "without mud it is tilled as plain farmland");
            storage.insert(new ItemStack(ModItems.ROTTEN_FROZEN_MUD.get(), 3));
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).fields(), 1,
                    "mixing the soil back counts as work on the field");
            helper.assertTrue(level.getBlockState(trampled.below()).is(blackSoil), "one mud mixes it back");
            helper.assertValueEqual(storage.count(FarmWork::isMud), 2L, "only one mud is spent");

            helper.assertValueEqual(FarmWork.retype(level, data, field, FieldKind.PLAIN, owner),
                    FarmWork.Retype.CHANGED, "turning back needs nothing");
            helper.assertTrue(level.getBlockState(trampled.below()).is(Blocks.FARMLAND), "black soil turns plain");
            helper.assertValueEqual(storage.count(FarmWork::isMud), 2L, "no mud is refunded");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void removingAFieldStoresEveryCropAndTurnsTheLayerBackToDirt(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        ServerPlayer owner = owner(helper, "gzr-farm-remove-mock");
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1), owner);
        helper.assertTrue(field != null, "the field is laid");
        ripen(level, field, Blocks.WHEAT);

        helper.assertValueEqual(FarmWork.remove(level, data, field, owner), FARMLAND_CELLS, "every crop is taken");
        helper.assertTrue(BlissfulStorage.of(data).count(stack -> stack.is(Items.WHEAT)) >= FARMLAND_CELLS,
                "the wheat goes to storage");
        helper.assertTrue(FarmState.of(data).fields().isEmpty(), "the field is struck off");
        for (BlockPos cell : new BlockPos[] {at(field, 0, 0, 0), at(field, 2, 0, 2), at(field, 1, 0, 1)}) {
            helper.assertTrue(level.getBlockState(cell).is(Blocks.DIRT), "path, water and farmland turn to dirt");
        }
        helper.assertTrue(level.getBlockState(at(field, 1, 1, 1)).isAir(), "no crop is left standing");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void plansAreReclaimedInTurnAndAnUnfitOneIsCancelled(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = owner(helper, "gzr-farm-plan-mock");
        FieldPlot plot = plot(helper, 1, 7);
        ChunkPos first = plot.chunk();
        int half = Math.max(Math.abs(first.x), Math.abs(first.z)) + 4;
        BlissfulLandData data = BlissfulLandData.create(new BlissfulLand("gametest_land", level.dimension(),
                SoulsunderMountain.INSTANCE, half, 0, BlissfulLand.FOX_IMMORTAL.entry(),
                BlissfulLand.FOX_IMMORTAL.spirit()));
        ChunkPos second = new ChunkPos(first.x + 1, first.z);
        FarmState.of(data).addPlan(first.toLong());
        FarmState.of(data).addPlan(second.toLong());
        Supplier<Siting.Plot> taken = () -> MapPart.plot(level, data);
        try {
            FieldPlans.Step reclaimed = FieldPlans.step(level, data, owner, chunk -> plot, taken);
            helper.assertTrue(reclaimed != null && reclaimed.reclaimed(), "the head of the queue is reclaimed");
            helper.assertValueEqual(FarmState.of(data).fields().size(), 1, "the field is recorded");
            helper.assertValueEqual(FarmState.of(data).plans().size(), 1, "the queue moves on");

            FieldPlans.Step cancelled = FieldPlans.step(level, data, owner, chunk -> plot, taken);
            helper.assertTrue(cancelled != null && !cancelled.reclaimed(),
                    "the next plan lands on water holes and is cancelled");
            helper.assertTrue(FarmState.of(data).plans().isEmpty(), "a cancelled plan leaves the queue");
            helper.assertValueEqual(FarmState.of(data).fields().size(), 1, "no second field is laid");
            helper.assertTrue(FieldPlans.step(level, data, owner, chunk -> plot, taken) == null,
                    "an empty queue does nothing");

            data.setOwner(UUID.randomUUID(), "gzr-farm-away");
            FarmState.of(data).addPlan(second.toLong());
            FieldPlans.tick(level, data, taken);
            helper.assertValueEqual(FarmState.of(data).plans().size(), 1, "the queue waits while the owner is away");
            helper.succeed();
        } finally {
            FarmWork.release(level, data);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void blueDegreeGrassIsTheSixthCropAndGrowsInTwoStages(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        BlissfulStorage.of(data).insert(new ItemStack(ModItems.BLUE_DEGREE_GRASS_SEEDS.get(), 100));
        BlissfulStorage.of(data).insert(new ItemStack(Items.BONE_MEAL, 100));
        Block blue = ModBlocks.BLUE_DEGREE_GRASS_CROP.get();
        int crop = FarmRules.crops().indexOf(blue);
        helper.assertValueEqual(crop, 5, "blue degree grass is appended after intimate grass");
        helper.assertTrue(blue.asItem() == ModItems.BLUE_DEGREE_GRASS_SEEDS.get(), "its seed is the crop's item");
        helper.assertTrue(FarmWork.isSeed(new ItemStack(ModItems.BLUE_DEGREE_GRASS_SEEDS.get())), "its seed counts");
        FieldPlot field = FarmWork.reclaim(level, data, plot(helper, 0, WHOLE - 1),
                owner(helper, "gzr-farm-blue-mock"));
        try {
            helper.assertTrue(field != null, "the field is laid");
            helper.assertValueEqual(sow(level, data, field, blue), FARMLAND_CELLS, "an ordinary field takes it");
            helper.assertValueEqual(FarmWork.look(level, field), new FarmWork.Look(0, FARMLAND_CELLS, 0, crop),
                    "fresh plants are at stage one of two");
            helper.assertValueEqual(FarmWork.ripen(level, data, List.of(field)),
                    new FarmWork.Ripen(FARMLAND_CELLS, FARMLAND_CELLS), "one bone meal ripens each");
            helper.assertValueEqual(FarmWork.look(level, field), new FarmWork.Look(FARMLAND_CELLS, 0, 100, crop),
                    "ripe plants are fully grown");
            helper.assertValueEqual(FarmWork.harvest(level, data, Integer.MAX_VALUE).reaped(), FARMLAND_CELLS,
                    "all are cut");
            helper.assertValueEqual(FarmWork.census(level, data).get(blue), new FarmWork.Count(0, FARMLAND_CELLS),
                    "every cell is replanted");
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }
}
