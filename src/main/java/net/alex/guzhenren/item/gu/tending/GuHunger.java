package net.alex.guzhenren.item.gu.tending;

import java.util.List;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuRation;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 持续照顾型蛊[Tended Gu]的饱食[Hunger]密封接口：由 {@link GuProperties#buildHunger} 按蛊虫规格构造对应实现。
 * <ul>
 *   <li>包含四种实现：{@link DayBar} 按天数计饱食（当天次数用满才开下一天，不用不扣，天数归零后可透支，全部状态存
 *       {@link GuRation}）；{@link HungerBar} 按游戏日扣减饱食（灌注类与保质期类）；{@link RecoverBar} 用于如故蛊
 *       [As Before Gu]，随世界时钟自动回复满条而不按日扣减；{@link NoClock} 表示永不饥饿（如元老蛊[Primeval Elder Gu]、
 *       天元宝莲[Heavenly Essence Treasure Lotus Gu]、九叶生机草[Nine Leaf Vitality Grass]、更蛊[Watch Gu]与
 *       石窍蛊[Stone Aperture Gu]）。饱食条与回复条的点数存 {@link RefinedGuState#hunger()}。</li>
 *   <li>接口默认实现即 {@link NoClock}：不饿、不吃、不封顶、催动不缺不扣、无条；其余各条只覆写用得到的部分
 *       （{@link HungerBar} 催动也不扣）。</li>
 *   <li>⚠ {@link #feed} 是唯一的自动进食入口：扫描玩家背包全部槽位（含副手）补充饱食条，仅在条有空缺时触发；1 份食物
 *       补 1 点（天数条即 1 天），只吃补足缺口的份数，桶、瓶等容器归还；食物只补饱食、不治伤势（伤势归
 *       {@link GuHealth}），具体调用时机由 {@code TendedGuItem} 决定。</li>
 *   <li>蛊粮直供：背包吃完仍有空缺、且人在自己当主人的福地里时（{@code BlissfulLands#storageHere}；只在福地里、先背
 *       包，Alex 定），{@link Eater#feedFrom} 再从那块福地的库藏一次取一组，照背包规则吃，剩下的放回库藏；
 *       {@link #carriesFood} 在服务端同样算上库藏。</li>
 *   <li>⚠ {@link DayBar} 的「今天」取主世界 {@code dayTime} 日序号（同 {@code BodyService} 日钟，不随自身时间加速）；日
 *       切心跳（{@link #tickStarvation}）清掉过期的当天次数，所以提示行与物品条可直接读存值。透支上限不超过当天次数
 *       （{@code GuProperties.validate} 把关），1 份食物即可还清透支。</li>
 *   <li>物品条与杀招提示按 {@link #getLeft} / {@link #getCapacity} 画：天数条为「今日剩余 + 天数 × 当天次数」对「天数
 *       上限 × 当天次数」（Alex 定，首次催动只掉 1 次），透支时为空条。</li>
 *   <li>⚠ {@link RecoverBar} 参照 {@code LeafGrowth} 基于 {@code RECOVERED_AT} 时间戳惰性结
 *       算：{@link RecoverBar#getPoints} 仅做推算而不落盘，{@link RecoverBar#settle} 仅在真正长出至少 1 点时才写回组件
 *       （避免随身满条每秒反复写入），日时钟每次心跳也会同步结算随身回复条，最多滞后 1 秒。</li>
 *   <li>⚠ 满条状态下的时间戳按设计会逐渐过期：从满条状态扣减点数时必须立即调用 {@link RecoverBar#restart}（如
 *       {@code AsBeforeGuItem.performOwnUse}），否则下次结算会把旧时间差重新补回。</li>
 *   <li>灌注[Channel]类蛊按轮内进度逐点扣减饱食而非直接消耗真元，每轮对应 {@code perRound} 点饱食；
 *       {@link #getEssenceAboveHungerFloor} 将 {@link #CHANNEL_HUNGER_FLOOR} 之上的饱食点数按轮折算回真元上限，作为单步
 *       灌注的封顶值。</li>
 *   <li>{@link #isShortOfUse} 判断本次催动（含增幅倍数）是否付不起，作为强行催动[Forced Use]的判据；{@link #spendUse}
 *       负责实际扣量并返回是否属于强行扣减（后援蛊同样记 1 次）；付不起即强行，不弹确认（Alex 定）。</li>
 *   <li>⚠ 「饥饿」：{@link HungerBar} 指下次跨日扣量时将饿死（阈值为每日扣量 {@code perDay} 而非单顿食量）；
 *       {@link DayBar} 指正在透支，只在刚开始透支与透支用满两次提示（{@link #warning}）。</li>
 *   <li>本文件有意超过 300 行：密封接口与其四个 {@code record} 实现共用背包扫描与取食逻辑，并排维护可读性最佳。</li>
 * </ul>
 */

public sealed interface GuHunger {

    String MSG_HUNGRY = "guzhenren.item.gu.hungry";
    String MSG_OVERDRAWING = "guzhenren.item.gu.overdrawing";
    String MSG_OVERDRAWN = "guzhenren.item.gu.overdrawn";

    default void bind(ServerPlayer player, ItemStack stack) {}

    default boolean tickStarvation(ServerPlayer player, ItemStack stack, long days) { return false; }

    default boolean isHungry(ItemStack stack) { return false; }

    default void feed(TendedGuItem gu, ServerPlayer player, ItemStack stack) {}

    default int getEssenceAboveHungerFloor(ItemStack stack) { return Integer.MAX_VALUE; }

    default void billHungerForEssence(ItemStack stack, int from, int to) {}

    default boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) { return false; }

    default boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) { return false; }

    default int getOverdraft(ItemStack stack) { return 0; }

    /** 扣量并进食后要发的聊天提示键；{@code owedBefore} 为扣量前的透支次数。 */
    default @Nullable String warning(ItemStack stack, int owedBefore) { return isHungry(stack) ? MSG_HUNGRY : null; }

    /** 条上的剩余量；无条为 0。 */
    default int getLeft(ItemStack stack) { return 0; }

    /** 条的满量；无条为 0。 */
    default int getCapacity() { return 0; }

    default boolean isBarVisible(ItemStack stack) { return getLeft(stack) < getCapacity(); }

    default float getBarFraction(ItemStack stack) {
        return getCapacity() <= 0 ? 0.0F : Math.min(1.0F, getLeft(stack) / (float) getCapacity());
    }

    //region the bag [背包]
    default boolean carriesFood(TendedGuItem gu, Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (gu.getGuProperties().eats(inventory.getItem(slot))) return true;
        }
        BlissfulStorage storage = player instanceof ServerPlayer server ? BlissfulLands.storageHere(server) : null;
        return storage != null && !storage.first(food -> gu.getGuProperties().eats(food)).isEmpty();
    }

    /** 能吃食物的饱食条：{@code room} 为还能吃下的份数，{@code gain} 记入吃下的份数。 */
    sealed interface Eater extends GuHunger permits DayBar, HungerBar {

        int room(ItemStack stack);

        void gain(ItemStack stack, int points);

        @Override
        default void feed(TendedGuItem gu, ServerPlayer player, ItemStack stack) {
            if (room(stack) <= 0) return;

            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                eat(gu, player, stack, inventory.getItem(slot));
            }
            BlissfulStorage storage = BlissfulLands.storageHere(player);
            if (storage != null) feedFrom(gu, player, stack, storage);
        }

        default void feedFrom(TendedGuItem gu, ServerPlayer player, ItemStack stack, BlissfulStorage storage) {
            while (room(stack) > 0) {
                int index = foodIndex(gu, storage);
                if (index < 0) return;

                ItemStack food = storage.extract(index, Integer.MAX_VALUE);
                int before = food.getCount();
                eat(gu, player, stack, food);
                boolean ate = food.getCount() < before;
                if (!food.isEmpty()) storage.insert(food);
                if (!ate) return;
            }
        }

        private void eat(TendedGuItem gu, ServerPlayer player, ItemStack stack, ItemStack food) {
            int eaten = Math.min(food.getCount(), room(stack));
            if (eaten <= 0 || !gu.getGuProperties().eats(food)) return;

            if (!player.getAbilities().instabuild) {
                giveBackContainers(player, food, eaten);
                food.shrink(eaten);
            }
            gain(stack, eaten);
        }

        private static void giveBackContainers(ServerPlayer player, ItemStack food, int eaten) {
            if (!food.hasCraftingRemainingItem()) return;

            ItemStack empties = food.getCraftingRemainingItem().copyWithCount(eaten);
            if (!player.getInventory().add(empties)) player.drop(empties, false);
        }

        private static int foodIndex(TendedGuItem gu, BlissfulStorage storage) {
            List<BlissfulStorage.Entry> entries = storage.entries();
            for (int i = 0; i < entries.size(); i++) {
                if (gu.getGuProperties().eats(entries.get(i).key())) return i;
            }
            return -1;
        }
    }
    //endregion

    //region the day bar [天数条]
    record DayBar(int max, int perDay, int maxOverdraft) implements Eater {

        public static GuRation getRation(ItemStack stack) {
            return stack.getOrDefault(ModDataComponents.GU_RATION, GuRation.NONE);
        }

        private static void setRation(ItemStack stack, GuRation ration) {
            if (ration.equals(GuRation.NONE)) {
                stack.remove(ModDataComponents.GU_RATION);
                return;
            }
            stack.set(ModDataComponents.GU_RATION, ration);
        }

        public int getDays(ItemStack stack) { return getRation(stack).days(); }

        @Override
        public void bind(ServerPlayer player, ItemStack stack) { setRation(stack, GuRation.NONE.withDays(max)); }

        @Override
        public boolean tickStarvation(ServerPlayer player, ItemStack stack, long days) {
            GuRation ration = getRation(stack);
            if (days > 0L && ration.openDay() != today(player)) setRation(stack, ration.withoutToday());
            return false;
        }

        @Override
        public boolean isHungry(ItemStack stack) { return getOverdraft(stack) > 0; }

        @Override
        public int room(ItemStack stack) { return (getOverdraft(stack) > 0 ? 1 : 0) + max - getDays(stack); }

        @Override
        public void gain(ItemStack stack, int points) {
            GuRation ration = getRation(stack);
            int days = points;
            if (ration.overdraft() > 0) {
                ration = ration.withOverdraft(0);
                days--;
            }
            setRation(stack, ration.withDays(Math.min(max, ration.days() + Math.max(0, days))));
        }

        @Override
        public boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) {
            GuRation ration = getRation(stack);
            long coverable = ration.usesLeftOn(today(player)) + (long) ration.days() * perDay
                    + Math.max(0, maxOverdraft - ration.overdraft());
            return coverable < multiplier;
        }

        @Override
        public boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) {
            boolean forced = isShortOfUse(player, stack, multiplier);
            long today = today(player);
            GuRation ration = getRation(stack);
            for (int i = 0; i < multiplier; i++) {
                int left = ration.usesLeftOn(today);
                if (left > 0) {
                    ration = ration.withToday(today, left - 1);
                } else if (ration.days() > 0) {
                    ration = ration.withDays(ration.days() - 1).withToday(today, perDay - 1);
                } else {
                    ration = ration.withOverdraft(Math.min(maxOverdraft, ration.overdraft() + 1));
                }
            }
            setRation(stack, ration);
            return forced;
        }

        @Override
        public int getOverdraft(ItemStack stack) { return getRation(stack).overdraft(); }

        @Override
        public @Nullable String warning(ItemStack stack, int owedBefore) {
            int owed = getOverdraft(stack);
            if (owed >= maxOverdraft && owedBefore < maxOverdraft) return MSG_OVERDRAWN;
            return owed > 0 && owedBefore == 0 ? MSG_OVERDRAWING : null;
        }

        /** 提示行里「今日」已用次数：只认存值，过期的当天次数已由日切心跳清掉。 */
        public int getUsedToday(ItemStack stack) {
            GuRation ration = getRation(stack);
            return ration.openDay() == GuRation.NO_DAY ? 0 : perDay - ration.usesLeft();
        }

        @Override
        public int getLeft(ItemStack stack) {
            GuRation ration = getRation(stack);
            return ration.usesLeft() + ration.days() * perDay;
        }

        @Override
        public int getCapacity() { return max * perDay; }

        private static long today(ServerPlayer player) { return player.server.overworld().getDayTime() / Ticks.DAY; }
    }
    //endregion

    //region the hunger bar [饱食条]
    record HungerBar(int max, int essencePerRound, int perRound, int perDay) implements Eater {

        private void setHunger(ItemStack stack, int value) { storeBar(stack, value, max); }

        private int getHunger(ItemStack stack) { return TendedGuItem.getState(stack).hunger(); }

        @Override
        public void bind(ServerPlayer player, ItemStack stack) { setHunger(stack, max); }

        @Override
        public boolean tickStarvation(ServerPlayer player, ItemStack stack, long days) {
            if (days <= 0L) return false;

            int left = getHunger(stack) - (int) Math.min(days * perDay, max);
            if (left > 0) {
                setHunger(stack, left);
                return false;
            }
            setHunger(stack, 0);
            return !player.getAbilities().instabuild;
        }

        @Override
        public boolean isHungry(ItemStack stack) { return getHunger(stack) <= perDay; }

        @Override
        public int room(ItemStack stack) { return max - getHunger(stack); }

        @Override
        public void gain(ItemStack stack, int points) { setHunger(stack, getHunger(stack) + points); }

        @Override
        public int getEssenceAboveHungerFloor(ItemStack stack) {
            return Math.max(0, getHunger(stack) - CHANNEL_HUNGER_FLOOR) * (essencePerRound / perRound);
        }

        @Override
        public void billHungerForEssence(ItemStack stack, int from, int to) {
            setHunger(stack, getHunger(stack) - (getRoundPoints(to) - getRoundPoints(from)));
        }

        private int getRoundPoints(int invested) { return (int) ((long) invested * perRound / essencePerRound); }

        @Override
        public int getLeft(ItemStack stack) { return getHunger(stack); }

        @Override
        public int getCapacity() { return max; }
    }
    //endregion

    //region the recover bar [回复条]
    record RecoverBar(int max, int ticksPerPoint, int perUse) implements GuHunger {

        private void setPoints(ItemStack stack, int value) { storeBar(stack, value, max); }

        public int getPoints(ItemStack stack) { return TendedGuItem.getState(stack).hunger(); }

        public int getPoints(ItemStack stack, long now) {
            Long stamp = stack.get(ModDataComponents.RECOVERED_AT);
            int points = getPoints(stack);
            if (stamp == null || now < stamp || points >= max) return points;
            return (int) Math.min(max, points + (now - stamp) / ticksPerPoint);
        }

        public int getTicksToNextPoint(ItemStack stack, long now) {
            Long stamp = stack.get(ModDataComponents.RECOVERED_AT);
            if (getPoints(stack, now) >= max) return 0;
            if (stamp == null || now < stamp) return ticksPerPoint;
            return (int) (ticksPerPoint - (now - stamp) % ticksPerPoint);
        }

        public void settle(ItemStack stack, long now) {
            Long stamp = stack.get(ModDataComponents.RECOVERED_AT);
            if (stamp == null || now < stamp) {
                stack.set(ModDataComponents.RECOVERED_AT, now);
                return;
            }
            int points = getPoints(stack);
            if (points >= max) return;

            long grown = (now - stamp) / ticksPerPoint;
            if (grown <= 0L) return;

            if (points + grown >= max) {
                setPoints(stack, max);
                stack.set(ModDataComponents.RECOVERED_AT, now);
                return;
            }
            setPoints(stack, points + (int) grown);
            stack.set(ModDataComponents.RECOVERED_AT, stamp + grown * ticksPerPoint);
        }

        public void restart(ItemStack stack, long now) {
            stack.set(ModDataComponents.RECOVERED_AT, now);
        }

        @Override
        public void bind(ServerPlayer player, ItemStack stack) {
            setPoints(stack, max);
            restart(stack, player.level().getGameTime());
        }

        @Override
        public boolean tickStarvation(ServerPlayer player, ItemStack stack, long days) {
            settle(stack, player.level().getGameTime());
            return false;
        }

        @Override
        public boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) {
            return getPoints(stack) < perUse;
        }

        @Override
        public boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) {
            boolean forced = isShortOfUse(player, stack, multiplier);
            setPoints(stack, getPoints(stack) - perUse);
            return forced;
        }

        @Override
        public int getLeft(ItemStack stack) { return getPoints(stack); }

        @Override
        public int getCapacity() { return max; }
    }
    //endregion

    record NoClock() implements GuHunger {}

    int HUNGRY_THRESHOLD = 1;
    int CHANNEL_HUNGER_FLOOR = HUNGRY_THRESHOLD + 1;

    private static void storeBar(ItemStack stack, int value, int max) {
        RefinedGuState state = TendedGuItem.getState(stack);
        stack.set(ModDataComponents.REFINED_GU_STATE, state.withHunger(Mth.clamp(value, 0, max)));
    }
}
