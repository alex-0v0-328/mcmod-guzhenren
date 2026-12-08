package net.alex.guzhenren.gametest;

import java.util.List;
import java.util.function.Consumer;
import net.alex.guzhenren.entity.beast.ChargerEntity;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * 牛与象共用的冲撞型野兽场景：反击性情与死亡周期同走 {@link ChargerEntity}，各物种逐个跑，失败信息带物种名。
 * <ul>
 *   <li>{@link #alertsThenChasesOnlyItsAttacker} 由调用方摆好攻击者与旁观者，在第
 *       {@code ALERT_ACTION_TICKS + 2} tick 收尾。</li>
 *   <li>{@link #holdsDeathAndDropsOnce} 只验经验与死亡时序，物品种类与数量交 {@code loot} 断言；在第
 *       {@code DEATH_REMOVE_TICK + 4} tick 收尾。</li>
 * </ul>
 */

final class GameTestChargers {

    private GameTestChargers() {}

    /** {@code attacker} 打一下：立即锁定并警戒，警戒播完仍只盯攻击者，不转向旁边的 {@code bystander}。 */
    static void alertsThenChasesOnlyItsAttacker(GameTestHelper helper, ChargerEntity charger, ServerPlayer attacker,
                                                ServerPlayer bystander, String name) {
        helper.assertTrue(charger.hurt(helper.getLevel().damageSources().playerAttack(attacker), 1.0F),
                name + " did not accept damage");
        helper.assertTrue(charger.getTarget() == attacker, name + " did not target its attacker");
        helper.assertValueEqual(charger.getAction(), ChargerEntity.Action.ALERT,
                "a first hit on " + name + " did not play the alert");
        helper.runAtTickTime(ChargerEntity.ALERT_ACTION_TICKS + 2L, () -> {
            helper.assertTrue(charger.getTarget() == attacker, name + " lost its attacker after the alert");
            helper.assertTrue(charger.getTarget() != bystander, name + " turned on a bystander");
            helper.assertTrue(charger.getAction() != ChargerEntity.Action.ALERT, name + "'s alert did not end");
            helper.succeed();
        });
    }

    /** {@code killer} 一击致死：进入死亡并掉经验，物品交 {@code loot} 断言；停留到第 32 tick 后移除，此后不再掉落。 */
    static void holdsDeathAndDropsOnce(GameTestHelper helper, ChargerEntity charger, ServerPlayer killer, String name,
                                       Consumer<List<Entity>> loot) {
        List<Entity> drops = GameTestWorld.entitiesAddedBy(helper,
                () -> charger.hurt(helper.getLevel().damageSources().playerAttack(killer), Float.MAX_VALUE));
        helper.assertValueEqual(charger.getAction(), ChargerEntity.Action.DEATH,
                "lethal damage did not put " + name + " into death");
        loot.accept(drops);
        helper.assertTrue(drops.stream().anyMatch(entity -> entity instanceof ExperienceOrb),
                name + " dropped no experience");
        GameTestWorld.Drops later = GameTestWorld.recordDrops(helper, charger.getBoundingBox().inflate(0.5D));
        helper.runAtTickTime(ChargerEntity.DEATH_REMOVE_TICK - 4L, () -> {
            helper.assertTrue(!charger.isRemoved(), name + " was removed before death tick 32");
            helper.assertValueEqual(charger.getAction(), ChargerEntity.Action.DEATH, name + "'s death was interrupted");
        });
        helper.runAtTickTime(ChargerEntity.DEATH_REMOVE_TICK + 4L, () -> {
            helper.assertTrue(charger.isRemoved(), name + " remained after death tick 32");
            later.stop().run();
            helper.assertTrue(later.joined().stream().noneMatch(entity -> entity instanceof ExperienceOrb
                    || entity instanceof ItemEntity), name + "'s loot was duplicated after the death animation");
            helper.succeed();
        });
    }
}
