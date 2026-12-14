package dev.cwshots;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Dev-only, Minecraft 1.21.1 on FABRIC: runs shots.txt (in the game directory) once a world is joined (cmd ..., wait
 * n, shot name, quit). Never shipped. A port of the NeoForge 1.21.1 shotmod (CityWorld-Cyberpunk devtools), plus
 * {@code gui on|off}, {@code debug on|off} (F3), {@code keys <filter>}, {@code press <key mapping name>},
 * {@code mouse <x> <y>} (gui-scaled: moves the cursor and tells the open screen) and {@code screenname}. Fields are
 * found by TYPE, never by name: a production (intermediary) client has none of the Mojang names.
 */
public class Shots implements ClientModInitializer {

    private final List<String> script = new ArrayList<>();
    private int line, wait = 100;
    private boolean done, asked;

    @Override
    public void onInitializeClient() {
        try {
            Path file = Path.of("shots.txt");
            if (Files.exists(file))
                script.addAll(Files.readAllLines(file));
            System.out.println("CWSHOTS: " + script.size() + " lines in " + file.toAbsolutePath());
        } catch (Exception e) {
            e.printStackTrace();
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    }

    private boolean keepScreen, keepGui, created;

    /** Presses the open screen's button whose label is that translation key. */
    private static void press(Minecraft mc, String key) {
        if (mc.gui.screen() == null)
            return;
        for (var child : mc.gui.screen().children())
            if (child instanceof net.minecraft.client.gui.components.Button button
                    && button.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals(key)) {
                button.onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0));
                System.out.println("CWSHOTS: pressed " + key);
                return;
            }
        System.out.println("CWSHOTS: no button " + key + " on " + mc.gui.screen().getClass().getName());
    }
    private int menuStep, menuWait, menuTicks, presetTries;

    private static void grab(Minecraft mc, String name) {
        // 1.21.11 takes a scale (1.21.1 has none)
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1,
                message -> System.out.println("CWSHOTS: " + message.getString()));
    }

    /**
     * A script whose first line is "customize <world type path> <shots> <scroll>": from the title screen, opens
     * Create New World, picks the world type whose id ends in that path, opens its Customize screen and takes that
     * many screenshots, scrolling by so much between them. No world is made.
     */
    private void menu(Minecraft mc) {
        String[] args = script.get(0).trim().split(" ");
        String type = args.length > 1 ? args[1] : "city";
        int shots = args.length > 2 ? Integer.parseInt(args[2]) : 6;
        double scroll = args.length > 3 ? Double.parseDouble(args[3]) : 6;
        if (menuWait-- > 0)
            return;
        if (++menuTicks % 200 == 0) // every 10 s: what is open (a mod's first-run screen stalls the title-screen step)
            System.out.println("CWSHOTS: menu step " + menuStep + " on " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())
                    + (mc.gui.screen() == null ? "" : " \"" + mc.gui.screen().getTitle().getString() + "\""));
        // a mod's own start-up screen (Yuushya's "Mod and Resource Pack Checking"; Dusty Decorations' migration notice,
        // which opens again on every title screen) stands where the title screen should: past the loading screen, the
        // create-world screen is opened straight from it
        if (menuStep == 0 && mc.gui.screen() != null && mc.gui.overlay() == null
                && !mc.gui.screen().getClass().getName().startsWith("net.minecraft.")) {
            System.out.println("CWSHOTS: leaving " + mc.gui.screen().getClass().getName() + " for the create-world screen");
            net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
            menuStep = 1;
            menuWait = 40;
            return;
        }
        var create = net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.class;
        if (menuStep == 0 && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen title) {
            // 1.21.11 takes a Runnable (1.21.1 the screen to go back to)
            net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(title));
            menuStep = 1;
            menuWait = 40;
        } else if (menuStep == 1 && create.isInstance(mc.gui.screen())) {
            var screen = (net.minecraft.client.gui.screens.worldselection.CreateWorldScreen) mc.gui.screen();
            var state = screen.getUiState();
            var all = new java.util.ArrayList<>(state.getNormalPresetList());
            all.addAll(state.getAltPresetList());
            boolean found = all.stream().anyMatch(entry -> entry.preset() != null
                    && entry.preset().unwrapKey().map(k -> k.identifier().getPath().equals(type)).orElse(false));
            if (!found && ++presetTries < 30) { // with many mods the preset lists fill late
                System.out.println("CWSHOTS: no world type " + type + " yet among " + all.size() + " presets; waiting");
                menuWait = 40;
                return;
            }
            for (var entry : all)
                if (entry.preset() != null && entry.preset().unwrapKey().map(k -> k.identifier().getPath().equals(type)).orElse(false)) {
                    state.setWorldType(entry);
                    var editor = state.getPresetEditor();
                    System.out.println("CWSHOTS: world type " + entry.preset().unwrapKey().get().identifier() + " editor " + editor);
                    if (editor != null)
                        mc.gui.setScreen(editor.createEditScreen(screen, state.getSettings()));
                }
            menuStep = 2;
            menuWait = 30;
        } else if (menuStep >= 2 && menuStep < 2 + shots) {
            int n = menuStep - 2;
            System.out.println("CWSHOTS: customize shot " + n + " of " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName()));
            grab(mc, "customize_" + n + ".png");
            if (mc.gui.screen() != null)
                mc.gui.screen().mouseScrolled(mc.getWindow().getGuiScaledWidth() / 2.0, mc.getWindow().getGuiScaledHeight() / 2.0, 0, -scroll);
            menuStep++;
            menuWait = 12;
        } else if (menuStep == 2 + shots && args.length > 4 && args[4].equals("create")) {
            // "customize <type> <shots> <scroll> create": Done on Customize, then Create on the create-world screen,
            // and the rest of the script runs in the world that makes (the line after the first)
            System.out.println("CWSHOTS: pressing Done on " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName()));
            press(mc, "gui.done");
            menuStep++;
            menuWait = 30;
        } else if (menuStep == 3 + shots && args.length > 4 && args[4].equals("create")) {
            System.out.println("CWSHOTS: pressing Create on " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName()));
            press(mc, "selectWorld.create");
            menuStep++;
            created = true;
            line = 1;
        } else if (menuStep >= 2 + shots && !created) {
            done = true;
            System.out.println("CWSHOTS: complete");
        }
    }

    private int modStep, modWait;

    /**
     * A script whose first line is "modmenu <search>": from the title screen, opens Mod Menu's mods screen (through its
     * API, by reflection: this helper does not build against Mod Menu), types the search, takes "modmenu_0.png", picks
     * the first entry the search left and takes "modmenu_1.png". No world is made.
     */
    private void modMenu(Minecraft mc) {
        String search = script.get(0).trim().substring("modmenu".length()).trim();
        if (modWait-- > 0)
            return;
        try {
            if (modStep == 0 && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen title && mc.gui.overlay() == null) {
                var screen = (net.minecraft.client.gui.screens.Screen) Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                        .getMethod("createModsScreen", net.minecraft.client.gui.screens.Screen.class).invoke(null, title);
                mc.gui.setScreen(screen);
                System.out.println("CWSHOTS: opened " + screen.getClass().getName());
                modStep = 1;
                modWait = 40;
            } else if (modStep == 1) {
                for (var child : mc.gui.screen().children())
                    if (child instanceof net.minecraft.client.gui.components.EditBox box) {
                        box.setValue(search);
                        System.out.println("CWSHOTS: searched " + search);
                    }
                modStep = 2;
                modWait = 30;
            } else if (modStep == 2) {
                // the list's first entry: a click at its row (Mod Menu's list starts under the search box, left side)
                for (var child : mc.gui.screen().children())
                    if (child instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> found && !found.children().isEmpty()) {
                        // a click on the entry (Mod Menu's entry selects itself on a click); never getMethod by a
                        // Minecraft name: those are intermediary in production
                        var first = (net.minecraft.client.gui.components.events.GuiEventListener) found.children().get(0);
                        first.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(found.getX() + 20, found.getY() + 10,
                                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
                        System.out.println("CWSHOTS: selected " + first + " of " + found.children().size());
                        break;
                    }
                modStep = 3;
                modWait = 30;
            } else if (modStep == 3) {
                grab(mc, "modmenu_0.png");
                modStep = 4;
                modWait = 10;
            } else if (modStep == 4) {
                done = true;
                System.out.println("CWSHOTS: complete");
            }
        } catch (Exception e) {
            e.printStackTrace();
            done = true;
        }
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        // "experimental settings: back up?" on the way into a world: go on without one
        if (mc.level == null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.BackupConfirmScreen confirm && !asked) {
            asked = true;
            try {
                for (var f : net.minecraft.client.gui.screens.BackupConfirmScreen.class.getDeclaredFields())
                    if (f.getType() == net.minecraft.client.gui.screens.BackupConfirmScreen.Listener.class) {
                        f.setAccessible(true);
                        ((net.minecraft.client.gui.screens.BackupConfirmScreen.Listener) f.get(confirm)).proceed(false, false);
                        System.out.println("CWSHOTS: answered the backup prompt");
                    }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return;
        }
        if (!done && !script.isEmpty() && script.get(0).trim().startsWith("modmenu") && mc.level == null) {
            modMenu(mc);
            return;
        }
        if (!done && !created && !script.isEmpty() && script.get(0).trim().startsWith("customize") && mc.level == null) {
            menu(mc);
            return;
        }
        if (done || script.isEmpty() || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null)
            return;
        // the "Loading terrain" screen closes itself when the client has its chunks; closed early (133 mods: a long
        // load), the client drew nothing but that screen's background for minutes
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.LevelLoadingScreen)
            return;
        if (mc.gui.screen() != null && !keepScreen)
            mc.gui.setScreen(null);
        if (!keepScreen && !keepGui)
            hideGui(mc, true);
        if (wait-- > 0)
            return;
        while (line < script.size()) {
            String s = script.get(line++).trim();
            if (s.isEmpty() || s.startsWith("#"))
                continue;
            System.out.println("CWSHOTS: " + s);
            if (s.startsWith("screen ")) { // screen keep|close: leave an opened screen (a container) up for a shot
                keepScreen = s.endsWith("keep");
                hideGui(mc, !keepScreen);
            } else if (s.startsWith("cmd ")) {
                // run as the SERVER (permission 4, no entity): @p, never @s
                var server = mc.getSingleplayerServer();
                String command = s.substring(4);
                server.execute(() -> server.getCommands().performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), command));
            } else if (s.startsWith("wait ")) {
                wait = Integer.parseInt(s.substring(5).trim());
                return;
            } else if (s.startsWith("shot ")) {
                System.out.println("CWSHOTS: shot with screen " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())
                        + ", overlay " + (mc.gui.overlay() == null ? null : mc.gui.overlay().getClass().getName())
                        + ", player at " + mc.player.blockPosition() + ", chunks rendered " + (mc.levelRenderer.hasRenderedAllSections() ? "all" : "not all"));
                grab(mc, s.substring(5).trim() + ".png");
                wait = 5;
                return;
            } else if (s.equals("attack")) {
                // a left click on the block looked at (a punch: what starts breaking it)
                if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                        && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)
                    mc.gameMode.startDestroyBlock(hit.getBlockPos(), hit.getDirection());
                else
                    System.out.println("CWSHOTS: nothing to punch: " + mc.hitResult);
            } else if (s.startsWith("gui ")) { // gui on|off: the HUD in the next shots
                hideGui(mc, s.endsWith("off"));
                keepGui = s.endsWith("on");
            } else if (s.startsWith("debug ")) { // debug on|off: the F3 screen
                if (mc.getDebugOverlay().showDebugScreen() != s.endsWith("on"))
                    mc.debugEntries.toggleDebugOverlay();
            } else if (s.startsWith("keys")) { // keys <filter>: the key mappings whose name has it, to the log
                String filter = s.length() > 5 ? s.substring(5).trim() : "";
                for (var key : mc.options.keyMappings)
                    if (key.getName().contains(filter))
                        System.out.println("CWSHOTS: key " + key.getName() + " = " + key.saveString());
            } else if (s.startsWith("press ")) { // press <key mapping name>: one press of the key it is bound to
                String name = s.substring(6).trim();
                for (var key : mc.options.keyMappings)
                    if (key.getName().equals(name)) {
                        var bound = com.mojang.blaze3d.platform.InputConstants.getKey(key.saveString());
                        net.minecraft.client.KeyMapping.click(bound);
                        net.minecraft.client.KeyMapping.set(bound, true);
                        mc.execute(() -> net.minecraft.client.KeyMapping.set(bound, false));
                        System.out.println("CWSHOTS: pressed " + name + " (" + key.saveString() + ")");
                    }
                wait = 5;
                return;
            } else if (s.startsWith("mouse ")) { // mouse <x> <y>: the cursor there (gui-scaled) and the screen told
                String[] p = s.substring(6).trim().split(" ");
                double x = Double.parseDouble(p[0]), y = Double.parseDouble(p[1]);
                double scale = mc.getWindow().getGuiScale();
                org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().handle(), x * scale, y * scale);
                if (mc.gui.screen() != null)
                    mc.gui.screen().mouseMoved(x, y);
            } else if (s.equals("respawn")) { // out of a death screen
                mc.player.respawn();
                mc.gui.setScreen(null);
                wait = 40;
                return;
            } else if (s.startsWith("tag ")) { // tag <block tag> <block>...: whether each block is in the tag
                String[] p = s.substring(4).trim().split(" ");
                var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                        net.minecraft.resources.Identifier.parse(p[0]));
                var named = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(key);
                System.out.println("CWSHOTS: tag " + p[0] + " bound " + named.isPresent() + " size " + named.map(t -> t.size()).orElse(-1));
                for (int i = 1; i < p.length; i++) {
                    var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(p[i]));
                    System.out.println("CWSHOTS: tag " + p[0] + " has " + p[i] + ": " + block.defaultBlockState().is(key));
                }
            } else if (s.equals("screenname")) {
                System.out.println("CWSHOTS: screen " + (mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName()));
            } else if (s.equals("use")) {
                // a right click on the block looked at (survival or creative: a spectator uses nothing)
                if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                        && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)
                    mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                else if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)
                    mc.gameMode.interact(mc.player, hit.getEntity(), hit, net.minecraft.world.InteractionHand.MAIN_HAND); // 26.1: and the hit
                else
                    System.out.println("CWSHOTS: nothing to use: " + mc.hitResult);
                wait = 2;
                return;
            } else if (s.startsWith("hold ")) {
                // hold forward|back|left|right|jump|sneak on|off: a key held down until let go
                String[] p = s.substring(5).trim().split(" ");
                var o = mc.options;
                var key = switch (p[0]) {
                    case "forward" -> o.keyUp;
                    case "back" -> o.keyDown;
                    case "left" -> o.keyLeft;
                    case "right" -> o.keyRight;
                    case "jump" -> o.keyJump;
                    default -> o.keyShift;
                };
                key.setDown(p.length < 2 || p[1].equals("on"));
            } else if (s.startsWith("camera ")) { // camera first|back|front
                mc.options.setCameraType(s.endsWith("back") ? net.minecraft.client.CameraType.THIRD_PERSON_BACK
                        : s.endsWith("front") ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT
                                : net.minecraft.client.CameraType.FIRST_PERSON);
            } else if (s.equals("where")) { // the player's place and what they ride, to the log
                System.out.println("CWSHOTS: at " + mc.player.position() + " riding " + mc.player.getVehicle());
            } else if (s.equals("quit")) {
                done = true;
                System.out.println("CWSHOTS: complete");
                return;
            } else {
                System.out.println("CWSHOTS: unknown line, skipped: " + s);
            }
        }
        if (!done) {
            done = true;
            System.out.println("CWSHOTS: complete");
        }
    }

    // 26.2: Options.hideGui became Gui.hud's own flag, flipped by toggle()
    private static void hideGui(net.minecraft.client.Minecraft mc, boolean hide) {
        if (mc.gui.hud.isHidden() != hide)
            mc.gui.hud.toggle();
    }
}
