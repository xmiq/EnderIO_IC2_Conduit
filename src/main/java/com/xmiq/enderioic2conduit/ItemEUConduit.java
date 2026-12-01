package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;

import crazypants.enderio.base.BlockEio;
import crazypants.enderio.base.conduit.ConduitDisplayMode;
import crazypants.enderio.base.conduit.IConduit;
import crazypants.enderio.base.conduit.IConduitBundle;
import crazypants.enderio.base.conduit.IServerConduit;
import crazypants.enderio.base.conduit.geom.Offset;
import crazypants.enderio.base.conduit.registry.ConduitBuilder;
import crazypants.enderio.base.conduit.registry.ConduitRegistry;
import crazypants.enderio.base.gui.IconEIO;
import crazypants.enderio.conduits.conduit.AbstractItemConduit;
import crazypants.enderio.conduits.conduit.ItemConduitSubtype;
import crazypants.enderio.base.conduit.ConduitUtil;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class ItemEUConduit extends AbstractItemConduit {

    public ItemEUConduit() {
        this("eu_conduit");
    }

    protected ItemEUConduit(@Nonnull String name) {
        super(name, new ItemConduitSubtype(name, EUConduitMod.MODID + ":" + name));
    }

    public static void registerConduitType() {
        ConduitRegistry.register(ConduitBuilder.start()
            .setUUID(new ResourceLocation(EUConduitMod.MODID, "eu"))
            .setClass(IEUConduit.class)
            .setOffsets(Offset.NORTH_UP, Offset.NORTH_UP, Offset.NORTH_WEST, Offset.WEST_UP)
            .build()
            .setUUID(new ResourceLocation(EUConduitMod.MODID, "eu_conduit"))
            .setClass(EUConduit.class)
            .build()
            .finish());
        ConduitDisplayMode.registerDisplayMode(new ConduitDisplayMode(
            IEUConduit.class,
            EUConduitIcon.PANEL,
            EUConduitIcon.PANEL));
    }

    @Override
    @Nonnull
    public Class<? extends IConduit> getBaseConduitType() {
        return IEUConduit.class;
    }

    @Override
    public IServerConduit createConduit(@Nonnull ItemStack item, @Nonnull EntityPlayer player) {
        return new EUConduit();
    }

    @Override
    @Nonnull
    public EnumActionResult onItemUseFirst(@Nonnull EntityPlayer player, @Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing side,
            float hitX, float hitY, float hitZ, @Nonnull EnumHand hand) {
        if (player.isSneaking()) {
            return EnumActionResult.PASS;
        }

        IConduitBundle clickedBundle = BlockEio.getAnyTileEntity(world, pos, IConduitBundle.class);
        if (clickedBundle == null || clickedBundle.getConduit(getBaseConduitType()) == null) {
            return super.onItemUseFirst(player, world, pos, side, hitX, hitY, hitZ, hand);
        }

        ItemStack held = player.getHeldItem(hand);
        BlockPos placeAt = pos.offset(side);
        IConduitBundle targetBundle = BlockEio.getAnyTileEntity(world, placeAt, IConduitBundle.class);
        if (targetBundle != null) {
            if (targetBundle.hasType(getBaseConduitType())) {
                return EnumActionResult.PASS;
            }
            if (!world.isRemote && targetBundle.addConduit(createConduit(held, player))) {
                ConduitUtil.playBreakSound(SoundType.METAL, world, placeAt);
                shrinkHeldItem(player, held);
            }
            return EnumActionResult.SUCCESS;
        }

        IBlockState conduitState = ConduitRegistry.getConduitModObjectNN().getBlockNN().getDefaultState();
        if (!canPlaceBundleAt(held, conduitState, player, world, placeAt, side)) {
            return EnumActionResult.PASS;
        }

        if (!world.isRemote && world.setBlockState(placeAt, conduitState, 1)) {
            IConduitBundle newBundle = BlockEio.getAnyTileEntity(world, placeAt, IConduitBundle.class);
            if (newBundle != null && newBundle.addConduit(createConduit(held, player))) {
                ConduitUtil.playBreakSound(SoundType.METAL, world, placeAt);
                shrinkHeldItem(player, held);
            }
        }
        return EnumActionResult.SUCCESS;
    }

    private boolean canPlaceBundleAt(@Nonnull ItemStack held, @Nonnull IBlockState blockToPlace, @Nonnull EntityPlayer player, @Nonnull World world,
            @Nonnull BlockPos pos, @Nonnull EnumFacing side) {
        if (held.isEmpty() || !player.canPlayerEdit(pos, side, held)) {
            return false;
        }
        return world.mayPlace(blockToPlace.getBlock(), pos, false, side, player);
    }

    private void shrinkHeldItem(@Nonnull EntityPlayer player, @Nonnull ItemStack held) {
        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }
    }

    @Override
    public boolean shouldHideFacades(@Nonnull ItemStack stack, @Nonnull EntityPlayer player) {
        return true;
    }
}
