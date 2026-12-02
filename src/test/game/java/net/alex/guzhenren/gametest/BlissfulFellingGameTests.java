package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FarmWork;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FieldPlot;
import net.alex.guzhenren.gameplay.immortalaperture.herd.PastureWork;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 福地开垦与圈地当刻砍树：田里的橡树连伸出田外的树叶一并砍碎、原木进库藏、地上不留掉落物，共用树冠时离别的树一样近或更近的
 * 叶留着，玩家放的树叶不动；牧场圈地砍掉栏内的树，不挨天然树叶的原木柱（玩家搭的）不动。树都手搭在测试区里。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlissfulFellingGameTests {

    private BlissfulFellingGameTests() {}

    private static final BlockState LEAF = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
    private static final BlockState PLACED_LEAF = LEAF.setValue(LeavesBlock.PERSISTENT, true);

    private static void slab(GameTestHelper helper, int min, int max, int y) {
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) helper.setBlock(new BlockPos(x, y, z), LEAF);
        }
    }

    private static void trunk(GameTestHelper helper, int x, int z, int height, BlockState log) {
        for (int y = 1; y <= height; y++) helper.setBlock(new BlockPos(x, y, z), log);
    }

    private static long count(BlissfulLandData data, Item item) {
        return BlissfulStorage.of(data).count(stack -> stack.is(item));
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void reclaimingFellsTheFieldsTreeIntoStorageAndSparesTheNeighbour(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        slab(helper, 4, 8, 4);
        helper.setBlock(new BlockPos(5, 5, 5), LEAF);
        trunk(helper, 5, 5, 4, Blocks.OAK_LOG.defaultBlockState());
        trunk(helper, 8, 8, 4, Blocks.BIRCH_LOG.defaultBlockState());
        BlockPos placed = new BlockPos(7, 4, 5);
        helper.setBlock(placed, PLACED_LEAF);
        BlockPos low = helper.absolutePos(BlockPos.ZERO);
        BlockPos high = helper.absolutePos(new BlockPos(6, 0, 6));
        FieldPlot plot = new FieldPlot(Math.min(low.getX(), high.getX()), low.getY(), Math.min(low.getZ(),
                high.getZ()), 7);
        ServerPlayer owner = GameTestPlayers.survival(helper, "gzr-fell-field-mock").at(new Vec3(4.5D, 3.0D, 4.5D));
        FieldPlot field = FarmWork.reclaim(level, data, plot, owner);
        try {
            helper.assertTrue(field != null, "the field is laid");
            for (int y = 1; y <= 4; y++) {
                helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, y, 5));
                helper.assertBlockPresent(Blocks.BIRCH_LOG, new BlockPos(8, y, 8));
            }
            helper.assertValueEqual(count(data, Items.OAK_LOG), 4L, "every oak log goes to storage");
            helper.assertValueEqual(count(data, Items.BIRCH_LOG), 0L, "the birch outside the field is not cut");
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(7, 4, 4));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 4, 7));
            helper.assertBlockPresent(Blocks.OAK_LEAVES, new BlockPos(8, 4, 5));
            helper.assertBlockPresent(Blocks.OAK_LEAVES, new BlockPos(7, 4, 7));
            helper.assertTrue(helper.getBlockState(placed).getValue(LeavesBlock.PERSISTENT),
                    "the player's leaf stays");
            helper.assertEntityNotPresent(EntityType.ITEM);
            helper.succeed();
        } finally {
            if (field != null) FarmWork.setForced(level, field, false);
        }
    }

    @GameTest(template = "empty9x9x9", skyAccess = true)
    public static void enclosingFellsThePasturesTreeButNotALeaflessPillar(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        ServerLevel level = helper.getLevel();
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        slab(helper, 2, 6, 4);
        helper.setBlock(new BlockPos(4, 5, 4), LEAF);
        trunk(helper, 4, 4, 4, Blocks.OAK_LOG.defaultBlockState());
        BlockPos placed = new BlockPos(3, 4, 4);
        helper.setBlock(placed, PLACED_LEAF);
        trunk(helper, 6, 2, 2, Blocks.SPRUCE_LOG.defaultBlockState());
        BlockPos low = helper.absolutePos(new BlockPos(1, 0, 1));
        BlockPos high = helper.absolutePos(new BlockPos(7, 0, 7));
        PastureWork.Pasture pasture = new PastureWork.Pasture(Math.min(low.getX(), high.getX()),
                Math.min(low.getZ(), high.getZ()), Math.max(low.getX(), high.getX()), Math.max(low.getZ(), high.getZ()));
        ServerPlayer owner = GameTestPlayers.survival(helper, "gzr-fell-pasture-mock").onGround();

        PastureWork.Enclosed done = PastureWork.enclose(level, data, pasture, owner);
        helper.assertTrue(done != null, "the owner may enclose");
        helper.assertValueEqual(done.blocked(), 0, "nothing blocks the line");
        for (int y = 1; y <= 4; y++) helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, y, 4));
        helper.assertValueEqual(count(data, Items.OAK_LOG), 4L, "every oak log goes to storage");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 5, 4));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 4, 2));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 4, 6));
        helper.assertTrue(helper.getBlockState(placed).getValue(LeavesBlock.PERSISTENT), "the player's leaf stays");
        helper.assertBlockPresent(Blocks.SPRUCE_LOG, new BlockPos(6, 1, 2));
        helper.assertBlockPresent(Blocks.SPRUCE_LOG, new BlockPos(6, 2, 2));
        helper.assertValueEqual(count(data, Items.SPRUCE_LOG), 0L, "a leafless pillar is not a tree");
        helper.assertEntityNotPresent(EntityType.ITEM);
        helper.succeed();
    }
}
