package me.daddychurchill.CityWorld;

import java.util.function.Predicate;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * The /cityworld command permissions on Fabric. (SPIKE: NeoForge's lines ask its PermissionAPI, so a permissions
 * mod can grant each node; Fabric's equivalent is the fabric-permissions-api library, not wired yet: the defaults
 * stand, which are the NeoForge lines' defaults: info for everyone, the rest for operators.)
 */
public final class CityWorldPermissions {
    private CityWorldPermissions() {}

    public record Node(String name, boolean everyone) {}

    public static final Node INFO = new Node("info", true);
    public static final Node TELEPORT = new Node("teleport", false);
    public static final Node FIND = new Node("find", false);
    public static final Node SCHEMATIC = new Node("schematic", false);
    public static final Node EXPORT = new Node("export", false);

    public static Predicate<CommandSourceStack> check(Node node) {
        return source -> node.everyone() || source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }
}
