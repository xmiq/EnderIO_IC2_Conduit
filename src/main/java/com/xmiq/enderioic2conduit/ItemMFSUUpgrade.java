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

/**
 * Item shown in inventories for the MFSU storage buffer upgrade.
 */
public class ItemMFSUUpgrade extends ItemFunctionUpgrade {

    /**
     * Creates the item, assigns it to the Misc creative tab, and limits stacks to 16 like other storage upgrades.
     */
    public ItemMFSUUpgrade() {
        super(MFSUUpgradeObject.INSTANCE, FunctionUpgrade.INVENTORY_PANEL);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(16);
    }

    /**
     * Minimal EnderIO mod-object metadata needed by ItemFunctionUpgrade.
     */
    private enum MFSUUpgradeObject implements IModObjectBase {
        INSTANCE;

        /**
         * Returns the translation key prefix used by lang files for the item name.
         */
        @Override
        @Nonnull
        public String getUnlocalisedName() {
            return EUConduitMod.MODID + ".mfsu_upgrade";
        }

        /**
         * Returns the registry ID Forge uses to identify this item.
         */
        @Override
        @Nonnull
        public ResourceLocation getRegistryName() {
            return new ResourceLocation(EUConduitMod.MODID, "mfsu_upgrade");
        }

        /**
         * This item does not create a tile entity, so EnderIO gets null here.
         */
        @Override
        @Nullable
        public IModTileEntity getTileEntity() {
            return null;
        }

        /**
         * This mod object is an item only, so it does not create a block.
         */
        @Override
        @Nonnull
        public Function<IModObject, Block> getBlockCreator() {
            return modObject -> null;
        }

        /**
         * The item instance is constructed directly in EUConduitMod, so EnderIO does not create it here.
         */
        @Override
        @Nonnull
        public BiFunction<IModObject, Block, Item> getItemCreator() {
            return (modObject, block) -> null;
        }
    }
}
