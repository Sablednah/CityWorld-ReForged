package me.daddychurchill.CityWorld.client;

import java.util.ArrayList;
import me.daddychurchill.CityWorld.Support.Say;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.StructureChoices;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The Structures page of the Customize screen: every structure set the install has, vanilla's and each mod's, with
 * an on/off each — the ones CityWorld places by default start on. Before this, placing a village in a CityWorld
 * world meant writing a datapack that widened the tag {@code #cityworld:allowed}.
 *
 * <p>The page edits a {@link CityWorldSettingsData.Structures}: only the differences from the tag are stored. It
 * never returns to the screen that opened it; {@code back} builds a fresh Customize screen around the answer (or
 * around the choice it was opened with, on Cancel), the same way a style change does and for the same reason.
 */
public class CityWorldStructuresScreen extends Screen {

    private static final int WIDTH = CityWorldCustomizeScreen.WIDTH;
    private static final int HEIGHT = CityWorldCustomizeScreen.HEIGHT;

    private final Screen lastScreen;
    /** 1.20.1 has no widget-holding options list, so this is the Customize screen's own (see there). */
    private CityWorldCustomizeScreen.Rows rows;

    private final List<StructureChoices.Entry> entries;
    private final CityWorldSettingsData.Structures initial;
    private final Function<CityWorldSettingsData.Structures, Screen> back;
    /** Set id → whether this world places it; mutated live by the buttons. */
    private final Map<String, Boolean> placed = new LinkedHashMap<>();
    /** Set id → its button, so All on / All off can show what they set. */
    private final Map<String, CycleButton<Boolean>> buttons = new LinkedHashMap<>();

    public CityWorldStructuresScreen(Screen parent, List<StructureChoices.Entry> entries,
            CityWorldSettingsData.Structures initial, Function<CityWorldSettingsData.Structures, Screen> back) {
        super(Say.tr("CityWorld Structures"));
        this.lastScreen = parent;
        this.entries = entries;
        this.initial = initial;
        this.back = back;
        for (StructureChoices.Entry entry : entries)
            placed.put(entry.id(), initial.allows(entry.id(), entry.byDefault()));
    }

    private void buildOptions() {
        buttons.clear();
        List<AbstractWidget> row = new ArrayList<>();
        row.add(Button.builder(Say.tr("All on"), b -> setAll(true)).width(WIDTH).build());
        row.add(Button.builder(Say.tr("All off"), b -> setAll(false)).width(WIDTH).build());
        flush(row);
        String group = null;
        for (StructureChoices.Entry entry : entries) {
            if (!entry.group().equals(group)) {
                flush(row);
                group = entry.group();
                this.rows.add(new net.minecraft.client.gui.components.StringWidget(WIDTH * 2 + 10, HEIGHT,
                        Say.tr(group), this.font).alignCenter(), null);
            }
            // the tooltip through the builder: one given to the button afterwards is gone at its first press
            Tooltip about = Tooltip.create(describe(entry));
            CycleButton<Boolean> button = CycleButton.onOffBuilder(placed.get(entry.id())).withTooltip(on -> about)
                    .create(0, 0, WIDTH, HEIGHT, Say.tr(entry.label()),
                            (b, on) -> placed.put(entry.id(), on));
            buttons.put(entry.id(), button);
            row.add(button);
            if (row.size() == 2)
                flush(row);
        }
        flush(row);
    }

    /** Every set on, or every set off — a mod's whole catalogue in one click instead of a hundred. */
    private void setAll(boolean on) {
        for (StructureChoices.Entry entry : entries) {
            placed.put(entry.id(), on);
            CycleButton<Boolean> button = buttons.get(entry.id());
            if (button != null)
                button.setValue(on);
        }
    }

    private void flush(List<AbstractWidget> row) {
        if (row.isEmpty())
            return;
        this.rows.add(row.get(0), row.size() > 1 ? row.get(1) : null);
        row.clear();
    }

    private static Component describe(StructureChoices.Entry entry) {
        net.minecraft.network.chat.MutableComponent text = Component.literal(entry.id());
        if (!entry.structures().isEmpty()) {
            int shown = Math.min(entry.structures().size(), 8);
            String names = String.join(", ", entry.structures().subList(0, shown));
            text.append("\n").append(shown < entry.structures().size()
                    ? Say.tr("%s and %s more", names, entry.structures().size() - shown) : Component.literal(names));
        }
        net.minecraft.network.chat.MutableComponent realms = Component.empty();
        for (String realm : entry.realms()) {
            if (!realms.getSiblings().isEmpty())
                realms.append(", ");
            realms.append(Say.tr(realm));
        }
        text.append("\n").append(entry.realms().isEmpty() ? Say.tr("Its biomes are in no vanilla realm")
                : Say.tr("Found in: %s", realms));
        text.append("\n").append(entry.byDefault() ? Say.tr("On by default") : Say.tr("Off by default"));
        return text;
    }

    /** 1.20.1 has neither the layout helper nor the addOptions/addFooter hooks, so the screen builds itself. */
    @Override
    protected void init() {
        this.rows = new CityWorldCustomizeScreen.Rows(this.minecraft, this.width, this.height, 32, this.height - 44,
                HEIGHT + 5);
        buildOptions();
        addWidget(this.rows);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> leave(chosen()))
                .bounds(this.width / 2 - 158, this.height - 32, 100, HEIGHT).build());
        // back to what CityWorld ships: a fresh page around the empty choice, which is the tag exactly
        addRenderableWidget(Button.builder(Say.tr("Defaults"), b -> this.minecraft.setScreen(
                new CityWorldStructuresScreen(this.lastScreen, entries, CityWorldSettingsData.Structures.DEFAULT,
                        back))).bounds(this.width / 2 - 50, this.height - 32, 100, HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> leave(initial))
                .bounds(this.width / 2 + 58, this.height - 32, 100, HEIGHT).build());
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        this.rows.render(graphics, mouseX, mouseY, partial);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partial);
    }

    private CityWorldSettingsData.Structures chosen() {
        Map<String, Boolean> inTag = new LinkedHashMap<>();
        for (StructureChoices.Entry entry : entries)
            inTag.put(entry.id(), entry.byDefault());
        return initial.with(placed, inTag);
    }

    private void leave(CityWorldSettingsData.Structures answer) {
        this.minecraft.setScreen(back.apply(answer));
    }

    /** Escape is Cancel. */
    @Override
    public void onClose() {
        leave(initial);
    }
}
