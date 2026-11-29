package net.alex.guzhenren.client.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.builder.EffectIconSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link EffectIcons#create} 按规格种类分派图标扩展；分级贴图换算由 {@code GradedEffectIconGameTests} 覆盖。 */

class EffectIconsTest {

    @Test
    @DisplayName("each icon spec kind maps to its renderer, vanilla to none")
    void mapsEachKind() {
        assertNull(EffectIcons.create(EffectIconSpec.VANILLA));
        assertInstanceOf(NoEffectIcon.class, EffectIcons.create(EffectIconSpec.HIDDEN));
        ItemEffectIcon item = assertInstanceOf(ItemEffectIcon.class,
                EffectIcons.create(EffectIconSpec.item("jade_skin_gu_1")));
        assertEquals(Guzhenren.id("textures/item/jade_skin_gu_1.png"), item.getLocationFor(null));
        assertInstanceOf(GradedEffectIcon.class, EffectIcons.create(EffectIconSpec.gradedEffect("liquor_worm", 1, 4)));
    }
}
