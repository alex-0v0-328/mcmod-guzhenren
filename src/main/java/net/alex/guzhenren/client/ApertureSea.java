package net.alex.guzhenren.client;

import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Stage;
import org.jetbrains.annotations.Nullable;

/**
 * 真元海配色表：B 面板空窍插图与 HUD 真元条共用。
 * <ul>
 *   <li>共 20 种境界配色，色号按 {@code (转 - 1) × 4 + 阶} 计算（初 0、中 1、高 2、巅峰 3）；每种配色四阶由暗到亮为
 *       深、中、浅、浪尖。未开窍或六转及以上没有配色（{@link #getColors} 返回 {@code null}）。</li>
 *   <li>同转同色系，小境界越高越深越浓；三转白银例外，越高越亮越淡（Alex 定）。</li>
 *   <li>精炼真元是同转下一小境界的真元，{@link #getRefinedColors} 取下一小境界的配色（Alex 定）；巅峰不能精炼，退回本
 *       境界配色。</li>
 *   <li>{@link #getRefinedRing} 取精炼流光外圈的底色：下一小境界那一格，明度固定、只带一点本阶色调，巅峰与无配色时返回
 *       {@link #NO_RING}。</li>
 * </ul>
 */

public final class ApertureSea {

    public static final int MID = 1;
    public static final int NO_RING = 0;
    private static final int STAGES = 4;
    private static final int[][] COLORS = {
            { 0xFF4A7B61, 0xFF82AF87, 0xFFB5D5AE, 0xFFECFBE4 },
            { 0xFF1F6B4F, 0xFF5D9F70, 0xFF96C495, 0xFFD2E7CB },
            { 0xFF005842, 0xFF318F5C, 0xFF75B37E, 0xFFB8D4B4 },
            { 0xFF024435, 0xFF027B50, 0xFF52A26A, 0xFF9EC19F },
            { 0xFF985A5F, 0xFFD48B83, 0xFFF8B9A9, 0xFFFFF2ED },
            { 0xFF8E3F4C, 0xFFCC6F6A, 0xFFEF9E8E, 0xFFFFD5C8 },
            { 0xFF80223C, 0xFFC05155, 0xFFE38276, 0xFFF1BCAF },
            { 0xFF6D0330, 0xFFB23144, 0xFFD66761, 0xFFE1A599 },
            { 0xFF465064, 0xFF708298, 0xFF97AABC, 0xFFCDD9E2 },
            { 0xFF525969, 0xFF7F8C9D, 0xFFA6B5C2, 0xFFDBE4EB },
            { 0xFF5E636E, 0xFF8D96A2, 0xFFB5BFC9, 0xFFE9EFF4 },
            { 0xFF6A6D74, 0xFF9BA0A8, 0xFFC3CAD0, 0xFFF5F9FC },
            { 0xFF7A6F3A, 0xFFB89E64, 0xFFE0C896, 0xFFFFF4DE },
            { 0xFF805012, 0xFFB18538, 0xFFD1B270, 0xFFEFDEBC },
            { 0xFF6F3B03, 0xFFA76C07, 0xFFC6994A, 0xFFDCC89F },
            { 0xFF5B2901, 0xFF945707, 0xFFBD7F20, 0xFFCEB185 },
            { 0xFF73649B, 0xFFB291D0, 0xFFE0BBEF, 0xFFFDF0FF },
            { 0xFF5F4E96, 0xFF9F79CB, 0xFFCDA2E7, 0xFFF0D4F8 },
            { 0xFF4B388E, 0xFF8B61C5, 0xFFB98ADE, 0xFFDCBEEA },
            { 0xFF381F85, 0xFF7649BD, 0xFFA473D4, 0xFFC7A8DB },
    };
    private static final int[] RINGS = {
            0xFFB8CAB9, 0xFFB6CABB, 0xFFB5CABC, 0xFFB4CABE,
            0xFFD7BDBA, 0xFFD7BDBB, 0xFFD7BDBC, 0xFFD7BDBD,
            0xFFBFC5CC, 0xFFBFC5CC, 0xFFBFC5CC, 0xFFC0C4CC,
            0xFFCDC3AF, 0xFFCFC2AF, 0xFFD1C1B0, 0xFFD2C0B1,
            0xFFC9BFD4, 0xFFC8C0D4, 0xFFC7C0D5, 0xFFC6C0D6,
    };

    private ApertureSea() {}

    public static int @Nullable [] getColors(Aperture aperture) {
        int index = getIndex(aperture);
        return index < 0 ? null : COLORS[index];
    }

    public static int @Nullable [] getRefinedColors(Aperture aperture) {
        int index = getIndex(aperture);
        if (index < 0) return null;

        return COLORS[aperture.stage() == Stage.HIGHEST ? index : index + 1];
    }

    public static int getRefinedRing(Aperture aperture) {
        int index = getIndex(aperture);
        return index < 0 || aperture.stage() == Stage.HIGHEST ? NO_RING : RINGS[index + 1];
    }

    private static int getIndex(Aperture aperture) {
        Rank rank = aperture.rank();
        if (rank == Rank.NONE || rank.compareTo(Rank.FIVE) > 0 || aperture.stage() == Stage.NONE) return -1;

        return (rank.ordinal() - Rank.ONE.ordinal()) * STAGES + aperture.stage().ordinal() - Stage.INITIAL.ordinal();
    }
}
