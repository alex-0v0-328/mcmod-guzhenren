package net.alex.guzhenren.item.gunext.tag;

import org.jetbrains.annotations.Nullable;

/**
 * 蛊虫的下属形态：设计表「下属形态」列的全部取值，是形态的稳定身份键，标签路径为 {@code type/<分类>[/<形态>]}。
 * <ul>
 *   <li>没有下属形态的分类只有一个同名取值（{@link #getSubForm} 为 {@code null}），路径与 {@link GuCategory} 相同。</li>
 *   <li>冷却公式（{@link Cooldown}）挂在这里而非形态模块：模块类会碰注册对象，纯单测读不到；设计表「N/A」与其他形态
 *       一律为 {@link Cooldown#NONE}。</li>
 *   <li>标签路径照抄设计表（{@code temp_}、{@code accel}、{@code gen}）；常量名按代码规范写全词。</li>
 * </ul>
 */

public enum GuType {

    //region Attack [攻伐类]
    MOON_BLADE(GuCategory.ATTACK, "moon_blade", Cooldown.seconds(0.5)),
    //endregion

    //region Defense [防御类]
    SHIELD(GuCategory.DEFENSE, "shield", Cooldown.ladder(30)),
    SKIN_HARDENING(GuCategory.DEFENSE, "skin_hardening", Cooldown.ladder(30)),
    //endregion

    //region Movement [移动类]
    CRASH(GuCategory.MOVEMENT, "crash", Cooldown.ladder(15)),
    //endregion

    //region Restore [恢复类]
    HEAL(GuCategory.RESTORE, "heal", Cooldown.NONE),
    SELF_RELIANCE(GuCategory.RESTORE, "self_reliance", Cooldown.seconds(60)),
    TIME_REWIND(GuCategory.RESTORE, "time_rewind", Cooldown.seconds(1)),
    TERRAIN(GuCategory.RESTORE, "terrain", Cooldown.seconds(1)),
    //endregion

    //region Effect [效果类]
    TEMPORARY_BEAST_STRENGTH(GuCategory.EFFECT, "temp_beast_strength", Cooldown.ladder(15)),
    TEMPORARY_STRENGTH(GuCategory.EFFECT, "temp_strength", Cooldown.ladder(15)),
    CRIT_BOOST(GuCategory.EFFECT, "crit_boost", Cooldown.ladder(15)),
    HARDSHIP_STRENGTH(GuCategory.EFFECT, "hardship_strength", Cooldown.seconds(60)),
    CHARGED_PUNCH(GuCategory.EFFECT, "charged_punch", Cooldown.ladder(15)),
    RANGED_PUNCH(GuCategory.EFFECT, "ranged_punch", Cooldown.ladder(15)),
    TIME_ACCELERATION(GuCategory.EFFECT, "time_accel", Cooldown.NONE),
    THOUGHT_GENERATION(GuCategory.EFFECT, "thought_gen", Cooldown.NONE),
    ESSENCE_REFINE(GuCategory.EFFECT, "essence_refine", Cooldown.seconds(1)),
    LIGHT(GuCategory.EFFECT, "light", Cooldown.seconds(1)),
    TEMPORARY_ZOMBIE(GuCategory.EFFECT, "temp_zombie", Cooldown.seconds(1)),
    //endregion

    //region Amplify [增幅类]
    AMPLIFY(GuCategory.AMPLIFY, null, Cooldown.seconds(1)),
    //endregion

    //region Carving marks [道痕蚀刻类]
    BEAST_STRENGTH(GuCategory.CARVING_MARKS, "beast_strength", Cooldown.NONE),
    HUMAN_STRENGTH(GuCategory.CARVING_MARKS, "human_strength", Cooldown.NONE),
    SKIN_ENHANCEMENT(GuCategory.CARVING_MARKS, "skin_enhancement", Cooldown.NONE),
    TENDON_ENHANCEMENT(GuCategory.CARVING_MARKS, "tendon_enhancement", Cooldown.NONE),
    BONE_ENHANCEMENT(GuCategory.CARVING_MARKS, "bone_enhancement", Cooldown.NONE),
    //endregion

    //region Resource [资源类]
    STORAGE(GuCategory.RESOURCE, "storage", Cooldown.seconds(1)),
    PRODUCE(GuCategory.RESOURCE, "produce", Cooldown.seconds(1)),
    //endregion

    //region Other forms [其他形态]
    HOPE(GuCategory.HOPE, null, Cooldown.NONE),
    SECOND_APERTURE(GuCategory.SECOND_APERTURE, null, Cooldown.NONE),
    LIFESPAN(GuCategory.LIFESPAN, null, Cooldown.NONE),
    RELICS(GuCategory.RELICS, null, Cooldown.NONE),
    GUTS(GuCategory.GUTS, null, Cooldown.NONE),
    STONE_APERTURE(GuCategory.STONE_APERTURE, null, Cooldown.NONE);
    //endregion

    private final GuCategory category;
    private final @Nullable String subForm;
    private final Cooldown cooldown;

    GuType(GuCategory category, @Nullable String subForm, Cooldown cooldown) {
        this.category = category;
        this.subForm = subForm;
        this.cooldown = cooldown;
    }

    public GuCategory getCategory() { return category; }

    public @Nullable String getSubForm() { return subForm; }

    public Cooldown getCooldown() { return cooldown; }

    public String getTagPath() {
        return subForm == null ? category.getTagPath() : category.getTagPath() + TagPaths.SEPARATOR + subForm;
    }

    public String getTranslationKey() { return TagPaths.toTranslationKey(getTagPath()); }
}
