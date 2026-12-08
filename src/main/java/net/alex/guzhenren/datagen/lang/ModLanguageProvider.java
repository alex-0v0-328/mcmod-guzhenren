package net.alex.guzhenren.datagen.lang;

import java.util.Locale;
import java.util.Objects;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.NamedEnum;
import net.alex.guzhenren.core.Refusals;
import net.alex.guzhenren.gameplay.aperture.ApertureStatus;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Region;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.gameplay.aperture.Talent;
import net.alex.guzhenren.gameplay.aperture.Title;
import net.alex.guzhenren.gameplay.body.Appendage;
import net.alex.guzhenren.gameplay.body.BodyPart;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.ExtremePhysique;
import net.alex.guzhenren.gameplay.body.Flesh;
import net.alex.guzhenren.gameplay.body.Injury;
import net.alex.guzhenren.gameplay.body.Organ;
import net.alex.guzhenren.gameplay.body.Physique;
import net.alex.guzhenren.gameplay.body.Race;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.mind.Brilliance;
import net.alex.guzhenren.gameplay.mind.MindPoolType;
import net.alex.guzhenren.gameplay.mind.ThoughtTag;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuAttainment;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffectCategory;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BeastStrengthFamily;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.gameplay.soul.SoulTier;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.builder.EffectRegistrar;
import net.alex.guzhenren.registry.builder.ItemRegistrar;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 主模组简、繁中文翻译表的统一数据生成器；游戏内文本只有中文，英文只留在翻译键、注册 ID 与类名里。
 * <ul>
 *   <li>每种 {@link Language} 各自实例化运行一次并输出对应语言文件，确保各语言翻译键集合严格对齐：{@code en_us} 与
 *       {@code zh_cn} 写出同一份简体文本（原版只回退到 {@code en_us}，非中文客户端由此显示简体），{@code zh_tw} 与
 *       {@code zh_hk} 写出同一份繁体文本。</li>
 *   <li>方块、实体与领域枚举（{@link NamedEnum}）均通过注册对象或枚举常量生成翻译键，避免改名后残留悬空键；物品译名由
 *       {@link #addDeclaredItemKeys} 从 {@link ItemRegistrar} 注册链、状态效果名称与描述由 {@link #addEffectKeys} 从
 *       {@link EffectRegistrar} 注册链统一提取，无对应方块物品的纯方块则通过 {@code addBlock} 补充（元泉[Spirit Spring]
 *       与纯水的方块翻译键同时供同名流体类型复用）。</li>
 *   <li>繁体中文默认由简体列经 {@link TraditionalGlyphs#convert} 自动转换字形，仅在两岸用词不同（如「服务器」与「伺服
 *       器」）时才显式传入第三列繁体文本。</li>
 *   <li>有意超过 500 行：全模组翻译词条按功能分区集中排布在一张对齐表中，一行对应一个翻译键。</li>
 *   <li>所有写入都经重写的 {@link #add(String, String)} 按语言取简体或繁体，父类的 {@code addBlock} 等便捷方法因此同
 *       样生效。</li>
 *   <li>⚠ 简体中文为手写权威定稿；若简体列包含 {@link TraditionalGlyphs} 未收录的新汉字，会在 {@code runData} 阶段直接
 *       抛错失败。</li>
 * </ul>
 */

public class ModLanguageProvider extends LanguageProvider {

    private final Language language;

    public enum Language { EN_US, ZH_CN, ZH_TW, ZH_HK }

    public ModLanguageProvider(PackOutput output, Language language) {
        super(output, Guzhenren.MOD_ID, language.name().toLowerCase(Locale.ROOT));
        this.language = language;
    }

    @Override
    protected void addTranslations() {
        addEnumKeys();
        addDisplayKeys();
        addDimensionKeys();
        addCommandKeys();
        addScreenKeys();
        addDeclaredItemKeys();
        addItemKeys();
        addEffectKeys();
        addEntityKeys();
        addAdvancementKeys();
        addDeathMessages();
    }

    @Override
    public void add(@NotNull String key, @NotNull String simplified) { add(key, simplified, null); }

    private void add(String key, String simplified, @Nullable String traditional) {
        super.add(key, switch (language) {
            case EN_US, ZH_CN -> simplified;
            case ZH_TW, ZH_HK -> traditional != null ? traditional : TraditionalGlyphs.convert(simplified);
        });
    }

    private void add(NamedEnum key, String simplified) { add(key.getTranslationKey(), simplified); }

    private void addDeclaredItemKeys() {
        for (ItemRegistrar.Entry entry : ItemRegistrar.of(ModItems.ITEMS).getEntries()) {
            add(entry.item().get().getDescriptionId(), entry.simplified(), entry.traditional());
        }
    }

    //region DISPLAY [显示]
    private void addDisplayKeys() {
        add("guzhenren.display.realm",                       "%s%s");
        add("guzhenren.display.realm_title",                 "%s%s");
        add("guzhenren.display.detail",                      " [%s]");
        add("guzhenren.display.aura_suppressed",             "异域压制");
        add("guzhenren.display.brilliance_rate",             "每秒%s个念头");
        add("guzhenren.display.aptitude_line",               "%s [%s]");
        add("guzhenren.display.gu_line",                     "%s %s %s");
        add("guzhenren.display.gu_branch",                   "%s • %s");
        add("guzhenren.display.gu",                          "凡蛊");
        add("guzhenren.display.gu_material",                 "蛊材");
        add("guzhenren.display.aperture_1",                  "第一空窍");
        add("guzhenren.display.aperture_2",                  "第二空窍");
        add("guzhenren.display.physique",                    "[%s]");
        add("guzhenren.display.lifespan",                    "%s [%s岁]");
        add("guzhenren.display.base_fraction",               "%s成%s");
        add("guzhenren.display.base_round",                  "%s成");
        add("guzhenren.display.base_full",                   "十成");
        add("guzhenren.display.base_tens.2",                 "二");
        add("guzhenren.display.base_tens.3",                 "三");
        add("guzhenren.display.base_tens.4",                 "四");
        add("guzhenren.display.base_tens.5",                 "五");
        add("guzhenren.display.base_tens.6",                 "六");
        add("guzhenren.display.base_tens.7",                 "七");
        add("guzhenren.display.base_tens.8",                 "八");
        add("guzhenren.display.base_tens.9",                 "九");
        add("guzhenren.display.base_units.1",                "一");
        add("guzhenren.display.base_units.2",                "二");
        add("guzhenren.display.base_units.3",                "三");
        add("guzhenren.display.base_units.4",                "四");
        add("guzhenren.display.base_units.5",                "五");
        add("guzhenren.display.base_units.6",                "六");
        add("guzhenren.display.base_units.7",                "七");
        add("guzhenren.display.base_units.8",                "八");
        add("guzhenren.display.base_units.9",                "九");
        add("guzhenren.display.talent_grade.first",          "甲等");
        add("guzhenren.display.talent_grade.second",         "乙等");
        add("guzhenren.display.talent_grade.third",          "丙等");
        add("guzhenren.display.talent_grade.fourth",         "丁等");
        add("guzhenren.chat.awakened",                       "%s已开窍，资质%s");
        add("guzhenren.chat.awakened_aptitude",              "%s%s");
        add("guzhenren.display.none",                        "[无]");
        add("guzhenren.display.marks.both",                  "%s条道痕 %s点道痕");
        add("guzhenren.display.marks.marks",                 "%s条道痕");
        add("guzhenren.display.marks.points",                "%s点道痕");
        add("guzhenren.display.effect_permanent",            "永久");
        add("guzhenren.path_effect.race_talent",             "种族天赋 [%s]");
        add("guzhenren.path_effect.extreme_physique",        "十绝体质 [%s]");
        add("guzhenren.path_effect.body_skin",               "炼体·皮 [%s]");
        add("guzhenren.path_effect.body_tendon",             "炼体·筋 [%s]");
        add("guzhenren.path_effect.body_bone",               "炼体·骨 [%s]");
        add("guzhenren.path_effect.beast_strength",          "兽力 [%s]");
        add("guzhenren.path_effect.human_strength",          "人力 [%s] ×%s层");
        add("guzhenren.path_effect.timed_buff",              "%s");
        add("guzhenren.path_effect.timed_skin",              "限时皮 [%s]");
        add("guzhenren.path_effect.mugwort_shield",          "天蓬护盾");
        add("guzhenren.path_effect.vitality_leaf",           "生机叶");
        add("guzhenren.path_effect.little_light",            "小光");
        add("guzhenren.path_effect.watch_rate",              "更蛊 ×%s层");
        add("guzhenren.path_effect.zombie",                  "僵尸");
        add("guzhenren.path_effect.temporary_zombie",        "临时僵尸化");
        add("guzhenren.path_effect.liquor_distilling",       "精炼真元");
        add("guzhenren.path_effect.stone_aperture",          "石化空窍");
        add("guzhenren.display.time_rate_up",                "%s倍");
        add("guzhenren.display.wild",                        "野生·%s");
        add("guzhenren.display.vital",                       "本命·%s");
        add("guzhenren.display.strength.beast_reading",      "%s%s之力");
        add("guzhenren.display.strength.innate_reading",     "%s本力");
        add("guzhenren.display.strength.beast_number.1",     "一");
        add("guzhenren.display.strength.beast_number.2",     "两");
        add("guzhenren.display.strength.beast_number.10",    "十");
        add("guzhenren.display.strength.beast_number.100",   "百");
        add("guzhenren.display.strength.beast_number.1000",  "千");
        add("guzhenren.display.strength.beast_number.10000", "万");
        add("guzhenren.display.strength.number_join",        "%s%s");
        add("guzhenren.display.strength.number_join_zero",   "%s零%s");
        add("guzhenren.display.strength.number_hundreds.1",  "一百");
        add("guzhenren.display.strength.number_hundreds.2",  "二百");
        add("guzhenren.display.strength.number_hundreds.3",  "三百");
        add("guzhenren.display.strength.number_tens_led.1",  "一十");
        add("guzhenren.display.strength.number_tens.1",      "十");
        add("guzhenren.display.strength.number_tens.2",      "二十");
        add("guzhenren.display.strength.number_tens.3",      "三十");
        add("guzhenren.display.strength.number_tens.4",      "四十");
        add("guzhenren.display.strength.number_tens.5",      "五十");
        add("guzhenren.display.strength.number_tens.6",      "六十");
        add("guzhenren.display.strength.number_tens.7",      "七十");
        add("guzhenren.display.strength.number_tens.8",      "八十");
        add("guzhenren.display.strength.number_tens.9",      "九十");
        add("guzhenren.display.strength.number_units.1",     "一");
        add("guzhenren.display.strength.number_units.2",     "二");
        add("guzhenren.display.strength.number_units.3",     "三");
        add("guzhenren.display.strength.number_units.4",     "四");
        add("guzhenren.display.strength.number_units.5",     "五");
        add("guzhenren.display.strength.number_units.6",     "六");
        add("guzhenren.display.strength.number_units.7",     "七");
        add("guzhenren.display.strength.number_units.8",     "八");
        add("guzhenren.display.strength.number_units.9",     "九");
        add("guzhenren.display.strength.jin_total",          " 合计：%s 斤");
        add("guzhenren.display.strength.jin_reading",        "%s斤之力");
        add("guzhenren.display.strength.jun_reading",        "%s钧之力");

        add("guzhenren.hud.lifespan",                        "寿元 %s");

        add("guzhenren.hud.refining",                        "炼化 %s/%s");
        add("guzhenren.hud.refining_plain",                  "炼化中");
        add("guzhenren.hud.using_plain",                     "使用中");
        add("guzhenren.hud.using",                           "使用 %s/%s");
        add("guzhenren.hud.store_strength",                  "蓄力中");
        add("guzhenren.hud.store_strength.full",             "蓄满");
        add("guzhenren.hud.gu_recipe.study",                 "研读中");
        add("guzhenren.hud.slider.cancel",                   "取消");
        add("guzhenren.hud.primeval_elder_gu.withdraw",      "取出 %s 组（%s 枚）");
        add("guzhenren.hud.primeval_elder_gu.detail",        "库存 %s · 背包可装 %s 组");
        add("guzhenren.hud.nourishing",                      "温养 %s%%");
        add("guzhenren.hud.nourish_starving",                "真元将尽 %s%%");
        add("guzhenren.hud.shield",                          "%s %s / %s");
        add("guzhenren.hud.aperture_pressure",               "空窍压力 %s%%");
        add("guzhenren.hud.aperture_pressure_cooldown",      "空窍压力 %s%% [%s]");
    }
    //endregion

    //region DIMENSION [维度]
    private void addDimensionKeys() {
        add("guzhenren.dimension.treasure_yellow_heaven.inventory_full", "背包已满，物品将在离开宝黄天时掉落");
    }
    //endregion

    //region COMMAND [指令]
    private void addCommandKeys() {
        add("guzhenren.command.tagged",                           "[GZR] %s");
        add("guzhenren.command.updated",                          "已更新 %s 名玩家");
        add("guzhenren.command.unknown_value",                    "未知取值：%s");

        add("guzhenren.command.failed.awakened",                  "%s 已开窍");
        add("guzhenren.command.failed.unawakened",                "%s 尚未开窍");
        add("guzhenren.command.failed.mark_interference",         "%s：力道道痕互斥");
        add("guzhenren.command.failed.aperture_index",            "%s 无此空窍");
        add("guzhenren.command.failed.base_extreme",              "%s 未开窍或为十绝体");

        add("guzhenren.command.travel.entered",                   "已将 %s 送入%s");
        add("guzhenren.command.travel.exited",                    "已将 %s 送出锚定维度");
        add("guzhenren.command.travel.already_inside",            "%s 已在%s");
        add("guzhenren.command.travel.not_inside",                "%s 不在锚定维度内");
        add("guzhenren.command.travel.unknown_dimension",         "%s 不是锚定维度");
        add("guzhenren.command.travel.missing_dimension",         "本服务器未加载 %s", "本伺服器未載入 %s");
    }
    //endregion

    //region SCREEN [界面]
    private void addScreenKeys() {
        add("key.categories.guzhenren",                     "蛊真人");
        add("key.guzhenren.open_info",                      "打开信息面板");
        add("key.guzhenren.dash_plunge",                    "冲撞 / 坠击");

        add("guzhenren.screen.info.title",                  "信息");
        add("guzhenren.screen.tab.aperture",                "空窍");
        add("guzhenren.screen.tab.body",                    "肉体");
        add("guzhenren.screen.tab.soul",                    "魂魄");
        add("guzhenren.screen.tab.paths",                   "流派");
        add("guzhenren.screen.tab.mind",                    "脑海");
        add("guzhenren.screen.tab.refinement",              "炼蛊");
        add("guzhenren.menu.aperture_storage",              "空窍存储");
        add("guzhenren.menu.vital_gu",                      "本命蛊 · %s");
        add("guzhenren.menu.refinement",                    "炼蛊");
        add("guzhenren.menu.soul_trade.trade",              "交易");
        add("guzhenren.menu.soul_trade.short",              "交易材料不足");
        add("guzhenren.menu.refinement.craft",              "炼制");
        add("guzhenren.menu.refinement.no_room",            "输出已满");
        add("guzhenren.menu.refinement.rings",              "外圈 蛊材  ·  内圈 蛊虫");
        add("guzhenren.menu.refinement.window",             "第 %s/%s 窗口  ·  余 %s 秒  ·  元石 %s/%s");
        add("guzhenren.menu.refinement.gap",                "炼制中");
        add("guzhenren.menu.refinement.lost_stones",        "元石不足，炼制失败");
        add("guzhenren.menu.refinement.lost_essence",       "真元耗尽，炼制失败");
        add("guzhenren.menu.refinement.lost_roll",          "炼制失败");
        add("guzhenren.menu.refinement.elder_spent",        "元老蛊用尽元石");
        add("guzhenren.menu.refinement.recipes",            "蛊方");
        add("guzhenren.menu.refinement.selected",           "已选  %s");
        add("guzhenren.menu.refinement.extra",              "格内有多余材料");
        add("guzhenren.menu.refinement.pick.title",         "选择蛊方");
        add("guzhenren.menu.refinement.pick.auto",          "自动选择");
        add("guzhenren.menu.refinement.pick.empty",         "尚不知晓任何蛊方");
        add("guzhenren.menu.refinement.pick.needs",         "所需");
        add("guzhenren.menu.refinement.pick.item",          "  %s × %s");
        add("guzhenren.menu.refinement.pick.windows",       "%s 个窗口  ·  共 %s 秒");
        add("guzhenren.menu.refinement.pick.stones",        "每窗元石  %s");
        add("guzhenren.menu.refinement.pick.cost",          "每秒真元 %s");
        add("guzhenren.menu.refinement.pick.chance",        "%s%%");
        add("guzhenren.menu.refinement.pick.success",       "成功率  %s%%");
        add("guzhenren.menu.refinement.stop",               "停止");
        add("guzhenren.menu.refinement.stopped",            "炼制中断");
        add("guzhenren.menu.refinement.pool",               "%s / %s");
        add("guzhenren.menu.refinement.pick.soul",          "每秒魂魄 %s");
        add("guzhenren.screen.label.primary_path",          "主修流派");
        add("guzhenren.screen.label.secondary_path",        "辅修流派");
        add("guzhenren.screen.pick.title",                  "选择辅修流派");
        add("guzhenren.screen.pick.hint",                   "点击选择");
        add("guzhenren.screen.nourish",                     "温养空窍");
        add("guzhenren.screen.nourish_stop",                "停止温养");
        add("guzhenren.screen.nourish_second",              "温养第二空窍");
        add("guzhenren.screen.impact",                      "冲刷窍壁");
        add("guzhenren.screen.button.storage",              "空窍存储");
        add("guzhenren.screen.button.vital",                "本命蛊");
        add("guzhenren.nourish.stage_up",                   "小境界提升");
        add("guzhenren.aperture.suppressed",                "身处%s，空窍受异域压制：%s%s");
        add("guzhenren.aperture.restored",                  "空窍不再受压制：%s%s");
        add("guzhenren.impact.success",                     "大境界提升");
        add("guzhenren.impact.hold",                        "冲刷失败，大境界未变");
        add("guzhenren.impact.drop_stage",                  "冲刷失败，小境界掉落");
        add("guzhenren.impact.drop_base",                   "冲刷失败，资质受损");
        add("guzhenren.screen.label.realm",                 "境界");
        add("guzhenren.screen.label.aperture_status",       "空窍状态");
        add("guzhenren.screen.label.talent",                "资质");
        add("guzhenren.screen.label.aura",                  "区域气息");
        add("guzhenren.screen.label.essence",               "真元");
        add("guzhenren.screen.label.distilled",             "精炼真元");
        add("guzhenren.screen.label.physique",              "体质");
        add("guzhenren.screen.label.race",                  "种族");
        add("guzhenren.screen.label.tendon",                "筋");
        add("guzhenren.screen.label.bone",                  "骨");
        add("guzhenren.screen.label.skin",                  "皮");
        add("guzhenren.screen.label.flesh",                 "肉");
        add("guzhenren.screen.label.appendages",            "附加部位");
        add("guzhenren.screen.figure.entry",                "%s：%s");
        add("guzhenren.screen.label.wisdom_path_achieve",   "智道造诣");
        add("guzhenren.screen.label.soul",                  "魂魄");
        add("guzhenren.screen.label.lifespan",              "寿元");
        add("guzhenren.screen.label.path_marks",             "道痕");
        add("guzhenren.screen.label.effects",               "效果");
        add("guzhenren.screen.label.strength_path_achieve", "力道造诣");
        add("guzhenren.screen.label.time_path_achieve",     "宙道造诣");
        add("guzhenren.screen.label.time_rate_up",          "自身时间加速");
        add("guzhenren.screen.label.body_capacity",         "力量点");
        add("guzhenren.screen.label.attack",                "基础攻击力");
        add("guzhenren.screen.label.crit_chance",           "暴击率");
        add("guzhenren.screen.label.aperture_pressure",     "空窍压力");
        add("guzhenren.screen.capacity",                    "%s，承受力 %s");
        add("guzhenren.screen.capacity.body_overload",      "，超出 %s");
        add("guzhenren.menu.aperture_load",                 "空窍负担 %s / %s");
        add("guzhenren.screen.label.brilliance",            "才情");
    }
    //endregion

    //region ITEM [物品]
    private void addItemKeys() {
        addBlock(ModBlocks.PURE_WATER,                               "纯水");
        addBlock(ModBlocks.NINE_LEAF_VITALITY_GRASS_3,               "三转九叶生机草");
        addBlock(ModBlocks.INTIMATE_GRASS,                           "野生知心草");
        addBlock(ModBlocks.INTIMATE_GRASS_CROP,                      "知心草");
        addBlock(ModBlocks.BLUE_DEGREE_GRASS,                        "野生蓝度草");
        addBlock(ModBlocks.BLUE_DEGREE_GRASS_CROP,                   "蓝度草");
        addBlock(ModBlocks.SOULSUNDER_STONE,                          "荡魂山石");
        addBlock(ModBlocks.GUTS_STONE,                               "胆石");

        add("itemGroup.guzhenren.mortal_gu",                         "凡蛊");
        add("itemGroup.guzhenren.gu_material",                       "蛊材");
        add("itemGroup.guzhenren.strength_mortal_gu",                "力道蛊虫");
        add("itemGroup.guzhenren.books",                             "蛊方与图册");
        add("itemGroup.guzhenren.clothing",                          "服饰");

        add("guzhenren.item.failed.awakened",                        "你已开窍");
        add("guzhenren.item.failed.awakening",                       "开窍中");
        add("guzhenren.item.failed.nourishing",                      "温养空窍中");
        add("guzhenren.item.failed.awakening_danger",                "周围危险，无法开窍");
        add(Refusals.UNAWAKENED,                                     "尚未开窍");
        add("guzhenren.item.failed.essence_full",                    "真元已满");
        add(Refusals.RANK_MISMATCH,                                  "境界不符");
        add("guzhenren.item.failed.stage_peak",                      "已至%s巅峰");
        add(Refusals.CANNOT_USE,                                     "无法使用该蛊");
        add(Refusals.EFFECT_ACTIVE,                                  "该蛊效果未结束");
        add(Refusals.CONFLICTING_EFFECT,                             "身上有%s");
        add("guzhenren.item.failed.beast_strength_held",             "已有%s");
        add("guzhenren.item.failed.beast_strength_capacity",         "承受力不足");
        add("guzhenren.item.failed.human_strength_full",             "已叠满%s层");
        add("guzhenren.item.failed.human_strength_capacity",         "承受力不足");
        add("guzhenren.item.failed.mark_interference",               "力道道痕互斥");
        add(Refusals.AUTO_EFFECT,                                    "该蛊自动生效");
        add(Refusals.ESSENCE,                                        "真元不足");
        add("guzhenren.item.failed.primeval_elder_gu_empty",         "元老蛊无元石储备");
        add("guzhenren.item.failed.primeval_elder_gu_full",          "元老蛊元石储备已满");
        add(Refusals.BAG_FULL,                                       "背包已满");
        add("guzhenren.item.failed.primeval_elder_gu_no_stones",     "无元石存入元老蛊");
        add("guzhenren.item.failed.gu_cooldown",                     "冷却中 %s 秒");
        add("guzhenren.item.failed.all_out_needs_branch",            "需搭配蛊虫使用");
        add("guzhenren.item.failed.tempering_taken",                 "已是%s");
        add("guzhenren.item.failed.amplify_needs_hold",              "需要长按选择增幅目标");
        add("guzhenren.item.failed.amplify_no_target",               "快捷栏无可增幅目标");
        add("guzhenren.item.failed.no_leaves",                       "暂无生机叶");
        add("guzhenren.item.failed.as_before_no_record",             "无过去记录");
        add(Refusals.WRONG_TARGET,                                   "作用目标错误");
        add("guzhenren.item.failed.as_before_no_grief",              "本世界关闭了地形改动 - mobGriefing");
        add("guzhenren.item.failed.outside_soulsunder",               "须在荡魂山中催动");
        add("guzhenren.item.gu.refine_progress",                     "炼化进度 %s/%s");
        add("guzhenren.item.gu.satiety.days",                        "饱食 剩 %s 天 · 今日剩 %s 次 · 透支剩 %s 次（到 0 蛊死）");
        add("guzhenren.item.gu.satiety.shares",                      "饱食 剩 %s 份");
        add("guzhenren.item.gu.satiety.daily",                       "今日剩 %s 次 · 透支剩 %s 次");
        add("guzhenren.item.gu.satiety.hungry",                      "%s 已经十分饥饿");
        add("guzhenren.item.gu.satiety.tired",                       "%s 今日已经疲惫");
        add("guzhenren.item.gu.satiety.last_overdraft",              "%s 下一次透支就会死亡");
        add("guzhenren.item.gu.satiety.one_share_left",              "%s 撑不过明天");
        add("guzhenren.item.gu.satiety.too_weak",                    "%s 虚弱无法继续使用");
        add("guzhenren.item.gu.satiety.starved",                     "%s 饿死了");
        add("guzhenren.item.gu.satiety.starved_offline",             "离开期间，%s饿死了");
        add("guzhenren.item.gu.satiety.exhausted",                   "%s 力竭今日需要恢复");
        add("guzhenren.item.gu.stored_stones",                       "存石 %s/%s");
        add("guzhenren.item.gu.leaves",                              "生机叶 %s/%s");
        add("guzhenren.item.gu.next_leaf",                           "下一片需 %s 秒");
        add("guzhenren.item.gu.amplify_factor",                      "主手长按选择本转及以下、带功倍标记的蛊：效果 ×%s，挂到用完");
        add("guzhenren.item.gu.amplify_charge",                      "「功倍蛊」 %s 倍增幅余下 %s 次");
        add("tooltip.guzhenren.uniform_color",                       "颜色：%s");
        add("guzhenren.uniform_color.white",                         "素麻米白");
        add("guzhenren.uniform_color.light_gray",                    "苍石浅灰");
        add("guzhenren.uniform_color.gray",                          "烟青深灰");
        add("guzhenren.uniform_color.black",                         "玄墨炭黑");
        add("guzhenren.uniform_color.brown",                         "粗麻茶棕");
        add("guzhenren.uniform_color.red",                           "赭石暗绯");
        add("guzhenren.uniform_color.orange",                        "陶土秋褐");
        add("guzhenren.uniform_color.yellow",                        "枯稻米黄");
        add("guzhenren.uniform_color.lime",                          "艾草枯绿");
        add("guzhenren.uniform_color.green",                         "松烟墨绿");
        add("guzhenren.uniform_color.cyan",                          "黛青石绿");
        add("guzhenren.uniform_color.light_blue",                    "远山淡靛");
        add("guzhenren.uniform_color.blue",                          "靛青书生蓝");
        add("guzhenren.uniform_color.purple",                        "沉稳墨紫");
        add("guzhenren.uniform_color.magenta",                       "绛紫藕褐");
        add("guzhenren.uniform_color.pink",                          "褪色藕荷");
        add("item.guzhenren.gu_recipe.named",                        "蛊方 • %s");
        add("guzhenren.item.gu_recipe.learned",                      "习得蛊方：%s");
        add("guzhenren.item.gu_recipe.known",                        "已学会");
        add("guzhenren.item.failed.gu_recipe_missing",               "没有这张蛊方");
        add("guzhenren.item.gu.lifespan_gained",                     "寿元 +%s 年");
        add("guzhenren.item.gu.dissolved_outside_soulsunder",         "胆识蛊离开荡魂山，消散了");
        add("guzhenren.place.kind.secret_realm",                      "天地秘境");
        add("guzhenren.place.soulsunder_mountain",                    "荡魂山");
        add("guzhenren.blissful_land.fox_immortal",                   "狐仙福地");
        add("guzhenren.blissful_land.claimed",                        "【福地易主】%s · %s");
        add("guzhenren.blissful_land.lost",                           "你失去了%s");
        add("guzhenren.blissful_land.expelled",                       "你被请出了%s");
        add("guzhenren.blissful_land.spirit.unowned",                 "此地无主。站上荡魂山巅者为主：山心 %s 格内的最高一层荡魂山石。");
        add("guzhenren.blissful_land.spirit.owned",                   "此地之主：%s。");
        add("guzhenren.blissful_land.side.north",                     "北");
        add("guzhenren.blissful_land.side.east",                      "东");
        add("guzhenren.blissful_land.side.south",                     "南");
        add("guzhenren.blissful_land.side.west",                      "西");
        add("guzhenren.blissful_land.panel.expelled_outsiders",       "驱逐 %s 人");
        add("guzhenren.blissful_land.panel.expelled",                 "已驱逐");
        add("guzhenren.blissful_land.panel.expel_failed",             "驱逐不了：此人不在福地或是主人");
        add("guzhenren.blissful_land.panel.whitelist_added",          "%s 已加入白名单");
        add("guzhenren.blissful_land.panel.player_not_found",         "找不到在线玩家 %s");
        add("guzhenren.blissful_land.panel.player_offline",           "此人已不在线");
        add("guzhenren.blissful_land.panel.cooldown",                 "还要等 %s 秒");
        add("guzhenren.blissful_land.panel.reveal_busy",              "探明太快，稍等再点");
        add("guzhenren.blissful_land.panel.no_mountain",              "荡魂山尚未成形");
        add("guzhenren.blissful_land.panel.moved",                    "挪 %s 只生物上山");
        add("guzhenren.blissful_land.panel.outside_mountain",         "须在荡魂山中催动");
        add("guzhenren.blissful_land.panel.bred",                     "喂养 %s 头，用去饲料 %s 份");
        add("guzhenren.blissful_land.panel.slaughtered",              "宰杀 %s 头");
        add("guzhenren.blissful_land.panel.enclosed",                 "牧场围好，放下 %s 格栅栏");
        add("guzhenren.blissful_land.panel.enclosed_blocked",         "牧场围好，放下 %s 格栅栏，%s 格被挡住");
        add("guzhenren.blissful_land.panel.gathered",                 "收拢 %s 头进牧场");
        add("guzhenren.blissful_land.panel.predators_expelled",       "%s 头捕食者已移出牧场");
        add("guzhenren.blissful_land.panel.captured",                 "捕获 %s 只蛊入库");
        add("guzhenren.blissful_land.panel.harvested",                "收获 %s 株，补种 %s 格");
        add("guzhenren.blissful_land.panel.grief_denied",             "此地不许改动地形");
        add("guzhenren.blissful_land.panel.reclaimed",                "开垦 1 块田，共 %s 块");
        add("guzhenren.blissful_land.panel.planned_many",             "已规划 %s 块，排队 %s 块");
        add("guzhenren.blissful_land.panel.planned_some",             "已规划 %s 块，%s 块不可用：%s");
        add("guzhenren.blissful_land.panel.teleport_fog",             "迷雾里不能传送，先探明");
        add("guzhenren.blissful_land.panel.teleport_no_footing",      "附近 %s 格内没有能站的地方");
        add("guzhenren.blissful_land.panel.teleported",               "已传送到 %s, %s, %s");
        add("guzhenren.blissful_land.panel.plan_cancelled",           "1 块规划田已取消：%s");
        add("guzhenren.blissful_land.panel.no_field",                 "没有选中田");
        add("guzhenren.blissful_land.panel.sown",                     "%s 块田种%s，补种 %s 格");
        add("guzhenren.blissful_land.panel.uprooted",                 "清除 %s 块田的作物，%s 株收进库藏");
        add("guzhenren.blissful_land.panel.uproot_first",             "选中的田里还有别的作物，先清除作物");
        add("guzhenren.blissful_land.panel.ripened",                  "用骨粉催熟 %s 株");
        add("guzhenren.blissful_land.panel.ripened_short",            "用骨粉催熟 %s 株；骨粉不够，还有 %s 株未熟");
        add("guzhenren.blissful_land.panel.nothing_to_ripen",         "选中的田没有未熟作物");
        add("guzhenren.blissful_land.panel.retyped_gu_plant",         "%s 块田改为蛊植田，用去腐泥冻土 %s 个");
        add("guzhenren.blissful_land.panel.retyped_plain",            "%s 块田改为普通田");
        add("guzhenren.blissful_land.panel.fields_removed",           "拆除 %s 块田，%s 株作物收进库藏");
        add("guzhenren.blissful_land.panel.plans_cancelled",          "取消规划 %s 块");
        add("guzhenren.blissful_land.panel.mud_short",                "腐泥冻土不够：要 %s 个，库藏有 %s 个");
        add("guzhenren.blissful_land.panel.no_pasture",               "没有这个牧场");
        add("guzhenren.blissful_land.panel.no_pasture_animal",        "先给这个牧场指定动物");
        add("guzhenren.blissful_land.panel.no_vault",                 "背包里没有炼化的元老蛊");
        add("guzhenren.blissful_land.panel.vault_filled",             "装入元老蛊 %s 块元石");
        add("guzhenren.blissful_land.panel.vault_emptied",            "倒回库藏 %s 块元石");
        add("guzhenren.blissful_land.panel.field_moved",              "田已移动：%s 株作物收进库藏，新址排队开垦");
        add("guzhenren.blissful_land.panel.pasture_moved",            "牧场已移动：%s 头动物随迁，放下 %s 格栅栏");
        add("guzhenren.blissful_land.panel.pasture_removed",          "拆除牧场，收起 %s 格栅栏");
        add("guzhenren.blissful_land.panel.siting_refused",           "此地不可用：%s");
        add("guzhenren.blissful_land.siting.ok",                      "可以选");
        add("guzhenren.blissful_land.siting.cap",                     "已到上限");
        add("guzhenren.blissful_land.siting.out_of_bounds",           "不在疆域内");
        add("guzhenren.blissful_land.siting.realm",                   "在荡魂山秘境内");
        add("guzhenren.blissful_land.siting.overlap",                 "已有田或牧场");
        add("guzhenren.blissful_land.siting.fog",                     "还在迷雾里，左键探明");
        add("guzhenren.blissful_land.siting.fluid",                   "有水流");
        add("guzhenren.blissful_land.siting.block_entity",            "有储物等方块");
        add("guzhenren.blissful_land.siting.slope",                   "地面不平");
        add("guzhenren.blissful_land.panel.deposited",                "存入 %s 件");
        add("guzhenren.blissful_land.panel.nothing_matches",          "背包里没有库藏已有的同类物品");
        add("guzhenren.blissful_land.panel.cede_refused",             "中心 64×64 区块不可割弃");
        add("guzhenren.blissful_land.panel.ceded",                    "割弃%s侧 %s 区块，余 %s 亩");
        add("guzhenren.blissful_land.panel.ceded_voided",             "割弃%s侧 %s 区块，余 %s 亩；作废田 %s 块、规划田 %s 块、牧场 %s 个");
        add("guzhenren.blissful_land.ui.tab.overview",                "总览");
        add("guzhenren.blissful_land.ui.tab.mountain",                "荡魂山");
        add("guzhenren.blissful_land.ui.tab.husbandry",               "养殖");
        add("guzhenren.blissful_land.ui.tab.farming",                 "种植");
        add("guzhenren.blissful_land.ui.tab.territory",               "疆域");
        add("guzhenren.blissful_land.ui.tab.storage",                 "库藏");
        add("guzhenren.blissful_land.ui.tab.gu",                      "蛊虫");
        add("guzhenren.blissful_land.ui.tab.map",                     "地图");
        add("guzhenren.blissful_land.ui.tab.info",                    "信息");
        add("guzhenren.blissful_land.ui.acres",                       "亩数");
        add("guzhenren.blissful_land.ui.summary",                     "福地概况");
        add("guzhenren.blissful_land.ui.acres_value",                 "%s 亩");
        add("guzhenren.blissful_land.ui.guts_value",                  "胆石 %s / %s");
        add("guzhenren.blissful_land.ui.animals_value",               "%s 头");
        add("guzhenren.blissful_land.ui.crops_value",                 "%s 株");
        add("guzhenren.blissful_land.ui.present",                     "在场玩家");
        add("guzhenren.blissful_land.ui.people",                      "%s 人");
        add("guzhenren.blissful_land.ui.present_count",               "%s 人 · 外人 %s");
        add("guzhenren.blissful_land.ui.outsider",                    "外人");
        add("guzhenren.blissful_land.ui.whitelist",                   "白名单");
        add("guzhenren.blissful_land.ui.owner",                       "主人");
        add("guzhenren.blissful_land.ui.expel",                       "驱逐");
        add("guzhenren.blissful_land.ui.expel_outsiders",             "驱逐外人");
        add("guzhenren.blissful_land.ui.move_mobs",                   "挪生物上山");
        add("guzhenren.blissful_land.ui.cooldown",                    "冷却 %s 秒");
        add("guzhenren.blissful_land.ui.drive_guts_gu",               "胆识蛊催动");
        add("guzhenren.blissful_land.ui.exempt",                      "荡魂山白名单");
        add("guzhenren.blissful_land.ui.add",                         "添加");
        add("guzhenren.blissful_land.ui.remove",                      "移出");
        add("guzhenren.blissful_land.ui.exempt_note",                 "白名单内的玩家不受震荡影响");
        add("guzhenren.blissful_land.ui.name_hint",                   "输入玩家名");
        add("guzhenren.blissful_land.ui.count",                       "数量");
        add("guzhenren.blissful_land.ui.hosting_status",              "自动 · 下轮 %s 秒 · 上轮 %s");
        add("guzhenren.blissful_land.ui.farm_round",                  "收获 %s 补种 %s");
        add("guzhenren.blissful_land.ui.herd_round",                  "宰 %s 喂养 %s");
        add("guzhenren.blissful_land.ui.keep",                        "保持");
        add("guzhenren.blissful_land.ui.pasture",                     "牧场");
        add("guzhenren.blissful_land.ui.floor",                       "下限");
        add("guzhenren.blissful_land.ui.pasture_row",                 "牧场 %s · %s");
        add("guzhenren.blissful_land.ui.pasture_row_none",            "牧场 %s · 未指定");
        add("guzhenren.blissful_land.ui.herd_empty",                  "还没有牧场，去地图用「放牧」开拓");
        add("guzhenren.blissful_land.ui.pen",                         "牧场 %s 个 · 栏内 %s · 栏外 %s");
        add("guzhenren.blissful_land.ui.gu_empty",                    "福地里眼下没有野生蛊");
        add("guzhenren.blissful_land.ui.capture",                     "捕获入库");
        add("guzhenren.blissful_land.ui.breed",                       "喂养繁殖");
        add("guzhenren.blissful_land.ui.slaughter",                   "宰杀收取");
        add("guzhenren.blissful_land.ui.crop",                        "作物");
        add("guzhenren.blissful_land.ui.mature",                      "成熟");
        add("guzhenren.blissful_land.ui.growing",                     "未熟");
        add("guzhenren.blissful_land.ui.fields",                      "田 %s / %s · 规划田 %s");
        add("guzhenren.blissful_land.ui.reclaiming",                  "开垦中 · 约 %s 秒");
        add("guzhenren.blissful_land.ui.farm_stock",                  "库藏 种子 %s · 骨粉 %s · 腐泥冻土 %s");
        add("guzhenren.blissful_land.ui.to_map",                      "去地图");
        add("guzhenren.blissful_land.ui.strip_width",                 "条带宽度");
        add("guzhenren.blissful_land.ui.chunk",                       "区块");
        add("guzhenren.blissful_land.ui.cede_preview",                "将割弃：%s侧 %s 区块，约 %s 亩");
        add("guzhenren.blissful_land.ui.cede_core",                   "%s侧已到中心，不可再割");
        add("guzhenren.blissful_land.ui.cede_note",                   "割弃的土地连同其上方块永久消失");
        add("guzhenren.blissful_land.ui.confirm_title",               "确认割弃");
        add("guzhenren.blissful_land.ui.confirm_body",                "%s侧 %s 区块，约 %s 亩");
        add("guzhenren.blissful_land.ui.confirm_note",                "此操作不可撤销");
        add("guzhenren.blissful_land.ui.cancel",                      "取消");
        add("guzhenren.blissful_land.ui.kinds",                       "%s 种");
        add("guzhenren.blissful_land.ui.kinds_filtered",              "%s / %s 种");
        add("guzhenren.blissful_land.ui.search_hint",                 "搜索");
        add("guzhenren.blissful_land.ui.sort_order",                  "入库");
        add("guzhenren.blissful_land.ui.sort_name",                   "名称");
        add("guzhenren.blissful_land.ui.deposit_matching",            "存同类");
        add("guzhenren.blissful_land.tip.open_page",                  "点开「%s」");
        add("guzhenren.blissful_land.tip.whitelist",                  "白名单内的人免荡魂山震荡，也不会被「驱逐外人」");
        add("guzhenren.blissful_land.tip.expel",                      "把此人送回进福地前的位置");
        add("guzhenren.blissful_land.tip.expel_outsiders",            "把白名单外的人都送回各自进福地前的位置（现 %s 人）");
        add("guzhenren.blissful_land.tip.move_mobs",                  "把山外、牧场外至多 %s 只生物传上山（已驯服、已命名、拴绳的不传），冷却 %s 秒；震死会长出胆石");
        add("guzhenren.blissful_land.tip.drive_guts_gu",              "敲碎全山已加载的胆石（%s 块），每块一半机会出蛊，每只加魂魄上限 %s；须在山中");
        add("guzhenren.blissful_land.tip.add_whitelist",              "按名字加入荡魂山白名单，须在线；灰字提示在线玩家名，按 Tab 补全");
        add("guzhenren.blissful_land.tip.remove_whitelist",           "移出荡魂山白名单");
        add("guzhenren.blissful_land.tip.breed",                      "各牧场的指定动物凑对喂养，每头用 1 份库藏饲料，一次至多 %s 头");
        add("guzhenren.blissful_land.tip.breed_hungry",               "各牧场的指定动物凑对喂养，每头用 1 份库藏饲料，一次至多 %s 头；缺饲料：%s");
        add("guzhenren.blissful_land.tip.slaughter",                  "各牧场宰到剩下限，下限 0 不宰；产物收进库藏，经验给你；现在会宰 %s 头");
        add("guzhenren.blissful_land.tip.herd_hosting",               "自动：每 %s 秒一轮，下限大于 0 的牧场多了宰、少了用库藏饲料喂，宰杀与繁殖合计至多 %s 头");
        add("guzhenren.blissful_land.tip.keep",                       "保持数减一或加一，按住 Shift 一次 %s");
        add("guzhenren.blissful_land.tip.floor",                      "下限减一或加一，按住 Shift 一次 %s；0 = 不自动宰也不喂");
        add("guzhenren.blissful_land.tip.pen",                        "栏内 = 任一牧场的 2×2 区块内；喂养与宰杀（含自动）只管栏内；放置、移动、拆除与收拢在地图页");
        add("guzhenren.blissful_land.tip.fields",                     "在地图页用「耕种」规划田，每块一个区块；地灵每秒开垦 1 块");
        add("guzhenren.blissful_land.tip.to_map",                     "选田与种植、收获、施肥、清除都在地图页");
        add("guzhenren.blissful_land.tip.crop_row",                   "点开地图，选中种%s的田");
        add("guzhenren.blissful_land.tip.capture",                    "每种捕到剩保持数，保持数 0 不捕；捕到的未炼化蛊收进库藏，不自动捕获；现在会捕 %s 只蛊");
        add("guzhenren.blissful_land.tip.feed",                       "库藏里的饲料：%s 份");
        add("guzhenren.blissful_land.tip.feed_unknown",               "眼下一只都没有，不知道吃什么");
        add("guzhenren.blissful_land.tip.farm_hosting",               "自动：每 %s 秒一轮，成熟即收获并用库藏种子补种，至多 %s 块田");
        add("guzhenren.blissful_land.tip.side",                       "选择割弃哪一侧");
        add("guzhenren.blissful_land.tip.strip_width",                "条带宽度减一或加一，按住 Shift 一次 %s");
        add("guzhenren.blissful_land.tip.cede",                       "割弃所选条带，不可恢复；先弹窗确认");
        add("guzhenren.blissful_land.tip.search",                     "按物品名或 ID 筛选库藏");
        add("guzhenren.blissful_land.tip.sort",                       "排序，点此切换：入库顺序、数量、名称");
        add("guzhenren.blissful_land.tip.deposit_matching",           "把背包里（不含快捷栏）库藏已有的同类物品全部存入");
        add("guzhenren.blissful_land.tip.vault_fill",                 "装入：从库藏取元石装满背包里这只元老蛊；这次装 %s 块，库藏剩 %s 块");
        add("guzhenren.blissful_land.tip.vault_empty",                "倒出：把这只元老蛊里的 %s 块元石全倒回库藏");
        add("guzhenren.blissful_land.ui.inventory",                   "背包");
        add("guzhenren.blissful_land.ui.stored",                      "库藏 %s");
        add("guzhenren.blissful_land.ui.stones",                      "元石");
        add("guzhenren.blissful_land.ui.vault_fill",                  "装入");
        add("guzhenren.blissful_land.ui.vault_empty",                 "倒出");
        add("guzhenren.blissful_land.ui.trimmed",                     "内容过多，悬停与图标不全");
        add("guzhenren.blissful_land.ui.map.res.farm",                "田");
        add("guzhenren.blissful_land.ui.map.res.pasture",             "牧场");
        add("guzhenren.blissful_land.ui.map.res.livestock",           "动物");
        add("guzhenren.blissful_land.ui.map.key.left",                "左键");
        add("guzhenren.blissful_land.ui.map.key.right",               "右键");
        add("guzhenren.blissful_land.ui.map.key.wheel",               "滚轮");
        add("guzhenren.blissful_land.ui.map.key.wasd",                "WASD");
        add("guzhenren.blissful_land.ui.map.key.shift",               "Shift");
        add("guzhenren.blissful_land.ui.map.key.select_all",          "Ctrl+A");
        add("guzhenren.blissful_land.ui.map.key.esc",                 "Esc");
        add("guzhenren.blissful_land.ui.map.key.qe",                  "Q/E");
        add("guzhenren.blissful_land.ui.map.key.v",                   "V");
        add("guzhenren.blissful_land.ui.map.key.h",                   "H");
        add("guzhenren.blissful_land.ui.map.hint.pasture",            "开拓牧场");
        add("guzhenren.blissful_land.ui.map.hint.move_pick",          "选田或牧场");
        add("guzhenren.blissful_land.ui.map.hint.move_place",         "放到这里");
        add("guzhenren.blissful_land.ui.map.hint.teleport",           "传送");
        add("guzhenren.blissful_land.ui.map.hint.add",                "加选");
        add("guzhenren.blissful_land.ui.map.hint.select_all",         "全选");
        add("guzhenren.blissful_land.ui.map.hint.deselect",           "取消选择");
        add("guzhenren.blissful_land.ui.map.teleport.here",           "传送至 %s, %s, %s");
        add("guzhenren.blissful_land.ui.map.hint.pan",                "平移");
        add("guzhenren.blissful_land.ui.map.hint.zoom",               "缩放");
        add("guzhenren.blissful_land.ui.map.hint.plan",               "规划");
        add("guzhenren.blissful_land.ui.map.hint.rotate",             "转向");
        add("guzhenren.blissful_land.ui.map.hint.overhead",           "俯视");
        add("guzhenren.blissful_land.ui.map.hint.home",               "回中心");
        add("guzhenren.blissful_land.ui.map.readout",                 "x %s  y %s  z %s");
        add("guzhenren.blissful_land.ui.map.unknown",                 "未知");
        add("guzhenren.blissful_land.ui.map.height",                  "高 %s–%s");
        add("guzhenren.blissful_land.ui.map.contour",                 "等高线每 %s 格，粗线每 %s 格");
        add("guzhenren.blissful_land.ui.map.mark.penned",             "栏内动物");
        add("guzhenren.blissful_land.ui.map.mark.loose",              "栏外动物");
        add("guzhenren.blissful_land.ui.map.mark.wild_gu",            "野生蛊");
        add("guzhenren.blissful_land.ui.map.mark.spirit",             "地灵");
        add("guzhenren.blissful_land.ui.map.cede_title",              "割弃疆域");
        add("guzhenren.blissful_land.ui.map.close",                   "关闭");
        add("guzhenren.blissful_land.tip.map_compass",                "罗盘：金针指北；点一下顺时针转 90°，或按 Q / E");
        add("guzhenren.blissful_land.tip.map_res_farm",               "田 %s（田与规划田 / 上限）");
        add("guzhenren.blissful_land.tip.map_res_pasture",            "牧场 %s（已有 / 上限）");
        add("guzhenren.blissful_land.tip.map_res_livestock",          "栏内动物合计 %s 头");
        add("guzhenren.blissful_land.tip.map_sketch",                 "点全图，把地图移到该点");
        add("guzhenren.blissful_land.ui.map.tool.farm",               "耕种");
        add("guzhenren.blissful_land.ui.map.tool.pasture",            "放牧");
        add("guzhenren.blissful_land.ui.map.tool.move",               "移动");
        add("guzhenren.blissful_land.ui.map.tool.select",             "选择");
        add("guzhenren.blissful_land.ui.map.tool.select_all",         "全选");
        add("guzhenren.blissful_land.ui.map.tool.cede",               "割弃");
        add("guzhenren.blissful_land.ui.map.act.harvest",             "收获");
        add("guzhenren.blissful_land.ui.map.act.plant",               "种植");
        add("guzhenren.blissful_land.ui.map.act.fertilize",           "施肥");
        add("guzhenren.blissful_land.ui.map.act.clear",               "清除");
        add("guzhenren.blissful_land.ui.map.act.uproot",              "清除作物");
        add("guzhenren.blissful_land.ui.map.act.remove",              "拆除田");
        add("guzhenren.blissful_land.ui.map.act.pick_title",          "选择作物");
        add("guzhenren.blissful_land.ui.map.dock.state",              "已种 %s/%s · 熟 %s · %s%%");
        add("guzhenren.blissful_land.ui.map.legend",                  "图例");
        add("guzhenren.blissful_land.ui.map.cede_voids",              "同时作废：田 %s 块、规划田 %s 块、牧场 %s 个");
        add("guzhenren.blissful_land.ui.map.card.planned_state",      "等地灵开垦");
        add("guzhenren.blissful_land.ui.map.card.fields",             "已选 %s 块田");
        add("guzhenren.blissful_land.ui.map.card.plans",              "已选 %s 块规划田");
        add("guzhenren.blissful_land.ui.map.card.fields_plans",       "已选田 %s · 规划田 %s");
        add("guzhenren.blissful_land.ui.map.card.confirm",            "确认");
        add("guzhenren.blissful_land.ui.map.pen.animal",              "指定动物");
        add("guzhenren.blissful_land.ui.map.pen.slaughter",           "宰杀");
        add("guzhenren.blissful_land.ui.map.pen.gather",              "收拢");
        add("guzhenren.blissful_land.ui.map.pen.remove",              "清除");
        add("guzhenren.blissful_land.ui.map.pen.title",               "牧场 · %s");
        add("guzhenren.blissful_land.ui.map.pen.title_none",          "牧场 · 未指定");
        add("guzhenren.blissful_land.ui.map.pen.state",               "栏内 %s 头 · 下限 %s");
        add("guzhenren.blissful_land.ui.map.pen.land_count",          "福地头数");
        add("guzhenren.blissful_land.ui.map.pen.slaughter_title",     "宰杀 · %s");
        add("guzhenren.blissful_land.ui.map.pen.slaughter_now",       "现在宰 %s 头");
        add("guzhenren.blissful_land.ui.map.pen.remove_confirm",      "确认 拆除牧场");
        add("guzhenren.blissful_land.tip.map_tool_farm",              "耕种：点区块规划一块田，按住拖动框选多块，地灵按顺序逐块开垦；右键或 Esc 放下");
        add("guzhenren.blissful_land.tip.map_tool_pasture",           "放牧：点地图开拓一个 2×2 区块的牧场；右键或 Esc 放下");
        add("guzhenren.blissful_land.tip.map_tool_move",              "移动：先点田或牧场，再点新址；移田会拆除旧田、作物收进库藏，新址排队开垦，作物选择带过去");
        add("guzhenren.blissful_land.tip.map_tool_select",            "选择：点田或牧场选中，Shift 点加减，拖动框选，双击选同作物的田");
        add("guzhenren.blissful_land.tip.map_tool_select_all",        "全选：选中全部田（Ctrl+A）");
        add("guzhenren.blissful_land.tip.map_tool_cede",              "割弃：在全疆域图上选好侧与条带宽度，永久割弃");
        add("guzhenren.blissful_land.tip.map_pen_animal",             "指定动物：这个牧场只养一种；换动物下限清零");
        add("guzhenren.blissful_land.tip.map_pen_slaughter",          "宰杀：设了下限，每轮多了自动宰、少了用库藏饲料喂养；也可现在就宰");
        add("guzhenren.blissful_land.tip.map_pen_gather",             "收拢：把栏外的 %s 头%s传进这个牧场，一次至多 %s 头");
        add("guzhenren.blissful_land.tip.map_pen_remove",             "清除：拆除这个牧场的栅栏，动物留在原地");
        add("guzhenren.blissful_land.tip.map_act_crop",               "%s：库藏种子 %s；点此给选中各田种上");
        add("guzhenren.blissful_land.tip.map_act_crop_taken",         "%s：选中的田里还有别的作物，先清除作物");
        add("guzhenren.blissful_land.tip.map_act_plant",              "种植：选一种作物，给选中各田定作物并用库藏种子补满");
        add("guzhenren.blissful_land.tip.map_act_fertilize",          "施肥：骨粉催熟未熟作物，腐泥冻土把普通田改为蛊植田");
        add("guzhenren.blissful_land.tip.map_act_uproot",             "清除作物：选中各田的 %s 株作物全收进库藏（含未熟），耕地保留，作物改回未选；点两次确认");
        add("guzhenren.blissful_land.tip.map_act_gu_plant",           "改为蛊植田：每块普通田用 %s 个腐泥冻土（这次 %s 个，库藏 %s 个），耕地换黑土耕地，作物快 4 倍；不能改回；点两次确认");
        add("guzhenren.blissful_land.tip.map_act_ripen",              "催熟：每株未熟作物用 1 份库藏骨粉直接成熟；要 %s 份，库藏 %s 份，不够就催熟到用完");
        add("guzhenren.blissful_land.tip.map_act_harvest",            "收获：收下选中各田 %s 株成熟作物并补种；补种先用收获的种子");
        add("guzhenren.blissful_land.tip.map_act_clear",              "清除：清除作物，或拆除耕地");
        add("guzhenren.blissful_land.tip.map_act_remove",             "拆除田：作物全收进库藏（含未熟），耕地、水、土径换成泥土，选中的规划田也取消；点两次确认");
        add("guzhenren.item.gu.vital_lost",                          "本命蛊%s死亡");
    }
    //endregion

    //region EFFECT [状态效果]
    private void addEffectKeys() {
        for (EffectRegistrar.Entry entry : EffectRegistrar.of(ModEffects.MOB_EFFECTS).getEntries()) {
            String key = entry.effect().value().getDescriptionId();
            add(key, entry.simplified());
            add(key + ".description", entry.description());
        }
    }
    //endregion

    //region ENTITY [实体]
    private void addEntityKeys() {
        add("entity.guzhenren.hope_gu_entity",             "希望蛊");
        add("entity.guzhenren.white_boar_gu_entity",       "白豕蛊");
        add("entity.guzhenren.black_boar_gu_entity",       "黑豕蛊");
        add("entity.guzhenren.flower_boar_gu_entity",      "花豕蛊");
        add("entity.guzhenren.wild_boar",                  "野猪");
        add("entity.guzhenren.brown_bear",                 "棕熊");
        add("entity.guzhenren.asian_black_bear",           "亚洲黑熊");
        add("entity.guzhenren.american_black_bear",        "美洲黑熊");
        add("entity.guzhenren.albino_bear",                "白化熊");
        add("entity.guzhenren.tiger",                      "老虎");
        add("entity.guzhenren.white_tiger",                "白虎");
        add("entity.guzhenren.tortoise",                   "陆龟");
        add("entity.guzhenren.stone_tortoise",             "石龟");
        add("entity.guzhenren.yellow_ox",                  "黄牛");
        add("entity.guzhenren.water_buffalo",              "水牛");
        add("entity.guzhenren.azure_ox",                   "青牛");
        add("entity.guzhenren.elephant",                   "大象");
        add("entity.guzhenren.white_elephant",             "白象");
        add("entity.guzhenren.beast_phantom",              "兽力虚影");
        add("entity.guzhenren.horizontal_crash_gu_entity", "横冲蛊");
        add("entity.guzhenren.vertical_crash_gu_entity",   "直撞蛊");
        add("entity.guzhenren.charging_crash_gu_4_entity", "四转横冲直撞蛊");
        add("entity.guzhenren.charging_crash_gu_5_entity", "五转横冲直撞蛊");
        add("entity.guzhenren.test_trade_gu_immortal",     "测试交易蛊仙");
        add("entity.guzhenren.earth_spirit_blissful_land_fox_immortal", "狐仙福地地灵");
        add("entity.guzhenren.moon_blade",                 "月刃");
        add("entity.guzhenren.qi_wave",                    "气波");
        add("entity.guzhenren.beast_charge",               "兽力冲击");
    }
    //endregion

    //region ADVANCEMENT [进度]
    private void addAdvancementKeys() {
        add("advancements.guzhenren.first_awakening.title",       "开窍！");
        add("advancements.guzhenren.first_awakening.description", "使用你的第一只希望蛊，开出第一窍");
        add("advancements.guzhenren.rank_two.title",              "二转！");
        add("advancements.guzhenren.rank_two.description",        "第一窍晋升二转");
        add("advancements.guzhenren.rank_three.title",            "三转！");
        add("advancements.guzhenren.rank_three.description",      "第一窍晋升三转");
        add("advancements.guzhenren.rank_three_peak.title",       "我乃三转巅峰！");
        add("advancements.guzhenren.rank_three_peak.description", "第一窍达到三转巅峰");
        add("advancements.guzhenren.rank_four.title",             "四转！");
        add("advancements.guzhenren.rank_four.description",       "第一窍晋升四转");
        add("advancements.guzhenren.rank_five.title",             "五转！");
        add("advancements.guzhenren.rank_five.description",       "第一窍晋升五转");
    }
    //endregion

    //region DEATH [死亡]
    private void addDeathMessages() {
        add("death.attack.guzhenren.lifespan_exhausted",          "%1$s 寿元耗尽而亡");
        add("death.attack.guzhenren.soul_collapse",               "%1$s 魂魄衰竭而亡");
        add("death.attack.guzhenren.mind_ocean_shattered",        "%1$s 脑海炸裂而亡");
        add("death.attack.guzhenren.aperture_pressure_explosion", "%1$s 空窍压力爆炸而亡");
        add("death.attack.guzhenren.ten_extreme_disaster",        "%1$s 被十绝天灾波及而亡");
        add("death.attack.guzhenren.vital_gu_lost",               "%1$s 因本命蛊死亡而亡");
        add("death.attack.guzhenren.moon_blade",                  "%1$s 被 %2$s 的月刃斩杀");
        add("death.attack.guzhenren.moon_blade.item",             "%1$s 被 %2$s 用 %3$s 的月刃斩杀");
        add("death.attack.guzhenren.bleeding",                    "%1$s 流血而亡");
        add("death.attack.guzhenren.bleeding.player",             "%1$s 在与 %2$s 战斗时流血而亡");
        add("death.attack.guzhenren.area_damage",                 "%1$s 被 %2$s 的范围伤害打死了");
        add("death.attack.guzhenren.area_damage.item",            "%1$s 被 %2$s 用 %3$s 的范围伤害打死了");
        add("death.attack.guzhenren.qi_wave",                     "%1$s 被 %2$s 的气波打死了");
        add("death.attack.guzhenren.qi_wave.item",                "%1$s 被 %2$s 用 %3$s 的气波打死了");
        add("death.attack.guzhenren.body_overload",               "%1$s 过载反噬而亡");
        add("death.attack.guzhenren.charged_punch",               "%1$s 被 %2$s 的蓄力一拳打死了");
        add("death.attack.guzhenren.charged_punch.item",          "%1$s 被 %2$s 用 %3$s 的蓄力一拳打死了");
        add("death.attack.guzhenren.crash_strike",               "%1$s 被 %2$s 撞死了");
        add("death.attack.guzhenren.crash_strike.item",           "%1$s 被 %2$s 用 %3$s 撞死了");
        add("death.attack.guzhenren.soulsunder",                   "%1$s 在荡魂山魂飞魄散");
        add("death.attack.guzhenren.soulsunder.player",            "%1$s 在荡魂山与 %2$s 战斗时魂飞魄散");
    }
    //endregion

    //region ENUM [枚举]
    private void addEnumKeys() {
        addTitle();
        addRank();
        addStage();
        addApertureStatus();
        addRegion();
        addTalent();
        addTenExtreme();
        addPhysique();
        addRace();
        addSoulTier();
        addEffectCarrier();
        addPathEffectCategory();
        addPath();
        addAttainment();
        addWisdomType();
        addBrilliance();
        addThoughtTag();
        addBeastStrength();
        addBeastStrengthFamily();
        addStrengthPathBranch();
        addHumanStrength();
        addGuType();
        addGuUse();
        addGuRaise();
        addGuTarget();
        addGuAmplify();
        addSkin();
        addShield();
        addTendon();
        addBone();
        addFlesh();
        addBodyPart();
        addOrgan();
        addAppendage();
        addInjury();
    }

    private void addGuType() {
        add(GuCategory.ATTACK.getTranslationKey(),                   "攻伐类");
        add(GuType.MOON_BLADE.getTranslationKey(),                   "月刃");
        add(GuCategory.DEFENSE.getTranslationKey(),                  "防御类");
        add(GuType.SHIELD.getTranslationKey(),                       "护盾");
        add(GuType.SKIN_HARDENING.getTranslationKey(),               "临时换皮");
        add(GuCategory.MOVEMENT.getTranslationKey(),                 "移动类");
        add(GuType.CRASH.getTranslationKey(),                        "冲撞");
        add(GuCategory.RESTORE.getTranslationKey(),                  "恢复类");
        add(GuType.HEAL.getTranslationKey(),                         "回血");
        add(GuType.SELF_RELIANCE.getTranslationKey(),                "自力更生");
        add(GuType.TIME_REWIND.getTranslationKey(),                  "时间回溯");
        add(GuType.TERRAIN.getTranslationKey(),                      "地形恢复");
        add(GuCategory.EFFECT.getTranslationKey(),                   "效果类");
        add(GuType.TEMPORARY_BEAST_STRENGTH.getTranslationKey(),     "临时兽力增幅");
        add(GuType.TEMPORARY_STRENGTH.getTranslationKey(),           "限时力量点增幅");
        add(GuType.CRIT_BOOST.getTranslationKey(),                   "限时暴击率提升");
        add(GuType.HARDSHIP_STRENGTH.getTranslationKey(),            "血量越低伤害越高");
        add(GuType.CHARGED_PUNCH.getTranslationKey(),                "蓄力一拳 / 可移动蓄力一拳");
        add(GuType.RANGED_PUNCH.getTranslationKey(),                 "空手远程气拳");
        add(GuType.TIME_ACCELERATION.getTranslationKey(),            "自身时间加速");
        add(GuType.THOUGHT_GENERATION.getTranslationKey(),           "脑海念头增加");
        add(GuType.ESSENCE_REFINE.getTranslationKey(),               "精炼空窍真元");
        add(GuType.LIGHT.getTranslationKey(),                        "发光");
        add(GuType.TEMPORARY_ZOMBIE.getTranslationKey(),             "临时僵尸化");
        add(GuCategory.AMPLIFY.getTranslationKey(),                  "增幅类");
        add(GuCategory.CARVING_MARKS.getTranslationKey(),            "道痕蚀刻类");
        add(GuType.BEAST_STRENGTH.getTranslationKey(),               "兽力");
        add(GuType.HUMAN_STRENGTH.getTranslationKey(),               "人力");
        add(GuType.SKIN_ENHANCEMENT.getTranslationKey(),             "皮肤强化");
        add(GuType.TENDON_ENHANCEMENT.getTranslationKey(),           "筋脉强化");
        add(GuType.BONE_ENHANCEMENT.getTranslationKey(),             "骨骼强化");
        add(GuCategory.RESOURCE.getTranslationKey(),                 "资源类");
        add(GuType.STORAGE.getTranslationKey(),                      "存储型");
        add(GuType.PRODUCE.getTranslationKey(),                      "产出型");
        add(GuCategory.HOPE.getTranslationKey(),                     "希望蛊");
        add(GuCategory.SECOND_APERTURE.getTranslationKey(),          "第二空窍蛊");
        add(GuCategory.LIFESPAN.getTranslationKey(),                 "寿蛊");
        add(GuCategory.RELICS.getTranslationKey(),                   "舍利蛊");
        add(GuCategory.GUTS.getTranslationKey(),                     "胆识蛊");
        add(GuCategory.STONE_APERTURE.getTranslationKey(),           "石窍蛊");
    }

    private void addGuUse() {
        add(GuUse.ACTIVE.getTranslationKey(),                        "主动");
        add(GuUse.PASSIVE.getTranslationKey(),                       "被动");
        add(GuUse.INFUSE.getTranslationKey(),                        "持续灌注");
        add(GuUse.CONSUMABLE.getTranslationKey(),                    "一次性消耗");
    }

    private void addGuRaise() {
        add(GuRaise.DAILY_HIGH.getTranslationKey(),                  "按天计 · 高频");
        add(GuRaise.DAILY_MID.getTranslationKey(),                   "按天计 · 中频");
        add(GuRaise.DAILY_LOW.getTranslationKey(),                   "按天计 · 低频");
        add(GuRaise.BY_USAGE.getTranslationKey(),                    "按用计");
        add(GuRaise.NO_NEED_DAILY.getTranslationKey(),               "无需喂养 · 每日限次");
        add(GuRaise.NO_NEED.getTranslationKey(),                     "无需喂养");
        add(GuRaise.SINGLE_USE.getTranslationKey(),                  "一次性");
    }

    private void addGuTarget() {
        add(GuTarget.SINGLE.getTranslationKey(),                     "作用单一对象");
        add(GuTarget.SELF.getTranslationKey(),                       "作用自身");
        add(GuTarget.SELF_BODY.getTranslationKey(),                  "作用自身肉体");
        add(GuTarget.SELF_APERTURE.getTranslationKey(),              "作用自身空窍");
        add(GuTarget.SELF_MIND.getTranslationKey(),                  "作用自身脑海");
        add(GuTarget.SELF_SOUL.getTranslationKey(),                  "作用自身魂魄");
        add(GuTarget.TERRAIN.getTranslationKey(),                    "作用地形");
        add(GuTarget.GU.getTranslationKey(),                         "作用蛊虫");
    }

    private void addGuAmplify() {
        add(Objects.requireNonNull(GuAmplify.ATTACK.getTranslationKey()),   "功倍蛊增幅伤害");
        add(Objects.requireNonNull(GuAmplify.SHIELD.getTranslationKey()),   "功倍蛊增幅护盾");
        add(Objects.requireNonNull(GuAmplify.DURATION.getTranslationKey()), "功倍蛊增幅时长");
    }

    private void addSkin() {
        add(Skin.NATIVE,          "原生");
        add(Skin.JADE_SKIN,       "玉皮");
        add(Skin.WHITE_JADE_SKIN, "白玉皮");
        add(Skin.BRONZE_SKIN_1,   "一转铜皮");
        add(Skin.BRONZE_SKIN_2,   "二转铜皮");
        add(Skin.BRONZE_SKIN_3,   "三转铜皮");
        add(Skin.BRONZE_SKIN_4,   "古铜皮");
        add(Skin.IRON_SKIN_1,     "一转铁皮");
        add(Skin.IRON_SKIN_2,     "二转铁皮");
        add(Skin.IRON_SKIN_3,     "三转铁皮");
        add(Skin.IRON_SKIN_4,     "精铁皮");
    }

    private void addShield() {
        add(ShieldType.HEAVENLY_MUGWORT, "天蓬");
    }

    private void addTendon() {
        add(Tendon.NATIVE,         "原生");
        add(Tendon.STEEL_TENDON_3, "三转钢筋");
        add(Tendon.STEEL_TENDON_4, "四转钢筋");
    }

    private void addBone() {
        add(Bone.NATIVE,      "原生");
        add(Bone.IRON_BONE_3, "三转铁骨");
        add(Bone.IRON_BONE_4, "四转铁骨");
    }

    private void addFlesh() {
        add(Flesh.NATIVE, "原生");
    }

    private void addBodyPart() {
        add(BodyPart.HEAD,      "头");
        add(BodyPart.TORSO,     "躯干");
        add(BodyPart.RIGHT_ARM, "右臂");
        add(BodyPart.LEFT_ARM,  "左臂");
        add(BodyPart.RIGHT_LEG, "右腿");
        add(BodyPart.LEFT_LEG,  "左腿");
    }

    private void addOrgan() {
        add(Organ.EYES,  "眼");
        add(Organ.EARS,  "耳");
        add(Organ.NOSE,  "鼻");
        add(Organ.MOUTH, "口");
    }

    private void addAppendage() {
        add(Appendage.WINGS, "翼");
        add(Appendage.TAIL,  "尾");
        add(Appendage.HORNS, "角");
    }

    private void addInjury() {
        add(Injury.NONE,     "无伤");
        add(Injury.LIGHT,    "轻伤");
        add(Injury.MODERATE, "中伤");
        add(Injury.SEVERE,   "重伤");
        add(Injury.CRIPPLED, "残缺");
    }

    private void addBeastStrength() {
        add(BeastStrength.WHITE_BOAR, "白豕");
        add(BeastStrength.BLACK_BOAR, "黑豕");
        add(BeastStrength.BEAR,       "熊");
        add(BeastStrength.TIGER,      "虎");
        add(BeastStrength.STONE_TURTLE,    "石龟");
        add(BeastStrength.GALLOPING_HORSE, "驰马");
        add(BeastStrength.GREEN_BULL,      "青牛");
        add(BeastStrength.BROWN_BEAR,      "棕熊");
    }

    private void addStrengthPathBranch() {
        add(StrengthPathBranch.BEAST_STRENGTH_PHANTOM,       "兽力虚影流");
        add(StrengthPathBranch.HUMAN_JUN_STRENGTH,           "人力钧力流");
        add(StrengthPathBranch.ATMOSPHERIC_HEAVEN_AND_EARTH, "气象天地流");
        add(StrengthPathBranch.NORMAL,                       "基础力道");
    }

    private void addHumanStrength() {
        add(HumanStrength.JIN,     "斤");
        add(HumanStrength.TEN_JIN, "十斤");
        add(HumanStrength.JUN,     "钧");
        add(HumanStrength.TEN_JUN, "十钧");
        add(HumanStrength.HUNDRED_JUN, "百钧");
    }

    private void addTitle() {
        add(Title.MORTAL,      "凡人");
        add(Title.GU_MASTER,   "蛊师");
        add(Title.GU_IMMORTAL, "蛊仙");
    }

    private void addRank() {
        add(Rank.NONE,  "");
        add(Rank.ONE,   "一转");
        add(Rank.TWO,   "二转");
        add(Rank.THREE, "三转");
        add(Rank.FOUR,  "四转");
        add(Rank.FIVE,  "五转");
        add(Rank.SIX,   "六转");
        add(Rank.SEVEN, "七转");
        add(Rank.EIGHT, "八转");
        add(Rank.NINE,  "九转");
    }

    private void addStage() {
        add(Stage.NONE,    "");
        add(Stage.INITIAL, "初阶");
        add(Stage.MIDDLE,  "中阶");
        add(Stage.UPPER,   "高阶");
        add(Stage.PEAK,    "巅峰");
    }

    private void addApertureStatus() {
        add(ApertureStatus.NORMAL, "正常");
        add(ApertureStatus.DEAD,   "死窍");
    }

    private void addRegion() {
        add(Region.CENTRAL_CONTINENT, "中州");
        add(Region.SOUTHERN_BORDER,   "南疆");
        add(Region.WESTERN_DESERT,    "西漠");
        add(Region.EASTERN_SEA,       "东海");
        add(Region.NORTHERN_PLAINS,   "北原");
    }

    private void addTalent() {
        add(Talent.TEN_EXTREMES, "十绝天资");
        add(Talent.FIRST,        "甲等资质");
        add(Talent.SECOND,       "乙等资质");
        add(Talent.THIRD,        "丙等资质");
        add(Talent.FOURTH,       "丁等资质");
        add(Talent.NONE,         "未觉醒");
    }

    private void addPhysique() {
        add(Physique.ZOMBIE,           "僵尸");
        add(Physique.TEMPORARY_ZOMBIE, "临时僵尸化");
        add(Physique.EXTREME,          "十绝体");
    }

    private void addRace() {
        add(Race.HUMAN,       "人族");
        add(Race.HAIRY_MEN,   "毛民");
        add(Race.EGGMEN,      "蛋人");
        add(Race.ROCKMEN,     "石人");
        add(Race.FEATHERMEN,  "羽民");
        add(Race.INKMEN,      "墨人");
        add(Race.MINIMEN,     "小人");
        add(Race.MERMEN,      "鲛人");
        add(Race.BEASTMEN,    "兽人");
        add(Race.DRAGONMEN,   "龙人");
        add(Race.MUSHROOMMEN, "菇人");
        add(Race.SNOWMEN,     "雪人");
    }

    private void addTenExtreme() {
        add(ExtremePhysique.NONE,                               "");
        add(ExtremePhysique.VERDANT_GREAT_SUN,                  "太日阳莽体");
        add(ExtremePhysique.DESOLATE_ANCIENT_MOON,              "古月阴荒体");
        add(ExtremePhysique.NORTHERN_DARK_ICE_SOUL,             "北冥冰魄体");
        add(ExtremePhysique.BOUNDLESS_FOREST_SAMSARA,           "森海轮回体");
        add(ExtremePhysique.BLAZING_GLORY_LIGHTNING_BRILLIANCE, "炎煌雷泽体");
        add(ExtremePhysique.MYRIAD_GOLD_WONDROUS_ESSENCE,       "万金妙华体");
        add(ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL,        "大力真武体");
        add(ExtremePhysique.CAREFREE_WISDOM_HEART,              "逍遥智心体");
        add(ExtremePhysique.PROFOUND_EARTH_ORIGIN,              "厚土元央体");
        add(ExtremePhysique.UNIVERSE_GREAT_DERIVATION,          "宇宙大衍体");
        add(ExtremePhysique.PURE_DREAM_REALITY_SEEKER,          "纯梦求真体");
    }

    private void addPathEffectCategory() {
        add(PathEffectCategory.BENEFICIAL, "流派增益");
        add(PathEffectCategory.HARMFUL,    "流派减益");
    }

    private void addEffectCarrier() {
        add(EffectCarrier.APERTURE, "空窍");
        add(EffectCarrier.BODY,     "肉体");
        add(EffectCarrier.SOUL,     "魂魄");
        add(EffectCarrier.MIND,     "脑海");
    }

    private void addBeastStrengthFamily() {
        add(BeastStrengthFamily.BOAR, "猪");
        add(BeastStrengthFamily.OX,   "牛");
        add(BeastStrengthFamily.BEAR, "熊");
        add(BeastStrengthFamily.TIGER, "虎");
        add(BeastStrengthFamily.TURTLE, "龟");
        add(BeastStrengthFamily.HORSE, "马");
    }

    private void addPath() {
        add(GuPath.HEAVEN,         "天道");
        add(GuPath.RULE,           "律道");
        add(GuPath.SPACE,          "宇道");
        add(GuPath.TIME,           "宙道");
        add(GuPath.HUMAN,          "人道");
        add(GuPath.METAL,          "金道");
        add(GuPath.WOOD,           "木道");
        add(GuPath.WATER,          "水道");
        add(GuPath.FIRE,           "火道");
        add(GuPath.EARTH,          "土道");
        add(GuPath.ICE_SNOW,       "冰雪道");
        add(GuPath.LIGHTNING,      "雷道");
        add(GuPath.CLOUD,          "云道");
        add(GuPath.QI,             "气道");
        add(GuPath.SOUND,          "音道");
        add(GuPath.LIGHT,          "光道");
        add(GuPath.DARK,           "暗道");
        add(GuPath.MOON,           "月道");
        add(GuPath.POISON,         "毒道");
        add(GuPath.STRENGTH,       "力道");
        add(GuPath.DREAM,          "梦道");
        add(GuPath.REFINEMENT,     "炼道");
        add(GuPath.WISDOM,         "智道");
        add(GuPath.INFORMATION,    "信道");
        add(GuPath.THEFT,          "偷道");
        add(GuPath.LUCK,           "运道");
        add(GuPath.KILLING,        "杀道");
        add(GuPath.BLOOD,          "血道");
        add(GuPath.SOUL,           "魂道");
        add(GuPath.ENSLAVEMENT,    "奴道");
        add(GuPath.FOOD,           "食道");
        add(GuPath.FORMATION,      "阵道");
        add(GuPath.PAINTING,       "画道");
        add(GuPath.TRANSFORMATION, "变化道");
    }

    private void addAttainment() {
        add(GuAttainment.NONE,                      "无");
        add(GuAttainment.ORDINARY,                  "普通");
        add(GuAttainment.QUASI_MASTER,              "准大师");
        add(GuAttainment.MASTER,                    "大师");
        add(GuAttainment.QUASI_GRANDMASTER,         "准宗师");
        add(GuAttainment.GRANDMASTER,               "宗师");
        add(GuAttainment.QUASI_GREAT_GRANDMASTER,   "准大宗师");
        add(GuAttainment.GREAT_GRANDMASTER,         "大宗师");
        add(GuAttainment.QUASI_SUPREME_GRANDMASTER, "准无上大宗师");
        add(GuAttainment.SUPREME_GRANDMASTER,       "无上大宗师");
    }

    private void addSoulTier() {
        add(SoulTier.ONE,              "一人魂");
        add(SoulTier.TEN,              "十人魂");
        add(SoulTier.HUNDRED,          "百人魂");
        add(SoulTier.THOUSAND,         "千人魂");
        add(SoulTier.TEN_THOUSAND,     "万人魂");
        add(SoulTier.HUNDRED_THOUSAND, "十万人魂");
        add(SoulTier.MILLION,          "百万人魂");
        add(SoulTier.TEN_MILLION,      "千万人魂");
        add(SoulTier.HUNDRED_MILLION,  "亿人魂");
    }

    private void addWisdomType() {
        add(MindPoolType.THOUGHTS, "念");
        add(MindPoolType.WILLS,    "意");
        add(MindPoolType.EMOTIONS, "情");
    }

    private void addBrilliance() {
        add(Brilliance.ORDINARY,    "才情普通");
        add(Brilliance.DECENT,      "才情尚可");
        add(Brilliance.DISTINCTIVE, "才情不俗");
        add(Brilliance.OUTSTANDING, "才情卓越");
        add(Brilliance.UNRIVALED,   "才情旷世");
    }

    private void addThoughtTag() {
        add(ThoughtTag.NATURAL, "自然念");
        add(ThoughtTag.EVIL,    "恶念");
    }
    //endregion
}
