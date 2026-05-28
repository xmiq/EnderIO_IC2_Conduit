package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.enderio.core.api.client.render.IWidgetIcon;
import com.enderio.core.api.client.render.IWidgetMap;

import net.minecraft.util.ResourceLocation;

public enum EUConduitIcon implements IWidgetIcon {

    PANEL("eu_conduit_panel.png"),
    LV_TRANSFORMER_FILTER("lv_transformer_filter.png"),
    STATUS_UNKNOWN("eu_status_unknown.png"),
    STATUS_WARNING("eu_warning.png"),
    STATUS_OK("eu_status_ok.png");

    private final IWidgetMap map;

    EUConduitIcon(@Nonnull String texture) {
        map = new IWidgetMap.WidgetMapImpl(
            16,
            new ResourceLocation(EUConduitMod.MODID, "textures/blocks/" + texture));
    }

    @Override
    public int getX() {
        return 0;
    }

    @Override
    public int getY() {
        return 0;
    }

    @Override
    public int getWidth() {
        return 16;
    }

    @Override
    public int getHeight() {
        return 16;
    }

    @Override
    @Nullable
    public IWidgetIcon getOverlay() {
        return null;
    }

    @Override
    @Nonnull
    public IWidgetMap getMap() {
        return map;
    }
}
