package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;

import crazypants.enderio.base.conduit.IConduitBundle;
import io.netty.buffer.ByteBuf;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketEURefreshPanel implements IMessage {

    private BlockPos pos = BlockPos.ORIGIN;
    private EnumFacing dir = EnumFacing.DOWN;

    public PacketEURefreshPanel() {
    }

    public PacketEURefreshPanel(@Nonnull EUConduit conduit, @Nonnull EnumFacing dir) {
        this.pos = conduit.getBundle().getLocation();
        this.dir = dir;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        dir = EnumFacing.getFront(buf.readByte());
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeByte(dir.getIndex());
    }

    public static class Handler implements IMessageHandler<PacketEURefreshPanel, IMessage> {

        @Override
        public IMessage onMessage(PacketEURefreshPanel message, MessageContext ctx) {
            ctx.getServerHandler().player.getServerWorld().addScheduledTask(() -> {
                TileEntity tile = ctx.getServerHandler().player.world.getTileEntity(message.pos);
                if (tile instanceof IConduitBundle) {
                    IEUConduit conduit = ((IConduitBundle) tile).getConduit(IEUConduit.class);
                    if (conduit instanceof EUConduit) {
                        ((EUConduit) conduit).updateMachineVoltageCache(message.dir);
                    }
                }
            });
            return null;
        }
    }
}
