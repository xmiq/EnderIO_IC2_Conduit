package com.xmiq.enderioic2conduit;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketVoltageReport implements IMessage {
    private NBTTagCompound report;

    public PacketVoltageReport() {
    }

    static EUConduit resolveAnchor(EntityPlayerMP player, BlockPos origin, boolean portable) {
        if (portable) {
            for (ItemStack stack : player.getHeldEquipment()) {
                if (stack.getItem() == EUConduitMod.PORTABLE_VOLTAGE_PANEL) {
                    NBTTagCompound link = stack.getSubCompound("VoltageLink");
                    if (link != null && link.getInteger("Dimension") == player.dimension
                            && origin.equals(BlockPos.fromLong(link.getLong("Position")))) {
                        return BlockVoltagePanel.findConduit(player.world, origin);
                    }
                }
            }
            return null;
        }
        if (player.getDistanceSqToCenter(origin) > 64D || !player.world.isBlockLoaded(origin)) {
            return null;
        }
        IBlockState state = player.world.getBlockState(origin);
        return state.getBlock() == EUConduitMod.VOLTAGE_PANEL_BLOCK
            ? BlockVoltagePanel.findConduit(player.world, BlockVoltagePanel.getConduitPosition(state, origin))
            : null;
    }

    static void send(EntityPlayerMP player, BlockPos origin, boolean portable, boolean update) {
        EUConduit conduit = resolveAnchor(player, origin, portable);
        NBTTagList rows = new NBTTagList();
        if (conduit != null) {
            if (conduit.getNetwork() instanceof EUConduitNetwork) {
                for (EUConduit member : ((EUConduitNetwork) conduit.getNetwork()).getConduits()) {
                    appendMachineSides(rows, member);
                }
            } else {
                appendMachineSides(rows, conduit);
            }
        }
        PacketVoltageReport message = new PacketVoltageReport();
        message.report = new NBTTagCompound();
        message.report.setLong("Origin", origin.toLong());
        message.report.setBoolean("Portable", portable);
        message.report.setBoolean("Update", update);
        message.report.setBoolean("Connected", conduit != null);
        message.report.setTag("Rows", rows);
        EUConduitMod.NETWORK.sendTo(message, player);
    }

    private static void appendMachineSides(NBTTagList rows, EUConduit conduit) {
        BlockPos pos = conduit.getBundle().getLocation();
        for (EnumFacing side : EnumFacing.VALUES) {
            String trip = conduit.getVoltageTrip(side);
            String machine = conduit.getBundle().getBundleworld().isBlockLoaded(pos.offset(side))
                ? conduit.getConnectedMachineName(side) : null;
            if (machine == null) {
                machine = trip;
            }
            if (machine != null) {
                EUConduit.VoltageReading reading = conduit.getVoltageReading(side);
                NBTTagCompound row = new NBTTagCompound();
                row.setLong("Pos", pos.toLong());
                row.setByte("Side", (byte) side.getIndex());
                row.setString("Name", machine);
                row.setBoolean("Trip", trip != null);
                row.setBoolean("Measured", reading != null);
                row.setDouble("In", reading == null ? conduit.getCachedSourceVoltage(side) : reading.input);
                row.setDouble("Out", reading == null ? conduit.getCachedTransferVoltage(side) : reading.output);
                row.setDouble("Limit", reading == null ? conduit.getCachedMachineVoltageLimit(side) : reading.limit);
                row.setDouble("EstimatedOut", conduit.getCachedTransferVoltage(side));
                row.setBoolean("Insert", conduit.getConnectionMode(side).acceptsOutput());
                row.setBoolean("Extract", conduit.getConnectionMode(side).acceptsInput());
                row.setByte("Mode", (byte) conduit.getRedstoneMode(side).ordinal());
                rows.appendTag(row);
            }
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        report = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeTag(buf, report);
    }

    public static class Handler implements IMessageHandler<PacketVoltageReport, IMessage> {
        @Override
        public IMessage onMessage(PacketVoltageReport message, MessageContext context) {
            Minecraft.getMinecraft().addScheduledTask(() -> GuiVoltagePanel.show(message.report));
            return null;
        }
    }
}
