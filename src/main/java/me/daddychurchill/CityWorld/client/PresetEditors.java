package me.daddychurchill.CityWorld.client;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/**
 * FABRIC: the world presets CityWorld gives a Customize button, which NeoForge's {@code RegisterPresetEditorsEvent}
 * holds on the other lines. Vanilla's own map ({@code PresetEditor.EDITORS}) is an immutable interface constant, so
 * {@code mixin.WorldCreationUiStateMixin} asks this one first when the create-world screen looks for an editor.
 */
public final class PresetEditors {

    private PresetEditors() {}

    private static final Map<ResourceKey<WorldPreset>, PresetEditor> EDITORS = new ConcurrentHashMap<>();

    public static void register(ResourceKey<WorldPreset> key, PresetEditor editor) {
        EDITORS.put(key, editor);
    }

    /** CityWorld's editor for this preset, or null (vanilla's map is asked then). */
    public static PresetEditor get(Optional<ResourceKey<WorldPreset>> key) {
        return key.map(EDITORS::get).orElse(null);
    }
}
