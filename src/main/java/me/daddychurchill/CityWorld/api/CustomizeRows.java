package me.daddychurchill.CityWorld.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;


import net.minecraft.network.chat.Component;

/**
 * Another mod's settings on CityWorld's Customize screen (7.5): a heading and rows of choices, shown with the Land
 * settings. What a player picks is written into the world's settings when the world is made, under
 * {@code "addons": {"<mod id>": {"<key>": "<value>"}}}, and handed back to the mod with the world's land
 * ({@link CitySettlements.Land#addon}). A world made without the screen has none of them: read a missing key as your
 * feature being off, so a world made before your mod was installed keeps what it had.
 *
 * <p>Register at mod construction (any side: the rows are only built on the client).
 */
public final class CustomizeRows {

    private CustomizeRows() {
    }

    /** One value a row can take, and what the button shows for it. */
    public record Choice(String value, Component label) {
    }

    /**
     * One button: the settings key it writes, its label, its choices in the order it cycles through them, the value a
     * new world starts with (one of the choices), and its tooltip.
     */
    public record Row(String key, Component label, List<Choice> choices, String defaultValue, Component tooltip) {
    }

    /** What the screen shows now, for {@link Group#active}: vanilla land or CityWorld's, and the "Terrain from" preset. */
    public record Shown(boolean vanillaLand, String packPreset) {
    }

    /**
     * A mod's rows, under its heading; greyed out while {@code active} says they mean nothing (a Terrarium row on
     * CityWorld's own land). Their values are written either way.
     */
    public record Group(String modId, Component heading, List<Row> rows, Predicate<Shown> active) {
    }

    private static final List<Group> GROUPS = new CopyOnWriteArrayList<>();

    public static void register(Group group) {
        GROUPS.add(group);
    }

    /** Every registered group, in the order they were registered. */
    public static List<Group> groups() {
        return List.copyOf(GROUPS);
    }
}
