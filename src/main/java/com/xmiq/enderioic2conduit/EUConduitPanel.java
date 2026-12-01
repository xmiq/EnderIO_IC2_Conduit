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

    // EnderIO requires each button in this GUI to have a unique numeric ID.
    private static final int ID_REDSTONE_BUTTON = GuiExternalConnection.nextButtonId();
    private static final int ID_WARNING_BUTTON = GuiExternalConnection.nextButtonId();

    // Lets the player choose when this side of the conduit should conduct EU.
    private final RedstoneModeButton<?> redstoneButton;
    // Shows whether the conduit output is safe for the machine attached to this side.
    private final PassiveIconButton warningButton;
    // Client-side copy of the conduit data used to render this settings panel.
    private EUConduit conduit;

    /**
     * Builds the EU conduit settings tab for one external conduit connection.
     */
    public EUConduitPanel(@Nonnull IGuiExternalConnection gui, @Nonnull IClientConduit conduit) {
        super(EUConduitIcon.PANEL, "enderio.eu_conduit.name", gui, conduit, "eu_upgrade_settings");
        this.conduit = (EUConduit) conduit;
        redstoneButton = new RedstoneModeButton<>(gui, ID_REDSTONE_BUTTON, rightColumn, customTop, new RedstoneModeModel());
        warningButton = new PassiveIconButton(gui, ID_WARNING_BUTTON, rightColumn + 20, customTop, EUConduitIcon.STATUS_UNKNOWN);
        warningButton.setIconMargin(2, 2);
    }

    /**
     * Replaces the client-side conduit copy when the server sends updated conduit state.
     */
    @Override
    public boolean updateConduit(@Nonnull IClientConduit conduit) {
        this.conduit = (EUConduit) conduit;
        redstoneButton.setModeRaw(RedstoneControlMode.IconHolder.getFromMode(this.conduit.getRedstoneMode(gui.getDir())));
        updateWarningTooltip();
        return super.updateConduit(conduit);
    }

    /**
     * Adds the redstone button, voltage warning icon, and ghost-slot item hints to the panel.
     */
    @Override
    protected void initCustomOptions() {
        super.initCustomOptions();
        gui.getContainer().setInOutSlotsVisible(true, false, conduit);
        // The ghost lists are intentionally reversed because the rendered slot hints are swapped in this GUI.
        NNList<ItemStack> inputSlots = new NNList<ItemStack>(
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
        // The actual accepted items still come from EUConduit: storage upgrades on insert, transformers on extract.
        NNList<ItemStack> extractSlots = new NNList<ItemStack>(
            new ItemStack(EUConduitMod.BATBOX_UPGRADE),
            new ItemStack(EUConduitMod.CESU_UPGRADE),
            new ItemStack(EUConduitMod.MFE_UPGRADE),
            new ItemStack(EUConduitMod.MFSU_UPGRADE));
        gui.getContainer().createGhostSlots(gui.getGhostSlotHandler().getGhostSlots(), inputSlots, extractSlots, new NNList<ItemStack>());
        redstoneButton.onGuiInit();
        redstoneButton.setModeRaw(RedstoneControlMode.IconHolder.getFromMode(conduit.getRedstoneMode(gui.getDir())));
        EUConduitMod.NETWORK.sendToServer(new PacketEURefreshPanel(conduit, gui.getDir()));
        updateWarningTooltip();
        warningButton.onGuiInit();
    }

    /**
     * Removes this panel's temporary buttons and hides EnderIO's filter slots when the tab closes.
     */
    @Override
    public void deactivate() {
        super.deactivate();
        gui.getContainer().setInOutSlotsVisible(false, false, conduit);
        redstoneButton.detach();
        warningButton.detach();
    }

    /**
     * Adapts EnderIO's redstone-mode button API to this conduit side.
     */
    private class RedstoneModeModel implements IRedstoneModeControlable {

        /**
         * Stores the chosen redstone mode locally and sends it to the server.
         */
        @Override
        public void setRedstoneControlMode(@Nonnull RedstoneControlMode mode) {
            conduit.setRedstoneMode(gui.getDir(), mode);
            EUConduitMod.NETWORK.sendToServer(new PacketEURedstoneMode(conduit, gui.getDir(), mode));
        }

        /**
         * Reads the current redstone mode for the side being configured.
         */
        @Override
        @Nonnull
        public RedstoneControlMode getRedstoneControlMode() {
            return conduit.getRedstoneMode(gui.getDir());
        }

        /**
         * Reports whether redstone is currently active; this panel does not display that live state.
         */
        @Override
        public boolean getRedstoneControlStatus() {
            return false;
        }
    }

    /**
     * Formats a voltage value as the text shown in the warning tooltip.
     */
    private String formatVoltage(double voltage) {
        return Long.toString(Math.round(voltage)) + " EU/packet";
    }

    /**
     * Formats a stored-energy value as whole EU for the buffer tooltip line.
     */
    private String formatEnergy(double energy) {
        return Long.toString(Math.round(energy)) + " EU";
    }

    /**
     * Formats the current storage-buffer fill for the side being configured.
     */
    private String formatBuffer() {
        double capacity = conduit.getBufferCapacity(gui.getDir());
        if (capacity <= 0D) {
            return "none installed";
        }
        int percent = (int) Math.round(conduit.getBufferFillRatio(gui.getDir()) * 100D);
        return formatEnergy(conduit.getBufferEnergy(gui.getDir())) + " / " + formatEnergy(capacity) + " (" + percent + "%)";
    }

    /**
     * Rebuilds the warning icon and tooltip from the conduit voltage cache.
     */
    private void updateWarningTooltip() {
        double machineLimit = conduit.getCachedMachineVoltageLimit(gui.getDir());
        boolean tripped = conduit.getVoltageTrip(gui.getDir()) != null;
        EUConduit.VoltageReading reading = conduit.getVoltageReading(gui.getDir());
        String status = tripped ? (reading == null ? "Voltage shutoff latched"
            : "Tripped at " + formatVoltage(reading.output) + " (limit " + formatVoltage(reading.limit) + ")")
            : conduit.getRedstoneMode(gui.getDir()) == RedstoneControlMode.NEVER ? "Redstone mode: Never" : "No voltage shutoff";
        if (machineLimit >= 0D) {
            warningButton.setIcon(tripped || conduit.isCachedTransferUnsafeForMachine(gui.getDir()) ? EUConduitIcon.STATUS_WARNING
                : conduit.getCachedTransferVoltage(gui.getDir()) > 0D ? EUConduitIcon.STATUS_OK : EUConduitIcon.STATUS_UNKNOWN);
            warningButton.setToolTip(
                "Cable Voltage",
                "Top source: " + conduit.getCachedSourceName(gui.getDir()),
                "Source voltage: " + formatVoltage(conduit.getCachedSourceVoltage(gui.getDir())),
                "Estimated output: " + formatVoltage(conduit.getCachedTransferVoltage(gui.getDir())),
                "Buffer: " + formatBuffer(),
                "Machine limit: " + formatVoltage(machineLimit),
                status);
        } else {
            warningButton.setIcon(EUConduitIcon.STATUS_UNKNOWN);
            warningButton.setToolTip(
                "Cable Voltage",
                "Top source: " + conduit.getCachedSourceName(gui.getDir()),
                "Source voltage: " + formatVoltage(conduit.getCachedSourceVoltage(gui.getDir())),
                "Estimated output: " + formatVoltage(conduit.getCachedTransferVoltage(gui.getDir())),
                "Buffer: " + formatBuffer(),
                "Machine limit: none detected",
                status);
        }
    }

    /**
     * Tells the base EnderIO panel not to show the normal function-upgrade area.
     */
    @Override
    protected boolean hasUpgrades() {
        return false;
    }

    /**
     * Icon button that only displays status and tooltip text; clicking it does nothing.
     */
    private static class PassiveIconButton extends IconButton {

        /**
         * Creates a passive status icon at the requested GUI coordinates.
         */
        PassiveIconButton(@Nonnull IGuiExternalConnection gui, int id, int x, int y, EUConduitIcon icon) {
            super(gui, id, x, y, icon);
        }

        /**
         * Prevents the inherited button from reacting to mouse clicks.
         */
        @Override
        public boolean mousePressedButton(@Nonnull Minecraft mc, int mouseX, int mouseY, int button) {
            return false;
        }
    }
}
