package com.xmiq.enderioic2conduit;

import java.io.IOException;
import java.text.DecimalFormat;
import java.util.Arrays;
import java.util.List;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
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
    private VoltageRow[] rows;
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
        VoltageRow previous = selectedRow();
        NBTTagList tags = report.getTagList("Rows", 10);
        rows = new VoltageRow[tags.tagCount()];
        connected = report.getBoolean("Connected");
        selected = rows.length == 0 ? -1 : 0;
        for (int i = 0; i < rows.length; i++) {
            VoltageRow row = new VoltageRow(tags.getCompoundTagAt(i), voltageFormat);
            rows[i] = row;
            if (previous != null && row.side == previous.side && row.target.equals(previous.target)) {
                selected = i;
                previous = null;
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
        for (VoltageRow row : rows) {
            row.laidOutWidth = -1;
        }
        scroll(0);
        updateControls();
    }

    private VoltageRow selectedRow() {
        return selected < 0 ? null : rows[selected];
    }

    private void updateControls() {
        VoltageRow row = selectedRow();
        for (GuiButton button : buttonList) {
            if (button.id == PacketVoltagePanelAction.REFRESH) {
                continue;
            }
            button.enabled = row != null;
            if (button.id == PacketVoltagePanelAction.INSERT) {
                button.displayString = row != null && row.insert ? "Insert: On" : "Insert: Off";
            } else if (button.id == PacketVoltagePanelAction.EXTRACT) {
                button.displayString = row != null && row.extract ? "Extract: On" : "Extract: Off";
            } else {
                button.displayString = row == null ? "Redstone" : row.tripped ? "Retry (voltage trip)" : row.mode;
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        VoltageRow row = selectedRow();
        BlockPos target = row == null ? origin : row.target;
        int side = row == null ? 0 : row.side;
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
            if (clicked < rows.length) {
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
        offset = Math.max(0, Math.min(rows.length - visibleRows, offset + delta));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawRect(left, top, left + panelWidth, top + panelHeight, 0xff404040);
        drawRect(left + 1, top + 1, left + panelWidth - 1, top + panelHeight - 1, 0xffc6c6c6);
        drawRect(left + 4, top + 4, left + panelWidth - 4, top + 24, 0xff39444a);
        fontRenderer.drawString("Network voltages", left + 9, top + 10, 0xffffff);
        if (rows.length == 0) {
            fontRenderer.drawString(connected ? "No machine connections" : "EU conduit unavailable", left + 9, top + 33, 0x404040);
        }
        for (int i = offset, end = Math.min(rows.length, offset + visibleRows); i < end; i++) {
            drawRow(i, mouseX, mouseY);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawRow(int index, int mouseX, int mouseY) {
        VoltageRow row = rows[index];
        row.layout(fontRenderer, panelWidth);
        int y = top + 28 + (index - offset) * ROW_HEIGHT;
        int right = left + panelWidth - 6;
        drawRect(left + 6, y, right, y + ROW_HEIGHT - 1, index == selected ? 0xffacd0ca : 0xffdedede);
        int statusColor = row.tripped ? 0xff912e25 : 0xff3d464a;
        fontRenderer.drawString(row.status, right - row.statusWidth - 4, y + 3, statusColor);
        fontRenderer.drawString(row.visibleLabel, left + 10, y + 3, 0x202020);
        fontRenderer.drawString(row.visibleValues, left + 10, y + 13, 0x404040);
        if (mouseX >= left + 6 && mouseX < right && mouseY >= y && mouseY < y + ROW_HEIGHT) {
            drawHoveringText(row.tooltip, mouseX, mouseY);
        }
    }

    private static final class VoltageRow {
        final BlockPos target;
        final byte side;
        final boolean tripped;
        final boolean insert;
        final boolean extract;
        final String mode;
        final String status;
        final List<String> tooltip;
        int laidOutWidth = -1;
        int statusWidth;
        String visibleLabel;
        String visibleValues;

        VoltageRow(NBTTagCompound tag, DecimalFormat format) {
            target = BlockPos.fromLong(tag.getLong("Pos"));
            side = tag.getByte("Side");
            tripped = tag.getBoolean("Trip");
            insert = tag.getBoolean("Insert");
            extract = tag.getBoolean("Extract");
            mode = REDSTONE_MODES[tag.getByte("Mode")];
            status = tripped ? "Tripped" : insert || extract ? mode : "Disabled";
            BlockPos machine = target.offset(EnumFacing.getFront(side));
            String label = tag.getString("Name") + " (" + machine.getX() + ", " + machine.getY() + ", " + machine.getZ() + ")";
            boolean measured = tag.getBoolean("Measured");
            double input = tag.getDouble("In");
            double output = tag.getDouble("Out");
            double limit = tag.getDouble("Limit");
            String kind = measured ? (tripped ? "Trip" : "Last") : "Est.";
            String values = kind + "  In " + voltage(format, input) + "  Out " + voltage(format, output)
                + "  Limit " + voltage(format, limit) + " EU/packet";
            if (measured) {
                String exact = "In " + input + "  Out " + output + "  Limit " + limit;
                String estimate = "Current estimated output: " + voltage(format, tag.getDouble("EstimatedOut")) + " EU/packet";
                tooltip = Arrays.asList(label, values, exact, estimate);
            } else {
                tooltip = Arrays.asList(label, values);
            }
        }

        void layout(FontRenderer fontRenderer, int width) {
            if (laidOutWidth != width) {
                statusWidth = fontRenderer.getStringWidth(status);
                visibleLabel = fontRenderer.trimStringToWidth(tooltip.get(0), width - statusWidth - 26);
                visibleValues = fontRenderer.trimStringToWidth(tooltip.get(1), width - 20);
                laidOutWidth = width;
            }
        }

        private static String voltage(DecimalFormat format, double value) {
            return value > 0D ? format.format(value) : "-";
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
