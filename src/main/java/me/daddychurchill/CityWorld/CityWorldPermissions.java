package me.daddychurchill.CityWorld;

import java.util.function.Predicate;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * Permission nodes for CityWorld's commands, on Fabric.
 *
 * <p>The NeoForge lines ask NeoForge's PermissionAPI; Fabric's twin is lucko's fabric-permissions-api (shipped inside
 * this jar), which LuckPerms and the other permissions mods answer. The nodes are the same names
 * ({@code cityworld.info}, ...: NODES.md) with the same defaults, so nothing changes for a server with no permissions
 * mod: {@code info} for everyone, the rest for operators (level 2, what {@code LEVEL_GAMEMASTERS} answered before
 * nodes existed). The library asks about any command source, so the console and command blocks keep their op level
 * as on NeoForge.
 */
public final class CityWorldPermissions {
    private CityWorldPermissions() {}

    /** A node: its full name ({@code cityworld.<name>}) and whether everyone has it when nobody says. */
    public record Node(String name, boolean everyone) {
        public String getNodeName() {
            return CityWorldMod.MODID + "." + name;
        }
    }

    /** {@code /cityinfo}, {@code /citymap}: reads only. Default: everyone. */
    public static final Node INFO = new Node("info", true);
    /** {@code /cityworld}: in and out of the CityWorld dimension. Default: operators. */
    public static final Node TELEPORT = new Node("teleport", false);
    /** {@code /cityfind}, {@code /cwlocate}, their {@code tp} forms included. Default: operators. */
    public static final Node FIND = new Node("find", false);
    /** {@code /cityschem}: writes blocks. Default: operators. */
    public static final Node SCHEMATIC = new Node("schematic", false);
    /** {@code /cityexport}: writes a file. Default: operators. */
    public static final Node EXPORT = new Node("export", false);

    public static Predicate<CommandSourceStack> check(Node node) {
        return node.everyone() ? Permissions.require(node.getNodeName(), true)
                : Permissions.require(node.getNodeName(), net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
    }
}
