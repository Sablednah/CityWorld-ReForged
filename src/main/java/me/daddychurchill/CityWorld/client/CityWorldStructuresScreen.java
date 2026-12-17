package me.daddychurchill.CityWorld.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.StructureChoices;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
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
public class CityWorldStructuresScreen extends OptionsSubScreen {

    private static final int WIDTH = 150;
    private static final int HEIGHT = 20;

    private final List<StructureChoices.Entry> entries;
    private final CityWorldSettingsData.Structures initial;
    private final Function<CityWorldSettingsData.Structures, Screen> back;
    /** Set id → whether this world places it; mutated live by the buttons. */
    private final Map<String, Boolean> placed = new LinkedHashMap<>();
    /** Set id → its button, so All on / All off can show what they set. */
    private final Map<String, CycleButton<Boolean>> buttons = new LinkedHashMap<>();

    public CityWorldStructuresScreen(Screen parent, List<StructureChoices.Entry> entries,
            CityWorldSettingsData.Structures initial, Function<CityWorldSettingsData.Structures, Screen> back) {
        super(parent, Minecraft.getInstance().options, Component.literal("CityWorld Structures"));
        this.entries = entries;
        this.initial = initial;
        this.back = back;
        for (StructureChoices.Entry entry : entries)
            placed.put(entry.id(), initial.allows(entry.id(), entry.byDefault()));
    }

    @Override
    protected void addOptions() {
        buttons.clear();
        List<AbstractWidget> row = new ArrayList<>();
        row.add(Button.builder(Component.literal("All on"), b -> setAll(true)).width(WIDTH).build());
        row.add(Button.builder(Component.literal("All off"), b -> setAll(false)).width(WIDTH).build());
        flush(row);
        String group = null;
        for (StructureChoices.Entry entry : entries) {
            if (!entry.group().equals(group)) {
                flush(row);
                group = entry.group();
                // 1.21.1's OptionsList has no addHeader, so a centred label takes a row
                this.list.addSmall(new net.minecraft.client.gui.components.StringWidget(WIDTH * 2 + 10, HEIGHT,
                        Component.literal(group), this.font).alignCenter(), null);
            }
            // the tooltip through the builder: one given to the button afterwards is gone at its first press
            Tooltip about = Tooltip.create(Component.literal(describe(entry)));
            CycleButton<Boolean> button = CycleButton.onOffBuilder(placed.get(entry.id())).withTooltip(on -> about)
                    .create(0, 0, WIDTH, HEIGHT, Component.literal(entry.label()),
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
        this.list.addSmall(row.get(0), row.size() > 1 ? row.get(1) : null);
        row.clear();
    }

    private static String describe(StructureChoices.Entry entry) {
        StringBuilder text = new StringBuilder(entry.id());
        if (!entry.structures().isEmpty()) {
            int shown = Math.min(entry.structures().size(), 8);
            text.append("\n").append(String.join(", ", entry.structures().subList(0, shown)));
            if (shown < entry.structures().size())
                text.append(" and ").append(entry.structures().size() - shown).append(" more");
        }
        text.append("\n").append(entry.realms().isEmpty() ? "Its biomes are in no vanilla realm"
                : "Found in: " + String.join(", ", entry.realms()));
        text.append("\n").append(entry.byDefault() ? "On by default" : "Off by default");
        return text.toString();
    }

    @Override
    protected void addFooter() {
        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> leave(chosen())).width(100).build());
        // back to what CityWorld ships: a fresh page around the empty choice, which is the tag exactly
        footer.addChild(Button.builder(Component.literal("Defaults"), b -> this.minecraft.setScreen(
                new CityWorldStructuresScreen(this.lastScreen, entries, CityWorldSettingsData.Structures.DEFAULT,
                        back))).width(100).build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, b -> leave(initial)).width(100).build());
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
