package net.alex.guzhenren.item.gu.tending;

import io.netty.buffer.Unpooled;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.item.gu.GuCooldowns;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 需照顾蛊[Tended Gu]物品栈上唯一冷却与蛊虫饱食度的真实注册表接线。
 * <ul>
 *   <li>原版冷却镜像 {@link GuCooldowns#mirror}：空着时按剩余刻数补写并挡满整段（以炼化后保护的 10 tick 为例），绝不缩
 *       短更长的原版冷却，剩余 0 刻不写。</li>
 *   <li>{@code GU_SATIETY} 与冷却到期刻 {@code COOLDOWN_UNTIL} 随物品栈经存档编解码（NBT）与网络编解码往返不变，重登、
 *       换容器后冷却仍以时间戳为准。时间戳算术见 {@code GuCooldownsTest}，真实重登见 {@code GuBehaviorGameTests}。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TendedGuItemGameTests {
    private static final int WINDOW = TendedGuItem.REFINE_COOLDOWN_TICKS;
    private static final long UNTIL = 123_456L;

    private TendedGuItemGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void theMirrorBlocksTheWholeWindowLeft(GameTestHelper helper) {
        ItemCooldowns cooldowns = new ItemCooldowns();

        GuCooldowns.mirror(cooldowns, Items.AIR, WINDOW);

        assertTrue(cooldowns.isOnCooldown(Items.AIR));
        for (int tick = 1; tick < WINDOW; tick++) {
            cooldowns.tick();
            assertTrue(cooldowns.isOnCooldown(Items.AIR), "usable again at tick " + tick);
        }
        cooldowns.tick();
        assertFalse(cooldowns.isOnCooldown(Items.AIR), "still cooling past the 10 ticks");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theMirrorNeverShortensALongerCooldown(GameTestHelper helper) {
        ItemCooldowns cooldowns = new ItemCooldowns();
        cooldowns.addCooldown(Items.AIR, 120 * Ticks.SECOND);

        GuCooldowns.mirror(cooldowns, Items.AIR, WINDOW);

        for (int tick = 0; tick < 2 * WINDOW; tick++) {
            cooldowns.tick();
            assertTrue(cooldowns.isOnCooldown(Items.AIR), "long cooldown was shortened at tick " + tick);
        }
        ItemCooldowns idle = new ItemCooldowns();
        GuCooldowns.mirror(idle, Items.AIR, 0);
        assertFalse(idle.isOnCooldown(Items.AIR), "a cooldown with nothing left was mirrored");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void satietyAndTheCooldownStampSurviveTheSave(GameTestHelper helper) {
        ItemStack stack = tendedStack();
        RegistryAccess access = helper.getLevel().registryAccess();

        Tag saved = ItemStack.CODEC.encodeStart(access.createSerializationContext(NbtOps.INSTANCE), stack)
                .getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(access.createSerializationContext(NbtOps.INSTANCE), saved)
                .getOrThrow();

        assertTrue(ItemStack.isSameItemSameComponents(stack, loaded), "the save changed a component");
        assertEquals(new GuSatiety(1, 42L, 3, 2, 1), loaded.get(ModDataComponents.GU_SATIETY));
        assertEquals(Long.valueOf(UNTIL), loaded.get(ModDataComponents.COOLDOWN_UNTIL));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void satietyAndTheCooldownStampSurviveThePacket(GameTestHelper helper) {
        ItemStack stack = tendedStack();
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, stack);
            ItemStack received = ItemStack.STREAM_CODEC.decode(buffer);

            assertTrue(ItemStack.isSameItemSameComponents(stack, received), "the packet changed a component");
            assertEquals(new GuSatiety(1, 42L, 3, 2, 1), received.get(ModDataComponents.GU_SATIETY));
            assertEquals(Long.valueOf(UNTIL), received.get(ModDataComponents.COOLDOWN_UNTIL));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    // A refined Flower Boar Gu one day into its store, two overdrafts left, one hungry day counted and a stamp set.
    private static ItemStack tendedStack() {
        TendedGuItem gu = (TendedGuItem) ModItems.FLOWER_BOAR_GU_1.get();
        ItemStack stack = new ItemStack(gu);
        stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, gu.getRefineCost(), 0));
        stack.set(ModDataComponents.GU_SATIETY, new GuSatiety(1, 42L, 3, 2, 1));
        stack.set(ModDataComponents.COOLDOWN_UNTIL, UNTIL);
        return stack;
    }
}
