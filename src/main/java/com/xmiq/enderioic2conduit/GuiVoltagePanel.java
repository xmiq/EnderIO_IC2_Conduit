package com.xmiq.enderioic2conduit;

import java.io.IOException;
import java.text.DecimalFormat;
import java.util.Arrays;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class GuiVoltagePanel extends GuiScreen {
    private static final int ROW_HEIGHT = 24;
    private static final String[] REDSTONE_MODES = {"Always active", "With signal", "Without signal", "Never"};
    private final DecimalFormat voltageFormat = new DecimalFormat("0.##");

    private final BlockPos origin;
    private final boolean portable;
    private NBTTagList rows;
    private boolean connected;
    private int selected = -1;
    private int offset;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int visibleRows;

    static void show(NBTTagCompound report) {
        Minecraft mc = Minecraft.getMinecraft();
        BlockPos origin = BlockPos.fromLong(report.getLong("Origin"));
        boolean portable = report.getBoolean("Portable");
        if (!report.getBoolean("Update")) {
            mc.displayGuiScreen(new GuiVoltagePanel(origin, portable, report));
        } else if (mc.currentScreen instanceof GuiVoltagePanel) {
            GuiVoltagePanel panel = (GuiVoltagePanel) mc.currentScreen;
            if (panel.origin.equals(origin) && panel.portable == portable) {
                panel.updateReport(report);
                panel.updateControls();
            }
        }
    }

    private GuiVoltagePanel(BlockPos origin, boolean portable, NBTTagCompound report) {
        this.origin = origin;
        this.portable = portable;
        updateReport(report);
    }

    private void updateReport(NBTTagCompound report) {
        NBTTagCompound previous = selectedRow();
        rows = report.getTagList("Rows", 10);
        connected = report.getBoolean("Connected");
        selected = rows.tagCount() == 0 ? -1 : 0;
        if (previous != null) {
            for (int i = 0; i < rows.tagCount(); i++) {
                NBTTagCompound row = rows.getCompoundTagAt(i);
                if (row.getLong("Pos") == previous.getLong("Pos") && row.getByte("Side") == previous.getByte("Side")) {
                    selected = i;
                    break;
                }
            }
        }
        scroll(0);
    }

    @Override
    public void initGui() {
        panelWidth = Math.min(350, width - 12);
        visibleRows = Math.max(1, Math.min(8, (height - 65) / ROW_HEIGHT));
        panelHeight = 58 + visibleRows * ROW_HEIGHT;
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int buttonY = top + panelHeight - 24;
        int toggleWidth = (panelWidth - 24) / 4;
        buttonList.add(new GuiButton(PacketVoltagePanelAction.INSERT, left + 6, buttonY, toggleWidth, 18, ""));
        buttonList.add(new GuiButton(PacketVoltagePanelAction.EXTRACT, left + 10 + toggleWidth, buttonY, toggleWidth, 18, ""));
        buttonList.add(new GuiButton(PacketVoltagePanelAction.REDSTONE, left + 14 + toggleWidth * 2, buttonY, toggleWidth * 2 + 4, 18, ""));
        buttonList.add(new GuiButton(PacketVoltagePanelAction.REFRESH, left + panelWidth - 64, top + 5, 58, 18, "Refresh"));
        scroll(0);
        updateControls();
    }

    private NBTTagCompound selectedRow() {
        return selected < 0 ? null : rows.getCompoundTagAt(selected);
    }

    private void updateControls() {
        NBTTagCompound row = selectedRow();
        for (GuiButton button : buttonList) {
            if (button.id == PacketVoltagePanelAction.REFRESH) {
                continue;
            }
            button.enabled = row != null;
            if (button.id == PacketVoltagePanelAction.INSERT) {
                button.displayString = row != null && row.getBoolean("Insert") ? "Insert: On" : "Insert: Off";
            } else if (button.id == PacketVoltagePanelAction.EXTRACT) {
                button.displayString = row != null && row.getBoolean("Extract") ? "Extract: On" : "Extract: Off";
            } else {
                button.displayString = row == null ? "Redstone" : row.getBoolean("Trip")
                    ? "Retry (voltage trip)" : REDSTONE_MODES[row.getByte("Mode")];
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        NBTTagCompound row = selectedRow();
        BlockPos target = row == null ? origin : BlockPos.fromLong(row.getLong("Pos"));
        int side = row == null ? 0 : row.getByte("Side");
        EUConduitMod.NETWORK.sendToServer(new PacketVoltagePanelAction(origin, portable, target, side, button.id));
    }

    @Override
    protected void keyTyped(char character, int keyCode) throws IOException {
        super.keyTyped(character, keyCode == mc.gameSettings.keyBindInventory.getKeyCode() ? Keyboard.KEY_ESCAPE : keyCode);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        super.mouseClicked(x, y, button);
        int rowY = y - top - 28;
        if (button == 0 && x >= left + 6 && x < left + panelWidth - 6 && rowY >= 0 && rowY < visibleRows * ROW_HEIGHT) {
            int clicked = offset + rowY / ROW_HEIGHT;
            if (clicked < rows.tagCount()) {
                selected = clicked;
                updateControls();
            }
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        scroll(-Integer.signum(Mouse.getEventDWheel()) * 3);
    }

    private void scroll(int delta) {
        offset = Math.max(0, Math.min(rows.tagCount() - visibleRows, offset + delta));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawRect(left, top, left + panelWidth, top + panelHeight, 0xff404040);
        drawRect(left + 1, top + 1, left + panelWidth - 1, top + panelHeight - 1, 0xffc6c6c6);
        drawRect(left + 4, top + 4, left + panelWidth - 4, top + 24, 0xff39444a);
        fontRenderer.drawString("Network voltages", left + 9, top + 10, 0xffffff);
        if (rows.tagCount() == 0) {
            fontRenderer.drawString(connected ? "No machine connections" : "EU conduit unavailable", left + 9, top + 33, 0x404040);
        }
        for (int i = offset; i < Math.min(rows.tagCount(), offset + visibleRows); i++) {
            drawRow(i, mouseX, mouseY);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawRow(int index, int mouseX, int mouseY) {
        NBTTagCompound row = rows.getCompoundTagAt(index);
        int y = top + 28 + (index - offset) * ROW_HEIGHT;
        int right = left + panelWidth - 6;
        drawRect(left + 6, y, right, y + ROW_HEIGHT - 1, index == selected ? 0xffacd0ca : 0xffdedede);
        String status = row.getBoolean("Trip") ? "Tripped" : row.getBoolean("Insert") || row.getBoolean("Extract")
            ? REDSTONE_MODES[row.getByte("Mode")] : "Disabled";
        int statusWidth = fontRenderer.getStringWidth(status);
        int statusColor = row.getBoolean("Trip") ? 0xff912e25 : 0xff3d464a;
        fontRenderer.drawString(status, right - statusWidth - 4, y + 3, statusColor);
        BlockPos machine = BlockPos.fromLong(row.getLong("Pos")).offset(EnumFacing.getFront(row.getByte("Side")));
        String label = row.getString("Name") + " (" + machine.getX() + ", " + machine.getY() + ", " + machine.getZ() + ")";
        fontRenderer.drawString(fontRenderer.trimStringToWidth(label, panelWidth - statusWidth - 26), left + 10, y + 3, 0x202020);
        String kind = row.getBoolean("Measured") ? (row.getBoolean("Trip") ? "Trip" : "Last") : "Est.";
        String values = kind + "  In " + voltage(row.getDouble("In")) + "  Out " + voltage(row.getDouble("Out"))
            + "  Limit " + voltage(row.getDouble("Limit")) + " EU/packet";
        fontRenderer.drawString(fontRenderer.trimStringToWidth(values, panelWidth - 20), left + 10, y + 13, 0x404040);
        if (mouseX >= left + 6 && mouseX < right && mouseY >= y && mouseY < y + ROW_HEIGHT) {
            String exact = "In " + row.getDouble("In") + "  Out " + row.getDouble("Out") + "  Limit " + row.getDouble("Limit");
            String estimate = "Current estimated output: " + voltage(row.getDouble("EstimatedOut")) + " EU/packet";
            drawHoveringText(row.getBoolean("Measured") ? Arrays.asList(label, values, exact, estimate)
                : Arrays.asList(label, values), mouseX, mouseY);
        }
    }

    private String voltage(double value) {
        return value > 0D ? voltageFormat.format(value) : "-";
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
