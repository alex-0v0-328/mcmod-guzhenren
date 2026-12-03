package net.alex.guzhenren.refinement;

import net.alex.guzhenren.refinement.recipe.GuRecipe;
import net.alex.guzhenren.refinement.recipe.GuRecipeInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.SimpleContainerData;

/**
 * 供 {@code gametest} 包的仪式测试驱动包内可见的 {@link RefinementRitual}：自带输入、供给、产出三个容器，不经菜单与时钟，
 * 逐刻推进到结算。
 */

public final class RefinementRitualProbe {

    private static final int RUN_LIMIT = 10_000;
    public final SimpleContainer input = new SimpleContainer(GuRecipe.INPUT_SIZE);
    public final SimpleContainer supply = new SimpleContainer(1);
    public final SimpleContainer output = new SimpleContainer(RefinementMenu.OUTPUT_SIZE);
    private final RefinementRitual ritual = new RefinementRitual(input, supply, output, new SimpleContainerData(10),
            () -> {});

    public boolean isRunning() { return ritual.isRunning(); }

    public boolean start(GuRecipe recipe) {
        int[] taken = recipe.claim(GuRecipeInput.of(input));
        if (taken == null) return false;

        ritual.start(recipe, taken);
        return true;
    }

    public void advance(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks && ritual.isRunning(); tick++) ritual.advance(player);
    }

    public void runToEnd(ServerPlayer player) { advance(player, RUN_LIMIT); }
}
