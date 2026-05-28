package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;

import crazypants.enderio.base.conduit.IConduitBundle;
import crazypants.enderio.base.machine.modes.RedstoneControlMode;
import io.netty.buffer.ByteBuf;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketEURedstoneMode implements IMessage {

    private BlockPos pos = BlockPos.ORIGIN;
    private EnumFacing dir = EnumFacing.DOWN;
    private RedstoneControlMode mode = RedstoneControlMode.IGNORE;

    public PacketEURedstoneMode() {
    }

    public PacketEURedstoneMode(@Nonnull EUConduit conduit, @Nonnull EnumFacing dir, @Nonnull RedstoneControlMode mode) {
        this.pos = conduit.getBundle().getLocation();
        this.dir = dir;
        this.mode = mode;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        dir = EnumFacing.getFront(buf.readByte());
        mode = RedstoneControlMode.fromOrdinal(buf.readByte());
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeByte(dir.getIndex());
        buf.writeByte(mode.ordinal());
    }

    public static class Handler implements IMessageHandler<PacketEURedstoneMode, IMessage> {

        @Override
        public IMessage onMessage(PacketEURedstoneMode message, MessageContext ctx) {
            ctx.getServerHandler().player.getServerWorld().addScheduledTask(() -> {
                TileEntity tile = ctx.getServerHandler().player.world.getTileEntity(message.pos);
                if (tile instanceof IConduitBundle) {
                    IEUConduit conduit = ((IConduitBundle) tile).getConduit(IEUConduit.class);
                    if (conduit instanceof EUConduit) {
                        EUConduit euConduit = (EUConduit) conduit;
                        euConduit.setRedstoneMode(message.dir, message.mode);
                        euConduit.refreshAndEnforceOutputSafety(message.dir);
                    }
                }
            });
            return null;
        }
    }
}
