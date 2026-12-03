package net.alex.guzhenren.item.gu.tending;

import java.util.List;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuDailyUses;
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
 * 持续照顾型蛊[Tended Gu]的饱食[Hunger]密封接口：由 {@link GuProperties#getHunger} 持有蛊虫规格的唯一实现；没有哪种
 * 实现会饿死蛊虫（Alex 定），付不起只会强行催动[Forced Use]或拒绝灌注。
 * <ul>
 *   <li>包含四种实现：{@link DayBar} 按天数计饱食（当天次数用满才开下一天，不用不扣，天数归零后可透支，全部状态存
 *       {@link GuRation}）；{@link HungerBar} 仅用于道痕蚀刻类，满条够半轮，按轮内进度逐点扣、闲置不掉（点数存
 *       {@link RefinedGuState#hunger()}）；{@link DailyBar} 用于如故蛊[As Before Gu]，不吃食、每天刷新次数，透支罚之后
 *       几天的次数（状态存 {@link GuDailyUses}）；{@link NoClock} 表示没有饱食条（如元老蛊[Primeval Elder Gu]、天元宝莲
 *       [Heavenly Essence Treasure Lotus Gu]、更蛊[Watch Gu]、石窍蛊[Stone Aperture Gu]与随意蛊、恶念蛊等一次性用完
 *       的蛊）。</li>
 *   <li>接口默认实现即 {@link NoClock}：不吃、不封顶、催动不缺不扣、无条；其余各条只覆写用得到的部分
 *       （{@link HungerBar} 催动也不扣）。</li>
 *   <li>⚠ {@link #feed} 是唯一的自动进食入口：扫描玩家背包全部槽位（含副手）补充饱食条，仅在条有空缺时触发；1 份食物
 *       补 1 点（天数条即 1 天），只吃补足缺口的份数，桶、瓶等容器归还；食物只补饱食、不治伤势（伤势归
 *       {@link GuHealth}），具体调用时机由 {@code TendedGuItem} 决定；{@link DailyBar} 借这一入口在催动前结算日
 *       切。</li>
 *   <li>蛊粮直供：背包吃完仍有空缺、且人在自己当主人的福地里时（{@code BlissfulLands#storageHere}；只在福地里、先背
 *       包，Alex 定），{@link Eater#feedFrom} 再从那块福地的库藏一次取一组，照背包规则吃，剩下的放回库藏；
 *       {@link #carriesFood} 在服务端同样算上库藏。</li>
 *   <li>⚠ {@link DayBar} 与 {@link DailyBar} 的「今天」取主世界 {@code dayTime} 日序号（同 {@code BodyService} 日钟，不
 *       随自身时间加速）；日切心跳（{@link #tickDay}）清掉过期的当天次数与过了罚期的透支，所以随身与空窍里的蛊的提示行
 *       与物品条可直接读存值（箱子里的蛊显示旧值，催动前 {@link #feed} 会先结算）。天数条透支上限不超过当天次数
 *       （{@code GuProperties.validate} 把关），1 份食物即可还清透支。</li>
 *   <li>物品条与杀招提示按 {@link #getLeft} / {@link #getCapacity} 画：天数条为「今日剩余 + 天数 × 当天次数」对「天数
 *       上限 × 当天次数」（Alex 定，首次催动只掉 1 次），每日次数条为当天剩余对每天次数，透支时为空条。</li>
 *   <li>灌注[Channel]类蛊按轮内进度逐点扣减饱食而非直接消耗真元，每轮对应 {@code perRound} 点饱食；
 *       {@link #getEssenceCoveredByHunger} 将剩余饱食点数按轮折算回真元上限，作为单步灌注的封顶值，条空即停。</li>
 *   <li>{@link #isShortOfUse} 判断本次催动（含增幅倍数）是否付不起，作为强行催动的判据；{@link #spendUse} 负责实际扣量
 *       并返回是否属于强行扣减（后援蛊同样记 1 次）；付不起即强行，不弹确认（Alex 定）；天数条与每日次数条的扣量顺序只
 *       写在纯方法 {@code coverable} / {@code spent} 里，两者都只读写组件一次。</li>
 *   <li>透支提示只在刚开始透支与透支用满两次发出（{@link #warning}）。</li>
 *   <li>本文件有意超过 300 行：密封接口与其四个 {@code record} 实现共用背包扫描与取食逻辑，并排维护可读性最佳。</li>
 * </ul>
 */

public sealed interface GuHunger {

    String MSG_OVERDRAWING = "guzhenren.item.gu.overdrawing";
    String MSG_OVERDRAWING_TODAY = "guzhenren.item.gu.overdrawing_today";
    String MSG_OVERDRAWN = "guzhenren.item.gu.overdrawn";

    default void bind(ServerPlayer player, ItemStack stack) {}

    default void tickDay(ServerPlayer player, ItemStack stack, long days) {}

    default void feed(TendedGuItem gu, ServerPlayer player, ItemStack stack) {}

    default int getEssenceCoveredByHunger(ItemStack stack) { return Integer.MAX_VALUE; }

    default void billHungerForEssence(ItemStack stack, int from, int to) {}

    default boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) { return false; }

    default boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) { return false; }

    default int getOverdraft(ItemStack stack) { return 0; }

    /** 扣量并进食后要发的聊天提示键；{@code owedBefore} 为扣量前的透支次数。 */
    default @Nullable String warning(ItemStack stack, int owedBefore) { return null; }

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
        public void tickDay(ServerPlayer player, ItemStack stack, long days) {
            GuRation ration = getRation(stack);
            if (days > 0L && ration.openDay() != today(player)) setRation(stack, ration.withoutToday());
        }

        @Override
        public int room(ItemStack stack) {
            GuRation ration = getRation(stack);
            return (ration.overdraft() > 0 ? 1 : 0) + max - ration.days();
        }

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
            return coverable(getRation(stack), today(player)) < multiplier;
        }

        @Override
        public boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) {
            long today = today(player);
            GuRation ration = getRation(stack);
            setRation(stack, spent(ration, today, multiplier));
            return coverable(ration, today) < multiplier;
        }

        long coverable(GuRation ration, long today) {
            return ration.usesLeftOn(today) + (long) ration.days() * perDay
                    + Math.max(0, maxOverdraft - ration.overdraft());
        }

        GuRation spent(GuRation ration, long today, int uses) {
            for (int i = 0; i < uses; i++) {
                int left = ration.usesLeftOn(today);
                if (left > 0) {
                    ration = ration.withToday(today, left - 1);
                } else if (ration.days() > 0) {
                    ration = ration.withDays(ration.days() - 1).withToday(today, perDay - 1);
                } else {
                    ration = ration.withOverdraft(Math.min(maxOverdraft, ration.overdraft() + 1));
                }
            }
            return ration;
        }

        @Override
        public int getOverdraft(ItemStack stack) { return getRation(stack).overdraft(); }

        @Override
        public @Nullable String warning(ItemStack stack, int owedBefore) {
            return overdraftWarning(getOverdraft(stack), owedBefore, maxOverdraft, MSG_OVERDRAWING);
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
    }
    //endregion

    //region the hunger bar [饱食条]
    record HungerBar(int max, int essencePerRound, int perRound) implements Eater {

        private void setHunger(ItemStack stack, int value) {
            RefinedGuState state = TendedGuItem.getState(stack);
            stack.set(ModDataComponents.REFINED_GU_STATE, state.withHunger(Mth.clamp(value, 0, max)));
        }

        private int getHunger(ItemStack stack) { return TendedGuItem.getState(stack).hunger(); }

        @Override
        public void bind(ServerPlayer player, ItemStack stack) { setHunger(stack, max); }

        @Override
        public int room(ItemStack stack) { return max - getHunger(stack); }

        @Override
        public void gain(ItemStack stack, int points) { setHunger(stack, getHunger(stack) + points); }

        @Override
        public int getEssenceCoveredByHunger(ItemStack stack) {
            return getHunger(stack) * (essencePerRound / perRound);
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

    //region the daily bar [每日次数条]
    record DailyBar(int perDay, int maxOverdraft, int penaltyDays) implements GuHunger {

        public static GuDailyUses getUses(ItemStack stack) {
            return stack.getOrDefault(ModDataComponents.GU_DAILY_USES, GuDailyUses.NONE);
        }

        private static void setUses(ItemStack stack, GuDailyUses uses) {
            stack.set(ModDataComponents.GU_DAILY_USES, uses);
        }

        /** 每笔透支各过罚期即清，再按今天开天：可用次数为每天次数减去此前几天仍在罚期内的透支笔数。 */
        GuDailyUses settled(GuDailyUses uses, long today) {
            uses = uses.withoutDebtsBefore(today - penaltyDays);
            if (uses.day() == today) return uses;

            return uses.opened(today, Math.max(0, perDay - uses.debtsBefore(today)));
        }

        private void settle(ServerPlayer player, ItemStack stack) {
            GuDailyUses uses = getUses(stack);
            GuDailyUses settled = settled(uses, today(player));
            if (!settled.equals(uses)) setUses(stack, settled);
        }

        @Override
        public void bind(ServerPlayer player, ItemStack stack) {
            setUses(stack, settled(GuDailyUses.NONE, today(player)));
        }

        @Override
        public void tickDay(ServerPlayer player, ItemStack stack, long days) {
            if (days > 0L) settle(player, stack);
        }

        @Override
        public void feed(TendedGuItem gu, ServerPlayer player, ItemStack stack) { settle(player, stack); }

        @Override
        public boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) {
            return coverable(getUses(stack), today(player)) < multiplier;
        }

        @Override
        public boolean spendUse(ServerPlayer player, ItemStack stack, int multiplier) {
            long today = today(player);
            GuDailyUses uses = getUses(stack);
            setUses(stack, spent(uses, today, multiplier));
            return coverable(uses, today) < multiplier;
        }

        long coverable(GuDailyUses uses, long today) {
            GuDailyUses settled = settled(uses, today);
            return settled.left() + Math.max(0, maxOverdraft - settled.overdraft());
        }

        GuDailyUses spent(GuDailyUses uses, long today, int count) {
            GuDailyUses spent = settled(uses, today);
            for (int i = 0; i < count; i++) {
                spent = spent.left() > 0
                        ? spent.withLeft(spent.left() - 1)
                        : spent.overdraft() < maxOverdraft ? spent.overdrawn(today) : spent;
            }
            return spent;
        }

        @Override
        public int getOverdraft(ItemStack stack) { return getUses(stack).overdraft(); }

        @Override
        public @Nullable String warning(ItemStack stack, int owedBefore) {
            return overdraftWarning(getOverdraft(stack), owedBefore, maxOverdraft, MSG_OVERDRAWING_TODAY);
        }

        @Override
        public int getLeft(ItemStack stack) {
            GuDailyUses uses = getUses(stack);
            return uses.day() == GuDailyUses.NO_DAY ? perDay : uses.left();
        }

        @Override
        public int getCapacity() { return perDay; }
    }
    //endregion

    record NoClock() implements GuHunger {}

    private static @Nullable String overdraftWarning(int owed, int owedBefore, int maxOverdraft, String starting) {
        if (owed >= maxOverdraft && owedBefore < maxOverdraft) return MSG_OVERDRAWN;
        return owed > 0 && owedBefore == 0 ? starting : null;
    }

    private static long today(ServerPlayer player) { return player.server.overworld().getDayTime() / Ticks.DAY; }
}
