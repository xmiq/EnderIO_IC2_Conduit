package com.xmiq.enderioic2conduit;

import crazypants.enderio.base.conduit.ConnectionMode;
import crazypants.enderio.base.machine.modes.RedstoneControlMode;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketVoltagePanelAction implements IMessage {
    static final int INSERT = 0;
    static final int EXTRACT = 1;
    static final int REDSTONE = 2;
    static final int REFRESH = 3;

    private BlockPos origin;
    private boolean portable;
    private BlockPos target;
    private int side;
    private int action;

    public PacketVoltagePanelAction() {
    }

    PacketVoltagePanelAction(BlockPos origin, boolean portable, BlockPos target, int side, int action) {
        this.origin = origin;
        this.portable = portable;
        this.target = target;
        this.side = side;
        this.action = action;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        origin = BlockPos.fromLong(buf.readLong());
        portable = buf.readBoolean();
        target = BlockPos.fromLong(buf.readLong());
        side = buf.readUnsignedByte();
        action = buf.readUnsignedByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(origin.toLong());
        buf.writeBoolean(portable);
        buf.writeLong(target.toLong());
        buf.writeByte(side);
        buf.writeByte(action);
    }

    private void apply(EntityPlayerMP player) {
        EUConduit anchor = PacketVoltageReport.resolveAnchor(player, origin, portable);
        if (anchor == null || action > REFRESH || side >= EnumFacing.VALUES.length) {
            return;
        }
        if (action != REFRESH) {
            EUConduit conduit = BlockVoltagePanel.findConduit(player.world, target);
            EnumFacing face = EnumFacing.getFront(side);
            if (conduit == null || (conduit != anchor && (anchor.getNetwork() == null || conduit.getNetwork() != anchor.getNetwork()))
                    || !player.capabilities.allowEdit || !player.world.isBlockModifiable(player, target)
                    || !player.world.isBlockLoaded(target.offset(face)) || conduit.getConnectedMachineName(face) == null) {
                player.sendStatusMessage(new net.minecraft.util.text.TextComponentString("This machine connection cannot be changed here"), true);
                return;
            }
            if (action == REDSTONE) {
                if (conduit.getVoltageTrip(face) != null) {
                    conduit.retryVoltageTrip(face);
                } else {
                    int next = (conduit.getRedstoneMode(face).ordinal() + 1) % RedstoneControlMode.values().length;
                    conduit.setRedstoneMode(face, RedstoneControlMode.fromOrdinal(next));
                }
            } else {
                ConnectionMode mode = conduit.getConnectionMode(face);
                boolean output = mode.acceptsOutput() ^ (action == INSERT);
                boolean input = mode.acceptsInput() ^ (action == EXTRACT);
                ConnectionMode updated = output ? (input ? ConnectionMode.IN_OUT : ConnectionMode.OUTPUT)
                    : (input ? ConnectionMode.INPUT : ConnectionMode.DISABLED);
                conduit.setConnectionMode(face, updated);
            }
            conduit.getBundle().dirty();
        }
        PacketVoltageReport.send(player, origin, portable, true);
    }

    public static class Handler implements IMessageHandler<PacketVoltagePanelAction, IMessage> {
        @Override
        public IMessage onMessage(PacketVoltagePanelAction message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> message.apply(player));
            return null;
        }
    }
}
