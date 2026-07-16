package com.xmiq.enderioic2conduit;

import java.util.EnumMap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.enderio.core.api.client.gui.ITabPanel;
import com.enderio.core.common.util.NNList;
import com.enderio.core.common.vecmath.Vector4f;

import crazypants.enderio.base.conduit.ConduitUtil;
import crazypants.enderio.base.conduit.IClientConduit;
import crazypants.enderio.base.conduit.ConnectionMode;
import crazypants.enderio.base.conduit.IConduit;
import crazypants.enderio.base.conduit.IConduitNetwork;
import crazypants.enderio.base.conduit.IConduitTexture;
import crazypants.enderio.base.conduit.IGuiExternalConnection;
import crazypants.enderio.base.conduit.IConduitBundle;
import crazypants.enderio.base.conduit.geom.CollidableComponent;
import crazypants.enderio.base.filter.IFilter;
import crazypants.enderio.base.filter.capability.CapabilityFilterHolder;
import crazypants.enderio.base.filter.capability.IFilterHolder;
import crazypants.enderio.base.machine.modes.RedstoneControlMode;
import crazypants.enderio.base.render.registry.TextureRegistry;
import crazypants.enderio.conduits.conduit.AbstractConduit;
import crazypants.enderio.conduits.render.ConduitTexture;
import ic2.api.energy.EnergyNet;
import ic2.api.energy.NodeStats;
import ic2.api.energy.event.EnergyTileLoadEvent;
import ic2.api.energy.event.EnergyTileUnloadEvent;
import ic2.api.energy.tile.IEnergyAcceptor;
import ic2.api.energy.tile.IEnergyEmitter;
import ic2.api.energy.tile.IEnergySink;
import ic2.api.energy.tile.IEnergySource;
import ic2.api.energy.tile.IEnergyTile;
import ic2.api.info.ILocatable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * EnderIO conduit implementation that also acts as an IC2 energy tile.
 */
public class EUConduit extends AbstractConduit implements IEUConduit, ILocatable, IFilterHolder<IFilter> {

    // EnderIO's input filter slot is reused as the storage-upgrade slot.
    private static final int ENERGY_UPGRADE_SLOT = 0;
    // EnderIO's output filter slot is reused as the transformer-filter slot.
    private static final int TRANSFORMER_UPGRADE_SLOT = 1;
    // Texture used for the conduit side pieces in the world.
    private static final IConduitTexture GLASS_CABLE_TEXTURE = new ConduitTexture(
        TextureRegistry.registerTexture(EUConduitMod.MODID + ":blocks/eu_glass_cable", false));
    // Texture used for the conduit center core in the world.
    private static final IConduitTexture WHITE_CORE_TEXTURE = new ConduitTexture(
        TextureRegistry.registerTexture(EUConduitMod.MODID + ":blocks/eu_conduit_core", false), ConduitTexture.core(0));
    // IC2 cable loss copied from glass cable behavior.
    private static final double GLASS_CABLE_LOSS = 0.025D;
    // Maximum packet this conduit reports to IC2 as safe.
    private static final double GLASS_CABLE_MAX_PACKET = 8192D;
    // Storage capacity copied from IC2's BatBox.
    private static final double BATBOX_BUFFER_CAPACITY = 40000D;
    // Storage capacity copied from IC2's CESU.
    private static final double CESU_BUFFER_CAPACITY = 300000D;
    // Storage capacity copied from IC2's MFE.
    private static final double MFE_BUFFER_CAPACITY = 4000000D;
    // Storage capacity copied from IC2's MFSU.
    private static final double MFSU_BUFFER_CAPACITY = 40000000D;

    // EnderIO network object that groups connected EU conduits together.
    private EUConduitNetwork network;
    // Per-side redstone modes; missing values mean the default IGNORE mode.
    private final EnumMap<EnumFacing, RedstoneControlMode> rsModes = new EnumMap<EnumFacing, RedstoneControlMode>(EnumFacing.class);
    // Cached voltage limit of the adjacent machine on each side, used by the client tooltip.
    private final EnumMap<EnumFacing, Double> machineVoltageLimits = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    // Cached highest source voltage feeding the conduit network for each output side.
    private final EnumMap<EnumFacing, Double> sourceVoltages = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    // Cached display name of the strongest detected source for each output side.
    private final EnumMap<EnumFacing, String> sourceNames = new EnumMap<EnumFacing, String>(EnumFacing.class);
    // Cached voltage that this side will output after storage upgrades and transformer filters.
    private final EnumMap<EnumFacing, Double> transferVoltages = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    // These upgrades are stored as per-side flags; the item slot only chooses which flag is active.
    private final EnumMap<EnumFacing, Boolean> batBoxUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> cesuUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> mfeUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> mfsuUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    // Amount of EU stored by the storage upgrade on each side.
    private final EnumMap<EnumFacing, Double> bufferEnergy = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> lvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> mvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> hvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> evTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> lvMvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> mvHvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> hvEvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> mvHvEvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> lvMvHvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> lvMvHvEvTransformerUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    // True after this conduit has been registered with IC2's EnergyNet.
    private boolean addedToEnergyNet;
    // World remembered for safe EnergyNet unload calls.
    private World energyNetWorld;
    // Block position remembered for IC2's ILocatable implementation.
    private BlockPos energyNetPos;

    /**
     * IC2 calls this to ask whether energy may enter from a neighboring emitter on this side.
     */
    @Override
    public boolean acceptsEnergyFrom(IEnergyEmitter emitter, EnumFacing side) {
        return side == null || getConnectionMode(side).acceptsInput() && isRedstoneEnabled(side);
    }

    /**
     * IC2 calls this to ask whether energy may leave toward a neighboring acceptor on this side.
     */
    @Override
    public boolean emitsEnergyTo(IEnergyAcceptor receiver, EnumFacing side) {
        return side == null || getConnectionMode(side).acceptsOutput() && isRedstoneEnabled(side);
    }

    /**
     * IC2 calls this on sink tiles to ask how much EU this conduit buffer can accept right now.
     */
    public double getDemandedEnergy() {
        return getTotalBufferFreeCapacity();
    }

    /**
     * IC2 uses this sink tier to decide which packet voltages may enter the conduit buffer.
     */
    public int getSinkTier() {
        int tier = 0;
        for (EnumFacing dir : EnumFacing.VALUES) {
            tier = Math.max(tier, getStorageTier(dir));
        }
        return tier;
    }

    /**
     * IC2 injects EU here when this conduit is acting as a storage buffer.
     */
    public double injectEnergy(EnumFacing directionFrom, double amount, double voltage) {
        if (amount <= 0D) {
            return 0D;
        }
        if (directionFrom != null) {
            return injectEnergyIntoBuffers(directionFrom, amount, voltage);
        }
        double remaining = amount;
        for (EnumFacing dir : EnumFacing.VALUES) {
            remaining = injectEnergyIntoBuffers(dir, remaining, voltage);
            if (remaining <= 0D) {
                return 0D;
            }
        }
        return remaining;
    }

    /**
     * IC2 calls this on source tiles to ask how much stored EU this conduit can emit this tick.
     */
    public double getOfferedEnergy() {
        if (!hasActiveOutputSide()) {
            return 0D;
        }
        return Math.min(getTotalBufferEnergy(), getMaxBufferOutput());
    }

    /**
     * IC2 removes energy here after it has accepted EU from the conduit buffer.
     */
    public void drawEnergy(double amount) {
        double remaining = amount;
        int sourceTier = getSourceTier();
        if (sourceTier > 0) {
            remaining = drawEnergyFromTier(sourceTier, remaining);
            if (remaining <= 0D) {
                return;
            }
        }
        for (int tier = 4; tier >= 1 && remaining > 0D; tier--) {
            if (tier != sourceTier) {
                remaining = drawEnergyFromTier(tier, remaining);
            }
        }
    }

