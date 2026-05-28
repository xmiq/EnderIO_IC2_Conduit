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

public class EUConduit extends AbstractConduit implements IEUConduit, ILocatable, IFilterHolder<IFilter> {

    private static final int ENERGY_UPGRADE_SLOT = 0;
    private static final int TRANSFORMER_UPGRADE_SLOT = 1;
    private static final IConduitTexture GLASS_CABLE_TEXTURE = new ConduitTexture(
        TextureRegistry.registerTexture(EUConduitMod.MODID + ":blocks/eu_glass_cable", false));
    private static final IConduitTexture WHITE_CORE_TEXTURE = new ConduitTexture(
        TextureRegistry.registerTexture(EUConduitMod.MODID + ":blocks/eu_conduit_core", false), ConduitTexture.core(0));
    private static final double GLASS_CABLE_LOSS = 0.025D;
    private static final double GLASS_CABLE_MAX_PACKET = 8192D;

    private EUConduitNetwork network;
    private final EnumMap<EnumFacing, RedstoneControlMode> rsModes = new EnumMap<EnumFacing, RedstoneControlMode>(EnumFacing.class);
    private final EnumMap<EnumFacing, Double> machineVoltageLimits = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    private final EnumMap<EnumFacing, Double> sourceVoltages = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    private final EnumMap<EnumFacing, String> sourceNames = new EnumMap<EnumFacing, String>(EnumFacing.class);
    private final EnumMap<EnumFacing, Double> transferVoltages = new EnumMap<EnumFacing, Double>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> batBoxUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
    private final EnumMap<EnumFacing, Boolean> cesuUpgrades = new EnumMap<EnumFacing, Boolean>(EnumFacing.class);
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
    private boolean addedToEnergyNet;
    private World energyNetWorld;
    private BlockPos energyNetPos;

    @Override
    public boolean acceptsEnergyFrom(IEnergyEmitter emitter, EnumFacing side) {
        return side == null || getConnectionMode(side).acceptsInput() && isRedstoneEnabled(side);
    }

    @Override
    public boolean emitsEnergyTo(IEnergyAcceptor receiver, EnumFacing side) {
        return side == null || getConnectionMode(side).acceptsOutput() && isRedstoneEnabled(side);
    }

    @Override
    public double getConductionLoss() {
        return GLASS_CABLE_LOSS;
    }

    @Override
    public double getInsulationEnergyAbsorption() {
        return GLASS_CABLE_MAX_PACKET;
    }

    @Override
    public double getInsulationBreakdownEnergy() {
        return GLASS_CABLE_MAX_PACKET;
    }

    @Override
    public double getConductorBreakdownEnergy() {
        return GLASS_CABLE_MAX_PACKET;
    }

    public double getOutputVoltage() {
        return GLASS_CABLE_MAX_PACKET;
    }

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

    public double getNetworkSourceVoltage() {
        return getNetworkSourceInfo().voltage;
    }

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

    @Nullable
    private TileEntity getEnergySourceTile(@Nonnull EnumFacing direction, @Nonnull IEnergySource source) {
        TileEntity tile = getAdjacentTile(direction);
        return tile != null ? tile : source instanceof TileEntity ? (TileEntity) source : null;
    }

    @Nullable
    private TileEntity getAdjacentTile(@Nonnull EnumFacing direction) {
        return getBundle().getBundleworld().getTileEntity(getBundle().getLocation().offset(direction));
    }

    public double getConnectedMachineVoltageLimit(@Nonnull EnumFacing direction) {
        IEnergySink sink = getConnectedEnergySink(direction);
        if (sink == null || EnergyNet.instance == null) {
            return -1D;
        }
        return EnergyNet.instance.getPowerFromTier(sink.getSinkTier());
    }

    public double getCachedMachineVoltageLimit(@Nonnull EnumFacing direction) {
        Double voltage = machineVoltageLimits.get(direction);
        return voltage == null ? -1D : voltage.doubleValue();
    }

