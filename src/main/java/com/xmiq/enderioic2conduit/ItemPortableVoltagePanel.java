package com.xmiq.enderioic2conduit;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

public class ItemPortableVoltagePanel extends Item {
    public ItemPortableVoltagePanel() {
        setRegistryName(EUConduitMod.MODID, "portable_voltage_panel");
        setUnlocalizedName(EUConduitMod.MODID + ".portable_voltage_panel");
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(1);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (!player.isSneaking() || BlockVoltagePanel.findConduit(world, pos) == null) {
            return EnumActionResult.PASS;
        }
        if (!world.isRemote) {
            NBTTagCompound tag = player.getHeldItem(hand).getOrCreateSubCompound("VoltageLink");
            tag.setLong("Position", pos.toLong());
            tag.setInteger("Dimension", world.provider.getDimension());
            player.sendStatusMessage(new TextComponentString("EU conduit linked"), true);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        NBTTagCompound tag = stack.getSubCompound("VoltageLink");
        if (tag == null || tag.getInteger("Dimension") != world.provider.getDimension()) {
            if (!world.isRemote) {
                player.sendStatusMessage(new TextComponentString("Link to an EU conduit in this dimension"), true);
            }
        } else if (player instanceof EntityPlayerMP) {
            PacketVoltageReport.send((EntityPlayerMP) player, BlockPos.fromLong(tag.getLong("Position")), true, false);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