    /**
     * IC2 uses this source tier to decide the voltage of energy emitted from the conduit buffer.
     */
    public int getSourceTier() {
        int tier = 0;
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getBufferEnergy(dir) > 0D) {
                tier = Math.max(tier, getStorageTier(dir));
            }
        }
        return tier;
    }

    /**
     * IC2 cable API value for energy lost per block.
     */
    @Override
    public double getConductionLoss() {
        return GLASS_CABLE_LOSS;
    }

    /**
     * IC2 cable API value for how much insulation can absorb before failing.
     */
    @Override
    public double getInsulationEnergyAbsorption() {
        return GLASS_CABLE_MAX_PACKET;
    }

    /**
     * IC2 cable API value for insulation breakdown voltage.
     */
    @Override
    public double getInsulationBreakdownEnergy() {
        return GLASS_CABLE_MAX_PACKET;
    }

    /**
     * IC2 cable API value for conductor breakdown voltage.
     */
    @Override
    public double getConductorBreakdownEnergy() {
        return GLASS_CABLE_MAX_PACKET;
    }

    /**
     * Returns the conduit base output voltage before side-specific transformer logic is applied.
     */
    public double getOutputVoltage() {
        return GLASS_CABLE_MAX_PACKET;
    }

    /**
     * Reads the live IC2 EnergyNet voltage for this conduit, returning zero if IC2 cannot answer safely.
     */
    public double getTransferVoltage() {
        if (EnergyNet.instance == null) {
            return 0D;
        }
        try {
            NodeStats stats = EnergyNet.instance.getNodeStats(this);
            return stats == null ? 0D : stats.getVoltage();
        } catch (RuntimeException ignored) {
            return 0D;
        }
    }

    /**
     * Returns the strongest source voltage currently feeding the whole connected conduit network.
     */
    public double getNetworkSourceVoltage() {
        return getNetworkSourceInfo().voltage;
    }

    /**
     * Scans every conduit in the EnderIO network and finds the strongest connected IC2 source.
     */
    private SourceInfo getNetworkSourceInfo() {
        if (EnergyNet.instance == null || getBundle().getBundleworld().isRemote) {
            return SourceInfo.NONE;
        }
        SourceInfo sourceInfo = SourceInfo.NONE;
        try {
            if (network != null) {
                for (EUConduit conduit : network.getConduits()) {
                    sourceInfo = sourceInfo.max(conduit.getLocalSourceInfo());
                }
            } else {
                sourceInfo = getLocalSourceInfo();
            }
        } catch (RuntimeException ignored) {
            return SourceInfo.NONE;
        }
        return sourceInfo;
    }

    /**
     * Finds the strongest IC2 source directly connected to this conduit block.
     */
    private SourceInfo getLocalSourceInfo() {
        SourceInfo sourceInfo = SourceInfo.NONE;
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getConnectionMode(dir).acceptsInput()) {
                IEnergySource source = getConnectedEnergySource(dir);
                if (source != null) {
                    double voltage = EnergyNet.instance.getPowerFromTier(source.getSourceTier());
                    sourceInfo = sourceInfo.max(new SourceInfo(voltage, getEnergySourceName(dir, source)));
                }
            }
        }
        return sourceInfo;
    }

    /**
     * Returns a human-readable name for a detected IC2 source for tooltip display.
     */
    private String getEnergySourceName(@Nonnull EnumFacing direction, @Nonnull IEnergySource source) {
        try {
            TileEntity tile = getEnergySourceTile(direction, source);
            if (tile != null && tile.getDisplayName() != null) {
                String name = tile.getDisplayName().getUnformattedText();
                if (!name.isEmpty()) {
                    return name;
                }
            }
        } catch (RuntimeException ignored) {
        }
        String className = source.getClass().getSimpleName();
        return className.isEmpty() ? source.getClass().getName() : className;
    }

    /**
     * Finds the tile entity that represents the energy source on the given side.
     */
    @Nullable
    private TileEntity getEnergySourceTile(@Nonnull EnumFacing direction, @Nonnull IEnergySource source) {
        TileEntity tile = getAdjacentTile(direction);
        return tile != null ? tile : source instanceof TileEntity ? (TileEntity) source : null;
    }

    /**
     * Reads the tile entity adjacent to this conduit on the given side.
     */
    @Nullable
    private TileEntity getAdjacentTile(@Nonnull EnumFacing direction) {
        return getBundle().getBundleworld().getTileEntity(getBundle().getLocation().offset(direction));
    }

    /**
     * Returns the maximum safe voltage tier for the machine connected to a side, or -1 when unknown.
     */
    public double getConnectedMachineVoltageLimit(@Nonnull EnumFacing direction) {
        IEnergySink sink = getConnectedEnergySink(direction);
        if (sink == null || EnergyNet.instance == null) {
            return -1D;
        }
        return EnergyNet.instance.getPowerFromTier(sink.getSinkTier());
    }

    /**
     * Returns the last server-sent machine voltage limit cached for the GUI.
     */
    public double getCachedMachineVoltageLimit(@Nonnull EnumFacing direction) {
        Double voltage = machineVoltageLimits.get(direction);
        return voltage == null ? -1D : voltage.doubleValue();
    }

    /**
     * Returns the last server-sent output voltage cached for the GUI.
     */
    public double getCachedTransferVoltage(@Nonnull EnumFacing direction) {
        Double voltage = transferVoltages.get(direction);
        return voltage == null ? 0D : voltage.doubleValue();
    }

    /**
     * Returns the last server-sent source voltage cached for the GUI.
     */
    public double getCachedSourceVoltage(@Nonnull EnumFacing direction) {
        Double voltage = sourceVoltages.get(direction);
        return voltage == null ? 0D : voltage.doubleValue();
    }

    /**
     * Returns how much EU is stored in the buffer upgrade on one side.
     */
    public double getBufferEnergy(@Nonnull EnumFacing direction) {
        Double energy = bufferEnergy.get(direction);
        return energy == null ? 0D : energy.doubleValue();
    }

    /**
     * Returns the storage capacity of the buffer upgrade on one side, or zero if none is installed.
     */
    public double getBufferCapacity(@Nonnull EnumFacing direction) {
        if (hasMFSUUpgrade(direction)) {
            return MFSU_BUFFER_CAPACITY;
        }
        if (hasMFEUpgrade(direction)) {
            return MFE_BUFFER_CAPACITY;
        }
        if (hasCESUUpgrade(direction)) {
            return CESU_BUFFER_CAPACITY;
        }
        if (hasBatBoxUpgrade(direction)) {
            return BATBOX_BUFFER_CAPACITY;
        }
        return 0D;
    }

    /**
     * Returns how full one side's buffer is from 0.0 to 1.0 for GUI display.
     */
    public double getBufferFillRatio(@Nonnull EnumFacing direction) {
        double capacity = getBufferCapacity(direction);
        return capacity <= 0D ? 0D : getBufferEnergy(direction) / capacity;
    }

    /**
     * Stores a clamped EU amount in one side's buffer and syncs the client when it changes.
     */
    private void setBufferEnergy(@Nonnull EnumFacing direction, double energy) {
        double clamped = Math.max(0D, Math.min(energy, getBufferCapacity(direction)));
        Double oldEnergy = bufferEnergy.get(direction);
        if (clamped <= 0D) {
            if (oldEnergy != null) {
                bufferEnergy.remove(direction);
                setClientStateDirty();
            }
            return;
        }
        if (oldEnergy == null || Double.compare(oldEnergy.doubleValue(), clamped) != 0) {
            bufferEnergy.put(direction, clamped);
            setClientStateDirty();
        }
    }

    /**
     * Returns the sum of all per-side buffer energy stored in this conduit.
     */
    private double getTotalBufferEnergy() {
        double energy = 0D;
        for (EnumFacing dir : EnumFacing.VALUES) {
            energy += getBufferEnergy(dir);
        }
        return energy;
    }

    /**
     * Returns the sum of all empty space in installed per-side buffers.
     */
    private double getTotalBufferFreeCapacity() {
        double freeCapacity = 0D;
        for (EnumFacing dir : EnumFacing.VALUES) {
            freeCapacity += Math.max(0D, getBufferCapacity(dir) - getBufferEnergy(dir));
        }
        return freeCapacity;
    }

    /**
     * Returns the highest per-tick output of any buffer side that currently contains EU.
     */
    private double getMaxBufferOutput() {
        double output = 0D;
        if (EnergyNet.instance == null) {
            return output;
        }
        for (EnumFacing dir : EnumFacing.VALUES) {
            int tier = getStorageTier(dir);
            if (tier > 0 && getBufferEnergy(dir) > 0D && getConnectionMode(dir).acceptsOutput() && isRedstoneEnabled(dir)) {
                double sourceVoltage = EnergyNet.instance.getPowerFromTier(tier);
                output = Math.max(output, getOutputVoltageForDirection(dir, sourceVoltage));
            }
        }
        return output;
    }

    /**
     * Returns true when at least one side is configured to output EU and redstone allows it.
     */
    private boolean hasActiveOutputSide() {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getConnectionMode(dir).acceptsOutput() && isRedstoneEnabled(dir)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds incoming EU to installed storage buffers and returns any amount that did not fit.
     */
    private double injectEnergyIntoBuffers(@Nonnull EnumFacing directionFrom, double amount, double voltage) {
        double remaining = injectEnergyIntoBuffer(directionFrom, amount, voltage);
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (remaining <= 0D) {
                return 0D;
            }
            if (dir != directionFrom) {
                remaining = injectEnergyIntoBuffer(dir, remaining, voltage);
            }
        }
        return remaining;
    }

    /**
     * Adds incoming EU to one storage buffer and returns any amount that did not fit.
     */
    private double injectEnergyIntoBuffer(@Nonnull EnumFacing direction, double amount, double voltage) {
        int tier = getStorageTier(direction);
        if (tier <= 0 || EnergyNet.instance == null) {
            return amount;
        }
        if (voltage > EnergyNet.instance.getPowerFromTier(tier)) {
            return amount;
        }
        double capacity = getBufferCapacity(direction);
        double stored = getBufferEnergy(direction);
        double accepted = Math.min(amount, capacity - stored);
        if (accepted > 0D) {
            setBufferEnergy(direction, stored + accepted);
        }
        return amount - accepted;
    }

    /**
     * Removes stored EU from buffers of one IC2 tier and returns the amount still needed.
     */
    private double drawEnergyFromTier(int tier, double amount) {
        double remaining = amount;
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getStorageTier(dir) == tier) {
                double stored = getBufferEnergy(dir);
                if (stored > 0D) {
                    double drawn = Math.min(stored, remaining);
                    setBufferEnergy(dir, stored - drawn);
                    remaining -= drawn;
                    if (remaining <= 0D) {
                        return 0D;
                    }
                }
            }
        }
        return remaining;
    }

    /**
     * Pulls EU from IC2 sources connected to this conduit network into installed storage upgrades.
     */
    private void chargeBuffersFromConnectedSources() {
        if (EnergyNet.instance == null || getTotalBufferFreeCapacity() <= 0D) {
            return;
        }
        if (network != null) {
            for (EUConduit conduit : network.getConduits()) {
                chargeBuffersFromLocalSources(conduit);
                if (getTotalBufferFreeCapacity() <= 0D) {
                    return;
                }
            }
        } else {
            chargeBuffersFromLocalSources(this);
        }
    }

    /**
     * Pulls EU from IC2 sources connected to this conduit network into output sides without storage upgrades.
     */
    private void transferEnergyToUnbufferedSinks() {
        if (EnergyNet.instance == null) {
            return;
        }
        if (network != null) {
            for (EUConduit conduit : network.getConduits()) {
                transferEnergyFromLocalSourcesToUnbufferedSinks(conduit);
            }
        } else {
            transferEnergyFromLocalSourcesToUnbufferedSinks(this);
        }
    }

    /**
     * Pulls EU from sources directly attached to one conduit block and offers it to unbuffered output sides.
     */
    private void transferEnergyFromLocalSourcesToUnbufferedSinks(@Nonnull EUConduit sourceConduit) {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (!sourceConduit.getConnectionMode(dir).acceptsInput() || !sourceConduit.isRedstoneEnabled(dir)) {
                continue;
            }
            IEnergySource source = sourceConduit.getConnectedEnergySource(dir);
            if (source == null || !source.emitsEnergyTo(sourceConduit, dir.getOpposite())) {
                continue;
            }
            double offered = source.getOfferedEnergy();
            if (offered <= 0D) {
                continue;
            }
            double sourceVoltage = EnergyNet.instance.getPowerFromTier(source.getSourceTier());
            double remaining = offerEnergyToUnbufferedSinks(sourceConduit, dir, offered, sourceVoltage);
            double accepted = offered - remaining;
            if (accepted > 0D) {
                source.drawEnergy(accepted);
            }
        }
    }

    /**
     * Pulls EU from sources directly attached to one conduit block.
     */
    private void chargeBuffersFromLocalSources(@Nonnull EUConduit sourceConduit) {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (!sourceConduit.getConnectionMode(dir).acceptsInput() || !sourceConduit.isRedstoneEnabled(dir)) {
                continue;
            }
            IEnergySource source = sourceConduit.getConnectedEnergySource(dir);
            if (source == null || !source.emitsEnergyTo(sourceConduit, dir.getOpposite())) {
                continue;
            }
            double offered = source.getOfferedEnergy();
            if (offered <= 0D) {
                continue;
            }
            double voltage = EnergyNet.instance.getPowerFromTier(source.getSourceTier());
            double accepted = offered - injectEnergyIntoBuffers(dir, offered, voltage);
            if (accepted > 0D) {
                source.drawEnergy(accepted);
            }
        }
    }

    /**
     * Offers source EU to all unbuffered output sides in this conduit network.
     */
    private double offerEnergyToUnbufferedSinks(@Nonnull EUConduit sourceConduit, @Nonnull EnumFacing sourceDirection, double amount, double sourceVoltage) {
        double remaining = amount;
        if (network != null) {
            for (EUConduit conduit : network.getConduits()) {
                remaining = conduit.offerEnergyToLocalUnbufferedSinks(sourceConduit, sourceDirection, remaining, sourceVoltage);
                if (remaining <= 0D) {
                    return 0D;
                }
            }
            return remaining;
        }
        return offerEnergyToLocalUnbufferedSinks(sourceConduit, sourceDirection, remaining, sourceVoltage);
    }

    /**
     * Offers source EU to output sides on this conduit that do not have storage upgrades.
     */
    private double offerEnergyToLocalUnbufferedSinks(@Nonnull EUConduit sourceConduit, @Nonnull EnumFacing sourceDirection, double amount, double sourceVoltage) {
        double remaining = amount;
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (remaining <= 0D) {
                return 0D;
            }
            if (this == sourceConduit && dir == sourceDirection) {
                continue;
            }
            if (getStorageTier(dir) > 0 || !getConnectionMode(dir).acceptsOutput() || !isRedstoneEnabled(dir)) {
                continue;
            }
            IEnergySink sink = getConnectedEnergySink(dir);
            if (sink == null || !sink.acceptsEnergyFrom(this, dir.getOpposite())) {
                continue;
            }
            double voltage = getOutputVoltageForDirection(dir, sourceVoltage);
            double demand = sink.getDemandedEnergy();
            if (voltage <= 0D || demand <= 0D) {
                continue;
            }
            double amountToInject = Math.min(remaining, Math.min(demand, voltage));
            double rejected = sink.injectEnergy(dir.getOpposite(), amountToInject, voltage);
            double accepted = amountToInject - rejected;
            if (accepted > 0D) {
                remaining -= accepted;
            }
        }
        return remaining;
    }

    /**
     * Pushes stored EU into IC2 sinks attached to the same conduit side as each buffer.
     */
    private void dischargeBuffersToAttachedSinks() {
        if (EnergyNet.instance == null || getTotalBufferEnergy() <= 0D) {
            return;
        }
        for (EnumFacing dir : EnumFacing.VALUES) {
            int tier = getStorageTier(dir);
            double stored = getBufferEnergy(dir);
            if (tier <= 0 || stored <= 0D || !getConnectionMode(dir).acceptsOutput() || !isRedstoneEnabled(dir)) {
                continue;
            }
            IEnergySink sink = getConnectedEnergySink(dir);
            if (sink == null || !sink.acceptsEnergyFrom(this, dir.getOpposite())) {
                continue;
            }
            double sourceVoltage = EnergyNet.instance.getPowerFromTier(tier);
            double voltage = getOutputVoltageForDirection(dir, sourceVoltage);
            double offered = Math.min(stored, voltage);
            double demand = sink.getDemandedEnergy();
            if (offered <= 0D || demand <= 0D) {
                continue;
            }
            double amount = Math.min(offered, demand);
            double rejected = sink.injectEnergy(dir.getOpposite(), amount, voltage);
            double accepted = amount - rejected;
            if (accepted > 0D) {
                setBufferEnergy(dir, stored - accepted);
            }
        }
    }

    /**
     * Returns the last server-sent source name cached for the GUI.
     */
    @Nonnull
    public String getCachedSourceName(@Nonnull EnumFacing direction) {
        String name = sourceNames.get(direction);
        return name == null || name.isEmpty() ? "none detected" : name;
    }

    /**
     * Uses cached values to tell the client GUI whether the output voltage is unsafe.
     */
    public boolean isCachedTransferUnsafeForMachine(@Nonnull EnumFacing direction) {
        double machineLimit = getCachedMachineVoltageLimit(direction);
        return machineLimit >= 0D && getCachedTransferVoltage(direction) > machineLimit;
    }

    /**
     * Uses live server values to tell whether this side should be disabled for safety.
     */
    public boolean isTransferUnsafeForMachine(@Nonnull EnumFacing direction) {
        double machineLimit = getConnectedMachineVoltageLimit(direction);
        return machineLimit >= 0D && getOutputVoltageForDirection(direction) > machineLimit;
    }

    /**
     * Returns true when this side has an upgrade that makes this conduit actively shape output voltage.
     */
    private boolean hasOutputVoltageUpgrade(@Nonnull EnumFacing direction) {
        return getStorageTier(direction) > 0
            || hasLvTransformerUpgrade(direction)
            || hasMvTransformerUpgrade(direction)
            || hasHvTransformerUpgrade(direction)
            || hasEvTransformerUpgrade(direction)
            || hasLvMvTransformerUpgrade(direction)
            || hasMvHvTransformerUpgrade(direction)
            || hasHvEvTransformerUpgrade(direction)
            || hasMvHvEvTransformerUpgrade(direction)
            || hasLvMvHvTransformerUpgrade(direction)
            || hasLvMvHvEvTransformerUpgrade(direction);
    }

    /**
     * Recomputes and stores all voltage tooltip values for one side on the server.
     */
    public void updateMachineVoltageCache(@Nonnull EnumFacing direction) {
        if (getBundle().getBundleworld().isRemote) {
            return;
        }
        double machineLimit = getConnectedMachineVoltageLimit(direction);
        boolean changed = false;
        if (machineLimit >= 0D) {
            changed |= putIfChanged(machineVoltageLimits, direction, machineLimit);
        } else {
            changed |= machineVoltageLimits.remove(direction) != null;
        }
        SourceInfo sourceInfo = getNetworkSourceInfo();
        changed |= putIfChanged(sourceVoltages, direction, sourceInfo.voltage);
        changed |= putIfChanged(sourceNames, direction, sourceInfo.name);
        changed |= putIfChanged(transferVoltages, direction, getOutputVoltageForDirection(direction, sourceInfo.voltage));
        if (changed) {
            setClientStateDirty();
        }
    }

    /**
     * Refreshes voltage tooltip caches for every side currently configured as an output.
     */
    private void updateAllVoltageCaches() {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getConnectionMode(dir).acceptsOutput()) {
                updateMachineVoltageCache(dir);
            }
        }
    }

    /**
     * Stores a double cache value only when it changed, so client syncs are not spammed.
     */
    private boolean putIfChanged(@Nonnull EnumMap<EnumFacing, Double> map, @Nonnull EnumFacing direction, double value) {
        Double oldValue = map.get(direction);
        if (oldValue != null && Double.compare(oldValue.doubleValue(), value) == 0) {
            return false;
        }
        map.put(direction, value);
        return true;
    }

    /**
     * Stores a string cache value only when it changed, so client syncs are not spammed.
     */
    private boolean putIfChanged(@Nonnull EnumMap<EnumFacing, String> map, @Nonnull EnumFacing direction, @Nonnull String value) {
        String oldValue = map.get(direction);
        if (value.equals(oldValue)) {
            return false;
        }
        map.put(direction, value);
        return true;
    }

    /**
     * Calculates the voltage this conduit will output on a side using the current network source.
     */
    public double getOutputVoltageForDirection(@Nonnull EnumFacing direction) {
        return getOutputVoltageForDirection(direction, getNetworkSourceVoltage());
    }

    /**
     * Applies transformer filters and storage upgrades to a known source voltage for one side.
     */
    private double getOutputVoltageForDirection(@Nonnull EnumFacing direction, double voltage) {
        if (EnergyNet.instance == null) {
            return voltage;
        }
        double lvVoltage = EnergyNet.instance.getPowerFromTier(1);
        double mvVoltage = EnergyNet.instance.getPowerFromTier(2);
        double hvVoltage = EnergyNet.instance.getPowerFromTier(3);
        double evVoltage = EnergyNet.instance.getPowerFromTier(4);
        double transformedVoltage = voltage;
        if (hasLvMvHvEvTransformerUpgrade(direction) && Double.compare(voltage, evVoltage) == 0) {
            transformedVoltage = lvVoltage;
        } else if (hasMvHvEvTransformerUpgrade(direction) && Double.compare(voltage, evVoltage) == 0) {
            transformedVoltage = mvVoltage;
        } else if (hasHvEvTransformerUpgrade(direction) && Double.compare(voltage, evVoltage) == 0) {
            transformedVoltage = hvVoltage;
        } else if (hasEvTransformerUpgrade(direction) && Double.compare(voltage, evVoltage) == 0) {
            transformedVoltage = hvVoltage;
        } else if (hasLvMvHvTransformerUpgrade(direction) && Double.compare(voltage, hvVoltage) == 0) {
            transformedVoltage = lvVoltage;
        } else if (hasMvHvTransformerUpgrade(direction) && Double.compare(voltage, hvVoltage) == 0) {
            transformedVoltage = mvVoltage;
        } else if (hasLvMvTransformerUpgrade(direction) && Double.compare(voltage, mvVoltage) == 0) {
            transformedVoltage = lvVoltage;
        } else if (hasLvTransformerUpgrade(direction) && Double.compare(voltage, mvVoltage) == 0) {
            transformedVoltage = lvVoltage;
        } else if (hasHvTransformerUpgrade(direction) && Double.compare(voltage, hvVoltage) == 0) {
            transformedVoltage = mvVoltage;
        } else if (hasMvTransformerUpgrade(direction) && Double.compare(voltage, hvVoltage) == 0) {
            transformedVoltage = mvVoltage;
        }
        // BatBox and CESU upgrades only apply after any transformer filter has already stepped voltage down.
        if (hasBatBoxUpgrade(direction) && Double.compare(transformedVoltage, lvVoltage) == 0) {
            return lvVoltage;
        }
        if (hasCESUUpgrade(direction) && Double.compare(transformedVoltage, mvVoltage) == 0) {
            return mvVoltage;
        }
        if (hasMFEUpgrade(direction) && Double.compare(transformedVoltage, hvVoltage) == 0) {
            return hvVoltage;
        }
        if (hasMFSUUpgrade(direction) && Double.compare(transformedVoltage, evVoltage) == 0) {
            return evVoltage;
        }
        return transformedVoltage;
    }

    /**
     * Returns the IC2 voltage tier of the storage upgrade on one side.
     */
    private int getStorageTier(@Nonnull EnumFacing direction) {
        if (hasMFSUUpgrade(direction)) {
            return 4;
        }
        if (hasMFEUpgrade(direction)) {
            return 3;
        }
        if (hasCESUUpgrade(direction)) {
            return 2;
        }
        if (hasBatBoxUpgrade(direction)) {
            return 1;
        }
        return 0;
    }

    /**
     * Returns true when this side has the BatBox storage upgrade installed.
     */
    public boolean hasBatBoxUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(batBoxUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the CESU storage upgrade installed.
     */
    public boolean hasCESUUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(cesuUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the MFE storage upgrade installed.
     */
    public boolean hasMFEUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mfeUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the MFSU storage upgrade installed.
     */
    public boolean hasMFSUUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mfsuUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the single-step LV transformer filter installed.
     */
    public boolean hasLvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the single-step MV transformer filter installed.
     */
    public boolean hasMvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the single-step HV transformer filter installed.
     */
    public boolean hasHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(hvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the single-step EV transformer filter installed.
     */
    public boolean hasEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(evTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined LV/MV transformer filter installed.
     */
    public boolean hasLvMvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined MV/HV transformer filter installed.
     */
    public boolean hasMvHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvHvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined HV/EV transformer filter installed.
     */
    public boolean hasHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(hvEvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined MV/HV/EV transformer filter installed.
     */
    public boolean hasMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvHvEvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined LV/MV/HV transformer filter installed.
     */
    public boolean hasLvMvHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvHvTransformerUpgrades.get(direction));
    }

    /**
     * Returns true when this side has the combined LV/MV/HV/EV transformer filter installed.
     */
    public boolean hasLvMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvHvEvTransformerUpgrades.get(direction));
    }

    /**
     * Enables or removes the BatBox storage upgrade flag for one side.
     */
    public void setBatBoxUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            batBoxUpgrades.put(direction, Boolean.TRUE);
        } else {
            batBoxUpgrades.remove(direction);
        }
        setBufferEnergy(direction, getBufferEnergy(direction));
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the CESU storage upgrade flag for one side.
     */
    public void setCESUUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            cesuUpgrades.put(direction, Boolean.TRUE);
        } else {
            cesuUpgrades.remove(direction);
        }
        setBufferEnergy(direction, getBufferEnergy(direction));
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the MFE storage upgrade flag for one side.
     */
    public void setMFEUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mfeUpgrades.put(direction, Boolean.TRUE);
        } else {
            mfeUpgrades.remove(direction);
        }
        setBufferEnergy(direction, getBufferEnergy(direction));
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the MFSU storage upgrade flag for one side.
     */
    public void setMFSUUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mfsuUpgrades.put(direction, Boolean.TRUE);
        } else {
            mfsuUpgrades.remove(direction);
        }
        setBufferEnergy(direction, getBufferEnergy(direction));
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the LV transformer filter flag for one side.
     */
    public void setLvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the MV transformer filter flag for one side.
     */
    public void setMvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the HV transformer filter flag for one side.
     */
    public void setHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            hvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            hvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the EV transformer filter flag for one side.
     */
    public void setEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            evTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            evTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined LV/MV transformer filter flag for one side.
     */
    public void setLvMvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined MV/HV transformer filter flag for one side.
     */
    public void setMvHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvHvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvHvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined HV/EV transformer filter flag for one side.
     */
    public void setHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            hvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            hvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined MV/HV/EV transformer filter flag for one side.
     */
    public void setMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvHvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvHvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined LV/MV/HV transformer filter flag for one side.
     */
    public void setLvMvHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvHvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvHvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * Enables or removes the combined LV/MV/HV/EV transformer filter flag for one side.
     */
    public void setLvMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvHvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvHvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    /**
     * EnderIO asks for real filter objects here; this conduit only stores upgrade item stacks, so it returns null.
     */
    @Override
    @Nullable
    public IFilter getFilter(int filterIndex, int directionIndex) {
        return null;
    }

    /**
     * EnderIO calls this when a real filter object changes; this conduit ignores it because it only uses item stacks.
     */
    @Override
    public void setFilter(int filterIndex, EnumFacing direction, @Nonnull IFilter filter) {
    }

    /**
     * Returns the upgrade item currently displayed in an EnderIO filter slot for one side.
     */
    @Override
    @Nonnull
    public ItemStack getFilterStack(int filterIndex, EnumFacing direction) {
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasBatBoxUpgrade(direction)) {
            return new ItemStack(EUConduitMod.BATBOX_UPGRADE);
        }
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasCESUUpgrade(direction)) {
            return new ItemStack(EUConduitMod.CESU_UPGRADE);
        }
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasMFEUpgrade(direction)) {
            return new ItemStack(EUConduitMod.MFE_UPGRADE);
        }
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasMFSUUpgrade(direction)) {
            return new ItemStack(EUConduitMod.MFSU_UPGRADE);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasLvMvHvEvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.LV_MV_HV_EV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasMvHvEvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.MV_HV_EV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasHvEvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.HV_EV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasLvMvHvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.LV_MV_HV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasMvHvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.MV_HV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasLvMvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.LV_MV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasEvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.EV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasMvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.MV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasHvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.HV_TRANSFORMER_FILTER);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasLvTransformerUpgrade(direction)) {
            return new ItemStack(EUConduitMod.LV_TRANSFORMER_FILTER);
        }
        return ItemStack.EMPTY;
    }

    /**
     * Converts the item placed in an EnderIO filter slot into this conduit's per-side upgrade flags.
     */
    @Override
    public void setFilterStack(int filterIndex, EnumFacing direction, @Nonnull ItemStack stack) {
        if (!stack.isEmpty()) {
            if (isStorageUpgrade(stack)) {
                setStorageUpgrade(direction, stack);
                return;
            }
            if (isTransformerUpgrade(stack)) {
                setTransformerUpgrade(direction, stack);
                return;
            }
        }
        if (filterIndex == ENERGY_UPGRADE_SLOT) {
            // The insert-side slot stores one storage upgrade, or clears both when emptied.
            setStorageUpgrade(direction, stack);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT) {
            // The extract-side slot stores one transformer filter, or clears all filters when emptied.
            setTransformerUpgrade(direction, stack);
        }
    }

    /**
     * Returns true when the stack is one of the storage upgrade items.
     */
    private boolean isStorageUpgrade(@Nonnull ItemStack stack) {
        return stack.getItem() == EUConduitMod.BATBOX_UPGRADE
            || stack.getItem() == EUConduitMod.CESU_UPGRADE
            || stack.getItem() == EUConduitMod.MFE_UPGRADE
            || stack.getItem() == EUConduitMod.MFSU_UPGRADE;
    }

    /**
     * Returns true when the stack is one of the transformer filter items.
     */
    private boolean isTransformerUpgrade(@Nonnull ItemStack stack) {
        return stack.getItem() == EUConduitMod.LV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.MV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.HV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.EV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.LV_MV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.MV_HV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.HV_EV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.MV_HV_EV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.LV_MV_HV_TRANSFORMER_FILTER
            || stack.getItem() == EUConduitMod.LV_MV_HV_EV_TRANSFORMER_FILTER;
    }

    /**
     * Applies exactly one storage upgrade item to a side, or clears storage when the stack is empty.
     */
    private void setStorageUpgrade(@Nonnull EnumFacing direction, @Nonnull ItemStack stack) {
        setBatBoxUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.BATBOX_UPGRADE);
        setCESUUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.CESU_UPGRADE);
        setMFEUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.MFE_UPGRADE);
        setMFSUUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.MFSU_UPGRADE);
    }

    /**
     * Applies exactly one transformer filter item to a side, or clears transformer filters when the stack is empty.
     */
    private void setTransformerUpgrade(@Nonnull EnumFacing direction, @Nonnull ItemStack stack) {
        setLvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.LV_TRANSFORMER_FILTER);
        setMvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.MV_TRANSFORMER_FILTER);
        setHvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.HV_TRANSFORMER_FILTER);
        setEvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.EV_TRANSFORMER_FILTER);
        setLvMvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.LV_MV_TRANSFORMER_FILTER);
        setMvHvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.MV_HV_TRANSFORMER_FILTER);
        setHvEvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.HV_EV_TRANSFORMER_FILTER);
        setMvHvEvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.MV_HV_EV_TRANSFORMER_FILTER);
        setLvMvHvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.LV_MV_HV_TRANSFORMER_FILTER);
        setLvMvHvEvTransformerUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.LV_MV_HV_EV_TRANSFORMER_FILTER);
    }

    /**
     * Tells EnderIO which internal filter index is shown as the insert-side slot.
     */
    @Override
    public int getInputFilterIndex() {
        return ENERGY_UPGRADE_SLOT;
    }

    /**
     * Tells EnderIO which internal filter index is shown as the extract-side slot.
     */
    @Override
    public int getOutputFilterIndex() {
        return TRANSFORMER_UPGRADE_SLOT;
    }

    /**
     * Allows only storage upgrades in insert and transformer filters in extract.
     */
    @Override
    public boolean isFilterUpgradeAccepted(@Nonnull ItemStack stack, boolean isInput) {
        return isStorageUpgrade(stack) || isTransformerUpgrade(stack);
    }

    /**
     * Disables unsafe output sides by switching their redstone mode to NEVER.
     */
    private void enforceOutputVoltageSafety() {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (hasOutputVoltageUpgrade(dir) && getConnectionMode(dir).acceptsOutput() && getRedstoneMode(dir) != RedstoneControlMode.NEVER
                    && isTransferUnsafeForMachine(dir)) {
                setRedstoneMode(dir, RedstoneControlMode.NEVER);
            }
        }
    }

    /**
     * Refreshes one side's voltage cache and immediately disables that side if it would overvolt the machine.
     */
    public void refreshAndEnforceOutputSafety(@Nonnull EnumFacing direction) {
        if (getBundle().getBundleworld().isRemote) {
            return;
        }
        updateMachineVoltageCache(direction);
        if (hasOutputVoltageUpgrade(direction) && getConnectionMode(direction).acceptsOutput() && getRedstoneMode(direction) != RedstoneControlMode.NEVER
                && isTransferUnsafeForMachine(direction)) {
            setRedstoneMode(direction, RedstoneControlMode.NEVER);
        }
    }

    /**
     * IC2 cable hook for removing insulation; this conduit has no separate insulation item to remove.
     */
    @Override
    public void removeInsulation() {
    }

    /**
     * IC2 cable hook for removing the conductor; this conduit has no separate conductor item to remove.
     */
    @Override
    public void removeConductor() {
    }

    /**
     * Creates the item stack dropped when the conduit block itself is picked or broken.
     */
    @Override
    @Nonnull
    public ItemStack createItem() {
        return new ItemStack(EUConduitMod.EU_CONDUIT_ITEM);
    }

    /**
     * Returns the conduit item plus every installed per-side upgrade when the block is broken.
     */
    @Override
    @Nonnull
    public NNList<ItemStack> getDrops() {
        NNList<ItemStack> drops = new NNList<ItemStack>(createItem());
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (hasBatBoxUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.BATBOX_UPGRADE));
            }
            if (hasCESUUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.CESU_UPGRADE));
            }
            if (hasMFEUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.MFE_UPGRADE));
            }
            if (hasMFSUUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.MFSU_UPGRADE));
            }
            if (hasLvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.LV_TRANSFORMER_FILTER));
            }
            if (hasMvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.MV_TRANSFORMER_FILTER));
            }
            if (hasHvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.HV_TRANSFORMER_FILTER));
            }
            if (hasEvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.EV_TRANSFORMER_FILTER));
            }
            if (hasLvMvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.LV_MV_TRANSFORMER_FILTER));
            }
            if (hasMvHvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.MV_HV_TRANSFORMER_FILTER));
            }
            if (hasHvEvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.HV_EV_TRANSFORMER_FILTER));
            }
            if (hasMvHvEvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.MV_HV_EV_TRANSFORMER_FILTER));
            }
            if (hasLvMvHvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.LV_MV_HV_TRANSFORMER_FILTER));
            }
            if (hasLvMvHvEvTransformerUpgrade(dir)) {
                drops.add(new ItemStack(EUConduitMod.LV_MV_HV_EV_TRANSFORMER_FILTER));
            }
        }
        return drops;
    }

    /**
     * Returns the shared conduit interface class EnderIO uses to group conduit types.
     */
    @Override
    @Nonnull
    public Class<? extends IConduit> getBaseConduitType() {
        return IEUConduit.class;
    }

    /**
     * Tells EnderIO whether the block next to this side is an IC2 energy tile we can connect to.
     */
    @Override
    public boolean canConnectToExternal(@Nonnull EnumFacing direction, boolean ignoreConnectionMode) {
        ConnectionMode connectionMode = getConnectionMode(direction);
        if (!ignoreConnectionMode && !connectionMode.isActive()) {
            return false;
        }

        World world = getBundle().getBundleworld();
        BlockPos pos = getBundle().getLocation().offset(direction);
        if (!world.isRemote && EnergyNet.instance != null) {
            IEnergyTile energyTile = EnergyNet.instance.getSubTile(world, pos);
            if (energyTile == null) {
                energyTile = EnergyNet.instance.getTile(world, pos);
            }
            if (energyTile instanceof IEnergyAcceptor || energyTile instanceof IEnergyEmitter) {
                return true;
            }
        }

        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof IEnergyTile || tile instanceof IEnergyAcceptor || tile instanceof IEnergyEmitter;
    }

    /**
     * Returns the adjacent IC2 sink, meaning a machine that can receive EU.
     */
    @Nullable
    private IEnergySink getConnectedEnergySink(@Nonnull EnumFacing direction) {
        try {
            IEnergyTile energyTile = getConnectedEnergyTile(direction);
            if (energyTile instanceof IEnergySink) {
                return (IEnergySink) energyTile;
            }

            TileEntity tile = getBundle().getBundleworld().getTileEntity(getBundle().getLocation().offset(direction));
            return tile instanceof IEnergySink ? (IEnergySink) tile : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /**
     * Returns the adjacent IC2 source, meaning a machine that can emit EU.
     */
    @Nullable
    private IEnergySource getConnectedEnergySource(@Nonnull EnumFacing direction) {
        try {
            IEnergyTile energyTile = getConnectedEnergyTile(direction);
            if (energyTile instanceof IEnergySource) {
                return (IEnergySource) energyTile;
            }

            TileEntity tile = getBundle().getBundleworld().getTileEntity(getBundle().getLocation().offset(direction));
            return tile instanceof IEnergySource ? (IEnergySource) tile : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /**
     * Looks up the adjacent IC2 EnergyNet tile, including IC2 sub-tiles for multiblock-like machines.
     */
    @Nullable
    private IEnergyTile getConnectedEnergyTile(@Nonnull EnumFacing direction) {
        if (EnergyNet.instance == null) {
            return null;
        }
        World world = getBundle().getBundleworld();
        BlockPos pos = getBundle().getLocation().offset(direction);
        IEnergyTile energyTile = EnergyNet.instance.getSubTile(world, pos);
        return energyTile == null ? EnergyNet.instance.getTile(world, pos) : energyTile;
    }

    /**
     * Stores a new redstone mode for one side and reloads IC2 networking so the change takes effect.
     */
    public void setRedstoneMode(@Nonnull EnumFacing dir, @Nonnull RedstoneControlMode mode) {
        if (getRedstoneMode(dir) == mode) {
            return;
        }
        if (mode == RedstoneControlMode.IGNORE) {
            rsModes.remove(dir);
        } else {
            rsModes.put(dir, mode);
        }
        reloadEnergyNet();
        setClientStateDirty();
    }

    /**
     * Reads the redstone mode for one side, defaulting to IGNORE when none was saved.
     */
    @Nonnull
    public RedstoneControlMode getRedstoneMode(@Nonnull EnumFacing dir) {
        RedstoneControlMode mode = rsModes.get(dir);
        return mode == null ? RedstoneControlMode.IGNORE : mode;
    }

    /**
     * Asks EnderIO whether the saved redstone mode currently allows this side to conduct.
     */
    private boolean isRedstoneEnabled(@Nonnull EnumFacing dir) {
        return ConduitUtil.isRedstoneControlModeMet(this, getRedstoneMode(dir), com.enderio.core.common.util.DyeColor.RED, dir);
    }

    /**
     * Saves redstone modes, voltage tooltip caches, and installed upgrades into Minecraft NBT.
     */
    @Override
    public void writeToNBT(@Nonnull NBTTagCompound nbtRoot) {
        super.writeToNBT(nbtRoot);
        for (EnumFacing dir : EnumFacing.VALUES) {
            RedstoneControlMode mode = rsModes.get(dir);
            if (mode != null) {
                nbtRoot.setShort("euRsMode." + dir.name(), (short) mode.ordinal());
            }
            Double machineLimit = machineVoltageLimits.get(dir);
            if (machineLimit != null) {
                nbtRoot.setDouble("euMachineLimit." + dir.name(), machineLimit.doubleValue());
            }
            Double sourceVoltage = sourceVoltages.get(dir);
            if (sourceVoltage != null) {
                nbtRoot.setDouble("euSourceVoltage." + dir.name(), sourceVoltage.doubleValue());
            }
            String sourceName = sourceNames.get(dir);
            if (sourceName != null) {
                nbtRoot.setString("euSourceName." + dir.name(), sourceName);
            }
            Double transferVoltage = transferVoltages.get(dir);
            if (transferVoltage != null) {
                nbtRoot.setDouble("euTransferVoltage." + dir.name(), transferVoltage.doubleValue());
            }
            if (hasBatBoxUpgrade(dir)) {
                nbtRoot.setBoolean("euBatBox." + dir.name(), true);
            }
            if (hasCESUUpgrade(dir)) {
                nbtRoot.setBoolean("euCESU." + dir.name(), true);
            }
            if (hasMFEUpgrade(dir)) {
                nbtRoot.setBoolean("euMFE." + dir.name(), true);
            }
            if (hasMFSUUpgrade(dir)) {
                nbtRoot.setBoolean("euMFSU." + dir.name(), true);
            }
            Double buffer = bufferEnergy.get(dir);
            if (buffer != null) {
                nbtRoot.setDouble("euBuffer." + dir.name(), buffer.doubleValue());
            }
            if (hasLvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euLvTransformer." + dir.name(), true);
            }
            if (hasMvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euMvTransformer." + dir.name(), true);
            }
            if (hasHvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euHvTransformer." + dir.name(), true);
            }
            if (hasEvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euEvTransformer." + dir.name(), true);
            }
            if (hasLvMvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euLvMvTransformer." + dir.name(), true);
            }
            if (hasMvHvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euMvHvTransformer." + dir.name(), true);
            }
            if (hasHvEvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euHvEvTransformer." + dir.name(), true);
            }
            if (hasMvHvEvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euMvHvEvTransformer." + dir.name(), true);
            }
            if (hasLvMvHvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euLvMvHvTransformer." + dir.name(), true);
            }
            if (hasLvMvHvEvTransformerUpgrade(dir)) {
                nbtRoot.setBoolean("euLvMvHvEvTransformer." + dir.name(), true);
            }
        }
    }

    /**
     * Loads redstone modes, voltage tooltip caches, and installed upgrades from Minecraft NBT.
     */
    @Override
    public void readFromNBT(@Nonnull NBTTagCompound nbtRoot) {
        super.readFromNBT(nbtRoot);
        rsModes.clear();
        machineVoltageLimits.clear();
        sourceVoltages.clear();
        sourceNames.clear();
        transferVoltages.clear();
        batBoxUpgrades.clear();
        cesuUpgrades.clear();
        mfeUpgrades.clear();
        mfsuUpgrades.clear();
        bufferEnergy.clear();
        lvTransformerUpgrades.clear();
        mvTransformerUpgrades.clear();
        hvTransformerUpgrades.clear();
        evTransformerUpgrades.clear();
        lvMvTransformerUpgrades.clear();
        mvHvTransformerUpgrades.clear();
        hvEvTransformerUpgrades.clear();
        mvHvEvTransformerUpgrades.clear();
        lvMvHvTransformerUpgrades.clear();
        lvMvHvEvTransformerUpgrades.clear();
        for (EnumFacing dir : EnumFacing.VALUES) {
            String key = "euRsMode." + dir.name();
            if (nbtRoot.hasKey(key)) {
                rsModes.put(dir, RedstoneControlMode.fromOrdinal(nbtRoot.getShort(key)));
            }
            String machineLimitKey = "euMachineLimit." + dir.name();
            if (nbtRoot.hasKey(machineLimitKey)) {
                machineVoltageLimits.put(dir, nbtRoot.getDouble(machineLimitKey));
            }
            String sourceVoltageKey = "euSourceVoltage." + dir.name();
            if (nbtRoot.hasKey(sourceVoltageKey)) {
                sourceVoltages.put(dir, nbtRoot.getDouble(sourceVoltageKey));
            }
            String sourceNameKey = "euSourceName." + dir.name();
            if (nbtRoot.hasKey(sourceNameKey)) {
                sourceNames.put(dir, nbtRoot.getString(sourceNameKey));
            }
            String transferVoltageKey = "euTransferVoltage." + dir.name();
            if (nbtRoot.hasKey(transferVoltageKey)) {
                transferVoltages.put(dir, nbtRoot.getDouble(transferVoltageKey));
            }
            String batBoxKey = "euBatBox." + dir.name();
            if (nbtRoot.getBoolean(batBoxKey)) {
                batBoxUpgrades.put(dir, Boolean.TRUE);
            }
            String cesuKey = "euCESU." + dir.name();
            if (nbtRoot.getBoolean(cesuKey)) {
                cesuUpgrades.put(dir, Boolean.TRUE);
            }
            String mfeKey = "euMFE." + dir.name();
            if (nbtRoot.getBoolean(mfeKey)) {
                mfeUpgrades.put(dir, Boolean.TRUE);
            }
            String mfsuKey = "euMFSU." + dir.name();
            if (nbtRoot.getBoolean(mfsuKey)) {
                mfsuUpgrades.put(dir, Boolean.TRUE);
            }
            String bufferKey = "euBuffer." + dir.name();
            if (nbtRoot.hasKey(bufferKey)) {
                setBufferEnergy(dir, nbtRoot.getDouble(bufferKey));
            }
            String lvTransformerKey = "euLvTransformer." + dir.name();
            if (nbtRoot.getBoolean(lvTransformerKey)) {
                lvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String mvTransformerKey = "euMvTransformer." + dir.name();
            if (nbtRoot.getBoolean(mvTransformerKey)) {
                mvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String hvTransformerKey = "euHvTransformer." + dir.name();
            if (nbtRoot.getBoolean(hvTransformerKey)) {
                hvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String evTransformerKey = "euEvTransformer." + dir.name();
            if (nbtRoot.getBoolean(evTransformerKey)) {
                evTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String lvMvTransformerKey = "euLvMvTransformer." + dir.name();
            if (nbtRoot.getBoolean(lvMvTransformerKey)) {
                lvMvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String mvHvTransformerKey = "euMvHvTransformer." + dir.name();
            if (nbtRoot.getBoolean(mvHvTransformerKey)) {
                mvHvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String hvEvTransformerKey = "euHvEvTransformer." + dir.name();
            if (nbtRoot.getBoolean(hvEvTransformerKey)) {
                hvEvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String mvHvEvTransformerKey = "euMvHvEvTransformer." + dir.name();
            if (nbtRoot.getBoolean(mvHvEvTransformerKey)) {
                mvHvEvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String lvMvHvTransformerKey = "euLvMvHvTransformer." + dir.name();
            if (nbtRoot.getBoolean(lvMvHvTransformerKey)) {
                lvMvHvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
            String lvMvHvEvTransformerKey = "euLvMvHvEvTransformer." + dir.name();
            if (nbtRoot.getBoolean(lvMvHvEvTransformerKey)) {
                lvMvHvEvTransformerUpgrades.put(dir, Boolean.TRUE);
            }
        }
    }

    /**
     * Creates a new EnderIO network object when this conduit connects to other EU conduits.
     */
    @Override
    @Nonnull
    public IConduitNetwork<?, ?> createNetworkForType() {
        return new EUConduitNetwork();
    }

    /**
     * Returns the EnderIO conduit network this conduit currently belongs to.
     */
    @Override
    @Nullable
    public IConduitNetwork<?, ?> getNetwork() {
        return network;
    }

    /**
     * Stores the EnderIO conduit network assigned by the base conduit system.
     */
    @Override
    public boolean setNetwork(@Nonnull IConduitNetwork<?, ?> network) {
        this.network = (EUConduitNetwork) network;
        return super.setNetwork(network);
    }

    /**
     * Clears the cached EnderIO conduit network when this conduit is disconnected.
     */
    @Override
    public void clearNetwork() {
        network = null;
    }

    /**
     * Exposes EnderIO's filter-holder capability so the GUI can show upgrade slots.
     */
    @Override
    public boolean hasInternalCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY || super.hasInternalCapability(capability, facing);
    }

    /**
     * Returns this conduit as the filter-holder capability when EnderIO asks for it.
     */
    @Override
    @Nullable
    public <T> T getInternalCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing facing) {
        if (capability == CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY) {
            return CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY.cast(this);
        }
        return super.getInternalCapability(capability, facing);
    }

    /**
     * Records the bundle world and position so IC2 can locate this tile even during unload handling.
     */
    @Override
    public void setBundle(@Nullable IConduitBundle tileConduitBundle) {
        if (tileConduitBundle != null) {
            energyNetWorld = tileConduitBundle.getBundleworld();
            energyNetPos = tileConduitBundle.getLocation();
        } else {
            unloadFromEnergyNet();
        }
        super.setBundle(tileConduitBundle);
    }

    /**
     * Chooses the client-side texture for either the conduit core or conduit side piece.
     */
    @Override
    @SideOnly(Side.CLIENT)
    @Nonnull
    public IConduitTexture getTextureForState(@Nonnull CollidableComponent component) {
        return component.isCore() ? WHITE_CORE_TEXTURE : GLASS_CABLE_TEXTURE;
    }

    /**
     * Returns no animated transmission texture because this conduit does not render flowing EU.
     */
    @Override
    @SideOnly(Side.CLIENT)
    @Nullable
    public IConduitTexture getTransmitionTextureForState(@Nonnull CollidableComponent component) {
        return null;
    }

    /**
     * Returns no transmission color because there is no animated transmission texture.
     */
    @Override
    @SideOnly(Side.CLIENT)
    @Nullable
    public Vector4f getTransmitionTextureColorForState(@Nonnull CollidableComponent component) {
        return null;
    }

    /**
     * Creates the client-side settings panel shown in EnderIO's external connection GUI.
     */
    @Override
    @SideOnly(Side.CLIENT)
    @Nonnull
    public ITabPanel createGuiPanel(@Nonnull IGuiExternalConnection gui, @Nonnull IClientConduit con) {
        return new EUConduitPanel(gui, con);
    }

    /**
     * Pushes updated conduit data into an already-open EU conduit settings panel.
     */
    @Override
    @SideOnly(Side.CLIENT)
    public boolean updateGuiPanel(@Nonnull ITabPanel panel) {
        return panel instanceof EUConduitPanel && ((EUConduitPanel) panel).updateConduit(this);
    }

    /**
     * Places this conduit tab after earlier EnderIO conduit tabs in the GUI.
     */
    @Override
    @SideOnly(Side.CLIENT)
    public int getGuiPanelTabOrder() {
        return 3;
    }

    /**
     * Registers with IC2 EnergyNet on the server and runs periodic safety/cache updates.
     */
    @Override
    public void updateEntity(@Nonnull World world) {
        if (!world.isRemote && !addedToEnergyNet) {
            energyNetWorld = world;
            energyNetPos = getBundle().getLocation();
            MinecraftForge.EVENT_BUS.post(new EnergyTileLoadEvent(this));
            addedToEnergyNet = true;
        }
        if (!world.isRemote && addedToEnergyNet) {
            transferEnergyToUnbufferedSinks();
            chargeBuffersFromConnectedSources();
            dischargeBuffersToAttachedSinks();
            updateAllVoltageCaches();
            enforceOutputVoltageSafety();
        }
        super.updateEntity(world);
    }

    /**
     * Unregisters from IC2 EnergyNet after the conduit is removed from the EnderIO bundle.
     */
    @Override
    public void onAfterRemovedFromBundle() {
        unloadFromEnergyNet();
        super.onAfterRemovedFromBundle();
    }

    /**
     * Unregisters from IC2 EnergyNet before the chunk unloads.
     */
    @Override
    public void onChunkUnload() {
        unloadFromEnergyNet();
        super.onChunkUnload();
    }

    /**
     * Unregisters from IC2 EnergyNet when Minecraft invalidates this tile.
     */
    @Override
    public void invalidate() {
        unloadFromEnergyNet();
        super.invalidate();
    }

    /**
     * Posts IC2's unload event once so the EnergyNet stops tracking this conduit.
     */
    private void unloadFromEnergyNet() {
        if (addedToEnergyNet && energyNetWorld != null && !energyNetWorld.isRemote) {
            MinecraftForge.EVENT_BUS.post(new EnergyTileUnloadEvent(this));
            addedToEnergyNet = false;
        }
    }

    /**
     * Reposts IC2 unload/load events so EnergyNet recalculates redstone-gated connectivity.
     */
    private void reloadEnergyNet() {
        if (addedToEnergyNet && energyNetWorld != null && !energyNetWorld.isRemote) {
            MinecraftForge.EVENT_BUS.post(new EnergyTileUnloadEvent(this));
            MinecraftForge.EVENT_BUS.post(new EnergyTileLoadEvent(this));
        }
    }

    /**
     * IC2 ILocatable position used by EnergyNet to find this conduit in the world.
     */
    @Override
    public BlockPos getPosition() {
        return energyNetPos != null ? energyNetPos : getBundle().getLocation();
    }

    /**
     * IC2 ILocatable world used by EnergyNet to find this conduit.
     */
    @Override
    public World getWorldObj() {
        return energyNetWorld != null ? energyNetWorld : getBundle().getBundleworld();
    }

    /**
     * Small value object carrying source voltage and display name together.
     */
    private static class SourceInfo {

        // Represents "no source found" without using null.
        private static final SourceInfo NONE = new SourceInfo(0D, "");

        // Highest voltage reported by the source.
        private final double voltage;
        // Display name shown in the conduit warning tooltip.
        private final String name;

        /**
         * Creates source information for voltage calculations and GUI text.
         */
        SourceInfo(double voltage, @Nonnull String name) {
            this.voltage = voltage;
            this.name = name;
        }

        /**
         * Returns whichever source has the higher voltage.
         */
        SourceInfo max(@Nonnull SourceInfo other) {
            return other.voltage > voltage ? other : this;
        }
    }
}
