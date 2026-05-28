package com.xmiq.enderioic2conduit;

import javax.annotation.Nonnull;

import com.enderio.core.client.gui.button.IconButton;
import com.enderio.core.common.util.NNList;

import crazypants.enderio.base.conduit.IClientConduit;
import crazypants.enderio.base.conduit.IGuiExternalConnection;
import crazypants.enderio.base.gui.RedstoneModeButton;
import crazypants.enderio.base.machine.interfaces.IRedstoneModeControlable;
import crazypants.enderio.base.machine.modes.RedstoneControlMode;
import crazypants.enderio.conduits.gui.BaseSettingsPanel;
import crazypants.enderio.conduits.gui.GuiExternalConnection;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class EUConduitPanel extends BaseSettingsPanel {

    private static final int ID_REDSTONE_BUTTON = GuiExternalConnection.nextButtonId();
    private static final int ID_WARNING_BUTTON = GuiExternalConnection.nextButtonId();

    private final RedstoneModeButton<?> redstoneButton;
    private final PassiveIconButton warningButton;
    private EUConduit conduit;

    public EUConduitPanel(@Nonnull IGuiExternalConnection gui, @Nonnull IClientConduit conduit) {
        super(EUConduitIcon.PANEL, "enderio.eu_conduit.name", gui, conduit, "eu_upgrade_settings");
        this.conduit = (EUConduit) conduit;
        redstoneButton = new RedstoneModeButton<>(gui, ID_REDSTONE_BUTTON, rightColumn, customTop, new RedstoneModeModel());
        warningButton = new PassiveIconButton(gui, ID_WARNING_BUTTON, rightColumn + 20, customTop, EUConduitIcon.STATUS_UNKNOWN);
        warningButton.setIconMargin(2, 2);
    }

    @Override
    public boolean updateConduit(@Nonnull IClientConduit conduit) {
        this.conduit = (EUConduit) conduit;
        updateWarningTooltip();
        return super.updateConduit(conduit);
    }

    @Override
    protected void initCustomOptions() {
        super.initCustomOptions();
        gui.getContainer().setInOutSlotsVisible(true, false, conduit);
        NNList<ItemStack> inputSlots = new NNList<ItemStack>();
        NNList<ItemStack> extractSlots = new NNList<ItemStack>(
            new ItemStack(EUConduitMod.BATBOX_UPGRADE),
            new ItemStack(EUConduitMod.CESU_UPGRADE),
            new ItemStack(EUConduitMod.LV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.MV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.HV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.EV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.LV_MV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.MV_HV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.HV_EV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.MV_HV_EV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.LV_MV_HV_TRANSFORMER_FILTER),
            new ItemStack(EUConduitMod.LV_MV_HV_EV_TRANSFORMER_FILTER));
        gui.getContainer().createGhostSlots(gui.getGhostSlotHandler().getGhostSlots(), inputSlots, extractSlots, new NNList<ItemStack>());
        redstoneButton.onGuiInit();
        redstoneButton.setModeRaw(RedstoneControlMode.IconHolder.getFromMode(conduit.getRedstoneMode(gui.getDir())));
        EUConduitMod.NETWORK.sendToServer(new PacketEURefreshPanel(conduit, gui.getDir()));
        updateWarningTooltip();
        warningButton.onGuiInit();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        gui.getContainer().setInOutSlotsVisible(false, false, conduit);
        redstoneButton.detach();
        warningButton.detach();
    }

    private class RedstoneModeModel implements IRedstoneModeControlable {

        @Override
        public void setRedstoneControlMode(@Nonnull RedstoneControlMode mode) {
            conduit.setRedstoneMode(gui.getDir(), mode);
            EUConduitMod.NETWORK.sendToServer(new PacketEURedstoneMode(conduit, gui.getDir(), mode));
        }

        @Override
        @Nonnull
        public RedstoneControlMode getRedstoneControlMode() {
            return conduit.getRedstoneMode(gui.getDir());
        }

        @Override
        public boolean getRedstoneControlStatus() {
            return false;
        }
    }

    private String formatVoltage(double voltage) {
        return Integer.toString((int) Math.round(voltage)) + " EU/t";
    }

    private void updateWarningTooltip() {
        double machineLimit = conduit.getCachedMachineVoltageLimit(gui.getDir());
        if (machineLimit >= 0D) {
            warningButton.setIcon(conduit.isCachedTransferUnsafeForMachine(gui.getDir()) ? EUConduitIcon.STATUS_WARNING : EUConduitIcon.STATUS_OK);
            warningButton.setToolTip(
                "Cable Voltage",
                "Top source: " + conduit.getCachedSourceName(gui.getDir()),
                "Source voltage: " + formatVoltage(conduit.getCachedSourceVoltage(gui.getDir())),
                "Output voltage: " + formatVoltage(conduit.getCachedTransferVoltage(gui.getDir())),
                "Machine limit: " + formatVoltage(machineLimit));
        } else {
            warningButton.setIcon(EUConduitIcon.STATUS_UNKNOWN);
            warningButton.setToolTip(
                "Cable Voltage",
                "Top source: " + conduit.getCachedSourceName(gui.getDir()),
                "Source voltage: " + formatVoltage(conduit.getCachedSourceVoltage(gui.getDir())),
                "Output voltage: " + formatVoltage(conduit.getCachedTransferVoltage(gui.getDir())),
                "Machine limit: none detected");
        }
    }

    @Override
    protected boolean hasUpgrades() {
        return false;
    }

    private static class PassiveIconButton extends IconButton {

        PassiveIconButton(@Nonnull IGuiExternalConnection gui, int id, int x, int y, EUConduitIcon icon) {
            super(gui, id, x, y, icon);
        }

        @Override
        public boolean mousePressedButton(@Nonnull Minecraft mc, int mouseX, int mouseY, int button) {
            return false;
        }
    }
}
