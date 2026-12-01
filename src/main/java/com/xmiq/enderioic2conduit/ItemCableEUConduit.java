package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;

import crazypants.enderio.base.conduit.IServerConduit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public class ItemCableEUConduit extends ItemEUConduit {

    private final EUConduit.CableType cableType;

    public ItemCableEUConduit(@Nonnull EUConduit.CableType cableType) {
        super(cableType.getItemName());
        this.cableType = cableType;
    }

    @Override
    public IServerConduit createConduit(@Nonnull ItemStack item, @Nonnull EntityPlayer player) {
        return new EUConduit(cableType);
    }
}