    public double getCachedTransferVoltage(@Nonnull EnumFacing direction) {
        Double voltage = transferVoltages.get(direction);
        return voltage == null ? 0D : voltage.doubleValue();
    }

    public double getCachedSourceVoltage(@Nonnull EnumFacing direction) {
        Double voltage = sourceVoltages.get(direction);
        return voltage == null ? 0D : voltage.doubleValue();
    }

    @Nonnull
    public String getCachedSourceName(@Nonnull EnumFacing direction) {
        String name = sourceNames.get(direction);
        return name == null || name.isEmpty() ? "none detected" : name;
    }

    public boolean isCachedTransferUnsafeForMachine(@Nonnull EnumFacing direction) {
        double machineLimit = getCachedMachineVoltageLimit(direction);
        return machineLimit >= 0D && getCachedTransferVoltage(direction) > machineLimit;
    }

    public boolean isTransferUnsafeForMachine(@Nonnull EnumFacing direction) {
        double machineLimit = getConnectedMachineVoltageLimit(direction);
        return machineLimit >= 0D && getOutputVoltageForDirection(direction) > machineLimit;
    }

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

    private void updateAllVoltageCaches() {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getConnectionMode(dir).acceptsOutput()) {
                updateMachineVoltageCache(dir);
            }
        }
    }

    private boolean putIfChanged(@Nonnull EnumMap<EnumFacing, Double> map, @Nonnull EnumFacing direction, double value) {
        Double oldValue = map.get(direction);
        if (oldValue != null && Double.compare(oldValue.doubleValue(), value) == 0) {
            return false;
        }
        map.put(direction, value);
        return true;
    }

    private boolean putIfChanged(@Nonnull EnumMap<EnumFacing, String> map, @Nonnull EnumFacing direction, @Nonnull String value) {
        String oldValue = map.get(direction);
        if (value.equals(oldValue)) {
            return false;
        }
        map.put(direction, value);
        return true;
    }

    public double getOutputVoltageForDirection(@Nonnull EnumFacing direction) {
        return getOutputVoltageForDirection(direction, getNetworkSourceVoltage());
    }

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
        if (hasBatBoxUpgrade(direction) && Double.compare(transformedVoltage, lvVoltage) == 0) {
            return lvVoltage;
        }
        if (hasCESUUpgrade(direction) && Double.compare(transformedVoltage, mvVoltage) == 0) {
            return mvVoltage;
        }
        return transformedVoltage;
    }

    public boolean hasBatBoxUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(batBoxUpgrades.get(direction));
    }

    public boolean hasCESUUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(cesuUpgrades.get(direction));
    }

    public boolean hasLvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvTransformerUpgrades.get(direction));
    }

    public boolean hasMvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvTransformerUpgrades.get(direction));
    }

    public boolean hasHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(hvTransformerUpgrades.get(direction));
    }

    public boolean hasEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(evTransformerUpgrades.get(direction));
    }

    public boolean hasLvMvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvTransformerUpgrades.get(direction));
    }

    public boolean hasMvHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvHvTransformerUpgrades.get(direction));
    }

    public boolean hasHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(hvEvTransformerUpgrades.get(direction));
    }

    public boolean hasMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(mvHvEvTransformerUpgrades.get(direction));
    }

    public boolean hasLvMvHvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvHvTransformerUpgrades.get(direction));
    }

    public boolean hasLvMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction) {
        return Boolean.TRUE.equals(lvMvHvEvTransformerUpgrades.get(direction));
    }

    public void setBatBoxUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            batBoxUpgrades.put(direction, Boolean.TRUE);
        } else {
            batBoxUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setCESUUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            cesuUpgrades.put(direction, Boolean.TRUE);
        } else {
            cesuUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setLvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setMvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            hvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            hvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            evTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            evTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setLvMvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setMvHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvHvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvHvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            hvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            hvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            mvHvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            mvHvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setLvMvHvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvHvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvHvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    public void setLvMvHvEvTransformerUpgrade(@Nonnull EnumFacing direction, boolean enabled) {
        if (enabled) {
            lvMvHvEvTransformerUpgrades.put(direction, Boolean.TRUE);
        } else {
            lvMvHvEvTransformerUpgrades.remove(direction);
        }
        updateMachineVoltageCache(direction);
        setClientStateDirty();
    }

    @Override
    @Nullable
    public IFilter getFilter(int filterIndex, int directionIndex) {
        return null;
    }

    @Override
    public void setFilter(int filterIndex, EnumFacing direction, @Nonnull IFilter filter) {
    }

    @Override
    @Nonnull
    public ItemStack getFilterStack(int filterIndex, EnumFacing direction) {
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasBatBoxUpgrade(direction)) {
            return new ItemStack(EUConduitMod.BATBOX_UPGRADE);
        }
        if (filterIndex == ENERGY_UPGRADE_SLOT && hasCESUUpgrade(direction)) {
            return new ItemStack(EUConduitMod.CESU_UPGRADE);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasBatBoxUpgrade(direction)) {
            return new ItemStack(EUConduitMod.BATBOX_UPGRADE);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT && hasCESUUpgrade(direction)) {
            return new ItemStack(EUConduitMod.CESU_UPGRADE);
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

    @Override
    public void setFilterStack(int filterIndex, EnumFacing direction, @Nonnull ItemStack stack) {
        if (filterIndex == ENERGY_UPGRADE_SLOT) {
            setBatBoxUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.BATBOX_UPGRADE);
            setCESUUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.CESU_UPGRADE);
        }
        if (filterIndex == TRANSFORMER_UPGRADE_SLOT) {
            setBatBoxUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.BATBOX_UPGRADE);
            setCESUUpgrade(direction, !stack.isEmpty() && stack.getItem() == EUConduitMod.CESU_UPGRADE);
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
    }

    @Override
    public int getInputFilterIndex() {
        return ENERGY_UPGRADE_SLOT;
    }

    @Override
    public int getOutputFilterIndex() {
        return TRANSFORMER_UPGRADE_SLOT;
    }

    @Override
    public boolean isFilterUpgradeAccepted(@Nonnull ItemStack stack, boolean isInput) {
        if (isInput) {
            return false;
        }
        return stack.getItem() == EUConduitMod.BATBOX_UPGRADE
            || stack.getItem() == EUConduitMod.CESU_UPGRADE
            || stack.getItem() == EUConduitMod.LV_TRANSFORMER_FILTER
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

    private void enforceOutputVoltageSafety() {
        for (EnumFacing dir : EnumFacing.VALUES) {
            if (getConnectionMode(dir).acceptsOutput() && getRedstoneMode(dir) != RedstoneControlMode.NEVER && isTransferUnsafeForMachine(dir)) {
                setRedstoneMode(dir, RedstoneControlMode.NEVER);
            }
        }
    }

    public void refreshAndEnforceOutputSafety(@Nonnull EnumFacing direction) {
        if (getBundle().getBundleworld().isRemote) {
            return;
        }
        updateMachineVoltageCache(direction);
        if (getConnectionMode(direction).acceptsOutput() && getRedstoneMode(direction) != RedstoneControlMode.NEVER && isTransferUnsafeForMachine(direction)) {
            setRedstoneMode(direction, RedstoneControlMode.NEVER);
        }
    }

    @Override
    public void removeInsulation() {
    }

    @Override
    public void removeConductor() {
    }

    @Override
    @Nonnull
    public ItemStack createItem() {
        return new ItemStack(EUConduitMod.EU_CONDUIT_ITEM);
    }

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

    @Override
    @Nonnull
    public Class<? extends IConduit> getBaseConduitType() {
        return IEUConduit.class;
    }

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

    @Nonnull
    public RedstoneControlMode getRedstoneMode(@Nonnull EnumFacing dir) {
        RedstoneControlMode mode = rsModes.get(dir);
        return mode == null ? RedstoneControlMode.IGNORE : mode;
    }

    private boolean isRedstoneEnabled(@Nonnull EnumFacing dir) {
        return ConduitUtil.isRedstoneControlModeMet(this, getRedstoneMode(dir), com.enderio.core.common.util.DyeColor.RED, dir);
    }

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

    @Override
    @Nonnull
    public IConduitNetwork<?, ?> createNetworkForType() {
        return new EUConduitNetwork();
    }

    @Override
    @Nullable
    public IConduitNetwork<?, ?> getNetwork() {
        return network;
    }

    @Override
    public boolean setNetwork(@Nonnull IConduitNetwork<?, ?> network) {
        this.network = (EUConduitNetwork) network;
        return super.setNetwork(network);
    }

    @Override
    public void clearNetwork() {
        network = null;
    }

    @Override
    public boolean hasInternalCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY || super.hasInternalCapability(capability, facing);
    }

    @Override
    @Nullable
    public <T> T getInternalCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing facing) {
        if (capability == CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY) {
            return CapabilityFilterHolder.FILTER_HOLDER_CAPABILITY.cast(this);
        }
        return super.getInternalCapability(capability, facing);
    }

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

    @Override
    @SideOnly(Side.CLIENT)
    @Nonnull
    public IConduitTexture getTextureForState(@Nonnull CollidableComponent component) {
        return component.isCore() ? WHITE_CORE_TEXTURE : GLASS_CABLE_TEXTURE;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @Nullable
    public IConduitTexture getTransmitionTextureForState(@Nonnull CollidableComponent component) {
        return null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @Nullable
    public Vector4f getTransmitionTextureColorForState(@Nonnull CollidableComponent component) {
        return null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @Nonnull
    public ITabPanel createGuiPanel(@Nonnull IGuiExternalConnection gui, @Nonnull IClientConduit con) {
        return new EUConduitPanel(gui, con);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean updateGuiPanel(@Nonnull ITabPanel panel) {
        return panel instanceof EUConduitPanel && ((EUConduitPanel) panel).updateConduit(this);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getGuiPanelTabOrder() {
        return 3;
    }

    @Override
    public void updateEntity(@Nonnull World world) {
        if (!world.isRemote && !addedToEnergyNet) {
            energyNetWorld = world;
            energyNetPos = getBundle().getLocation();
            MinecraftForge.EVENT_BUS.post(new EnergyTileLoadEvent(this));
            addedToEnergyNet = true;
        }
        if (!world.isRemote && addedToEnergyNet) {
            updateAllVoltageCaches();
            enforceOutputVoltageSafety();
        }
        super.updateEntity(world);
    }

    @Override
    public void onAfterRemovedFromBundle() {
        unloadFromEnergyNet();
        super.onAfterRemovedFromBundle();
    }

    @Override
    public void onChunkUnload() {
        unloadFromEnergyNet();
        super.onChunkUnload();
    }

    @Override
    public void invalidate() {
        unloadFromEnergyNet();
        super.invalidate();
    }

    private void unloadFromEnergyNet() {
        if (addedToEnergyNet && energyNetWorld != null && !energyNetWorld.isRemote) {
            MinecraftForge.EVENT_BUS.post(new EnergyTileUnloadEvent(this));
            addedToEnergyNet = false;
        }
    }

    private void reloadEnergyNet() {
        if (addedToEnergyNet && energyNetWorld != null && !energyNetWorld.isRemote) {
            MinecraftForge.EVENT_BUS.post(new EnergyTileUnloadEvent(this));
            MinecraftForge.EVENT_BUS.post(new EnergyTileLoadEvent(this));
        }
    }

    @Override
    public BlockPos getPosition() {
        return energyNetPos != null ? energyNetPos : getBundle().getLocation();
    }

    @Override
    public World getWorldObj() {
        return energyNetWorld != null ? energyNetWorld : getBundle().getBundleworld();
    }

    private static class SourceInfo {

        private static final SourceInfo NONE = new SourceInfo(0D, "");

        private final double voltage;
        private final String name;

        SourceInfo(double voltage, @Nonnull String name) {
            this.voltage = voltage;
            this.name = name;
        }

        SourceInfo max(@Nonnull SourceInfo other) {
            return other.voltage > voltage ? other : this;
        }
    }
}
