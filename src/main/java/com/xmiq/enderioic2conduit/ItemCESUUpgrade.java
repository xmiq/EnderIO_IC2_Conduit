package com.xmiq.enderioic2conduit;

import java.util.function.BiFunction;
import java.util.function.Function;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import crazypants.enderio.api.IModObject;
import crazypants.enderio.api.IModTileEntity;
import crazypants.enderio.base.conduit.item.FunctionUpgrade;
import crazypants.enderio.base.conduit.item.ItemFunctionUpgrade;
import crazypants.enderio.base.init.IModObjectBase;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

public class ItemCESUUpgrade extends ItemFunctionUpgrade {

    public ItemCESUUpgrade() {
        super(CESUUpgradeObject.INSTANCE, FunctionUpgrade.INVENTORY_PANEL);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(16);
    }

    private enum CESUUpgradeObject implements IModObjectBase {
        INSTANCE;

        @Override
        @Nonnull
        public String getUnlocalisedName() {
            return EUConduitMod.MODID + ".cesu_upgrade";
        }

        @Override
        @Nonnull
        public ResourceLocation getRegistryName() {
            return new ResourceLocation(EUConduitMod.MODID, "cesu_upgrade");
        }

        @Override
        @Nullable
        public IModTileEntity getTileEntity() {
            return null;
        }

        @Override
        @Nonnull
        public Function<IModObject, Block> getBlockCreator() {
            return modObject -> null;
        }

        @Override
        @Nonnull
        public BiFunction<IModObject, Block, Item> getItemCreator() {
            return (modObject, block) -> null;
        }
    }
}
