package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import org.jetbrains.annotations.Nullable;

/**
 * 无需喂养与一次性养蛊的饱食度规则：不记饱食度，物品栈上没有饱食度组件，引擎读到的是 {@code null}，本规则只为分派
 * 完整而在；各方法一律放行、原样返回、不饿死、不进食、不提示，物品条为空。
 */

public final class NoUpkeep implements UpkeepRule {

    public static final NoUpkeep INSTANCE = new NoUpkeep();

    private NoUpkeep() {}

    @Override
    public GuSatiety full(Rank rank) { return GuSatiety.EMPTY; }

    @Override
    public int getUsesLeftOn(GuSatiety satiety, long today) { return 0; }

    @Override
    public boolean canSpend(GuSatiety satiety, long today) { return true; }

    @Override
    public GuSatiety spend(GuSatiety satiety, long today) { return satiety; }

    @Override
    public boolean isStarved(GuSatiety satiety) { return false; }

    @Override
    public GuSatiety turnDay(GuSatiety satiety, long today) { return satiety; }

    @Override
    public int getRoom(GuSatiety satiety, Rank rank) { return 0; }

    @Override
    public GuSatiety feed(GuSatiety satiety, Rank rank, int shares) { return satiety; }

    @Override
    public boolean wantsMeal(GuSatiety satiety) { return false; }

    @Override
    public @Nullable Notice getNotice(GuSatiety before, GuSatiety taken, GuSatiety fed) { return null; }

    @Override
    public boolean isOverdraftOnly(GuSatiety satiety, long today) { return false; }

    @Override
    public float getBarFraction(GuSatiety satiety, Rank rank, long today) { return 0.0F; }
}
