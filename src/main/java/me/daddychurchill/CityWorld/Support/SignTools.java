package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import me.daddychurchill.CityWorld.CityWorldServerEvents;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * The big signs in a player's hands (8.2; {@code cities.lots.signs.byHand}): taken down, put up, and changed, all by
 * the server, so a player with no mod at all does it.
 *
 * <ul>
 * <li><b>Down.</b> Hitting the wall a sign hangs on takes the sign and leaves the block, and it drops as an item with
 * its text, style and size. A sign whose wall goes, in whatever way, falls ({@link #gone}).</li>
 * <li><b>Up.</b> The item (a paper with data on it, drawn as a sign) used on a wall. One with a text goes up as it was;
 * a blank one asks for the text in the game's own sign editor.</li>
 * <li><b>Changed</b> by a click on its wall: with an empty hand its text; a dye, its letters; sneaking with a dye, a
 * board of that colour behind it, or none if that is its colour already; a glow ink sac lights it and an ink sac puts
 * it out; sneaking with an empty hand, its size. Anything else in the hand is not for the sign.</li>
 * <li><b>On a desk.</b> The item used on the top of a block stands there as a small name plate ({@link DeskPlates}),
 * read from where the player is. What is thin and stands free is hit and used by looking at it, whatever block is behind
 * it; its text and colours change as a big one's do. It falls when what it stands on goes.</li>
 * </ul>
 *
 * <p><b>The editor</b> needs a real sign in the world: the game answers a sign's text only to a sign block the player
 * may edit. So one stands in the open cell before the wall for as long as the player writes, and is taken away when the
 * game says that the writing is over: the client answers however its screen closes, and the block itself gives up on a
 * player who has gone too far ({@link SignBlockEntity#tick}).
 *
 * <p>Nothing here runs for a chunk being generated, and nothing goes through all entities: a sign is looked for in the
 * cells beside the block that was touched.
 */
public final class SignTools {

    private SignTools() {
    }

    /** The key of the sign on an item's data: its {@link SignDesign#encode() design}, or an empty text for a new one. */
    public static final String KEY = "cityworld_sign";

    /** How far along a wall, and how far down it, a sign that covers a cell may stand. */
    private static final int ALONG = 17, DOWN = 12;

    /** The clear wall left about a sign put up by hand, and the smallest its letters are made to fit, in blocks. */
    private static final double MARGIN = 0.05, LEAST = 0.2;

    /** A held button hits again every five ticks: how long the wall is left alone after its sign came down. */
    private static final int AGAIN = 7;

    /** How long a sign may stand open in the editor, in ticks. */
    private static final int LONGEST_EDIT = 20 * 60 * 10;

    /** A sign that hangs in the world. */
    private record Hung(Display.TextDisplay main, SignDesign design, Direction facing, String id) {
        double along() {
            return facing.getStepX() != 0 ? main.getZ() : main.getX();
        }

        double middle() {
            return main.getY() + design.height() / 2;
        }

        /** The cell of wall behind the foot of it. */
        BlockPos wall() {
            return main.blockPosition().relative(facing.getOpposite());
        }

        /** The cells of wall a sign covers, from {@link #wall}: along from and to, up from and to; null for none known. */
        static int[] extent(Display.TextDisplay main) {
            for (String tag : main.entityTags())
                if (tag.startsWith(TextSigns.WALL)) {
                    String[] n = tag.substring(TextSigns.WALL.length()).split("\\.");
                    try {
                        return n.length != 4 ? null : new int[] { Math.max(-ALONG, Integer.parseInt(n[0])),
                                Math.min(ALONG, Integer.parseInt(n[1])), Math.max(-DOWN, Integer.parseInt(n[2])),
                                Math.min(DOWN, Integer.parseInt(n[3])) };
                    } catch (NumberFormatException e) {
                        return null;
                    }
                }
            return null;
        }

        boolean covers(BlockPos cell) {
            BlockPos at = wall();
            int away = facing.getStepX() != 0 ? cell.getX() - at.getX() : cell.getZ() - at.getZ();
            int d = facing.getStepX() != 0 ? cell.getZ() - at.getZ() : cell.getX() - at.getX(), up = cell.getY() - at.getY();
            int[] e = away == 0 ? extent(main) : null;
            return e != null && d >= e[0] && d <= e[1] && up >= e[2] && up <= e[3];
        }

    }

    /** Where a desk plate stands: the middle of its face's foot, and the block under it. */
    private record Spot(double x, double y, double z, BlockPos under) {
    }

    /**
     * A sign being written: the sign block stands in {@code cell}, before the wall; {@code spot}: or by the desk whose
     * plate it is, facing {@code side} as that does, and null for a sign on a wall.
     */
    private record Edit(ServerLevel level, BlockPos cell, Direction side, SignDesign design, String id, double along,
            double middle, List<String> shown, long since, Spot spot) {
        /** The block that has to stay for the sign to be there. */
        BlockPos on() {
            return spot != null ? spot.under : cell.relative(side.getOpposite());
        }
    }

    private static final Map<UUID, Edit> EDITS = new HashMap<>();
    /** When each player last did something to a sign, by the server's ticks. */
    private static final Map<UUID, Integer> LAST = new HashMap<>();

    private static CityWorldSettingsData.Signs settings(ServerLevel level) {
        for (ServerLevel of : new ServerLevel[] { level, level.getServer().overworld() })
            if (of.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city)
                return city.resolvedSettings().cities().lots().signs();
        return CityWorldSettingsData.Signs.DEFAULT;
    }

    // ------------------------------------------------------------------------------------------------ finding one

    /** The signs that hang on a wall about this cell, on one side of it, or on any for {@code side} null. */
    private static List<Hung> about(ServerLevel level, BlockPos wall, Direction side) {
        List<Hung> out = new ArrayList<>();
        for (int turn = 0; turn < 2; turn++) { // along x, and along z
            if (side != null && (side.getStepX() != 0) != (turn == 1))
                continue;
            double x = turn == 0 ? ALONG : 1, z = turn == 0 ? 1 : ALONG;
            AABB box = new AABB(wall.getX() - x, wall.getY() - DOWN, wall.getZ() - z, wall.getX() + 1 + x, wall.getY() + 2,
                    wall.getZ() + 1 + z);
            for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, box, d -> d.entityTags().contains(TextSigns.MAIN))) {
                Hung sign = hung(d);
                if (sign != null && (side != null ? sign.facing == side : (sign.facing.getStepX() != 0) == (turn == 1)))
                    out.add(sign);
            }
        }
        return out;
    }

    /** The sign that a display is the main piece of; null for none that these tools can read. */
    private static Hung hung(Display.TextDisplay d) {
        SignDesign design = null;
        String id = null;
        for (String tag : d.entityTags())
            if (tag.startsWith(TextSigns.DESIGN))
                design = SignDesign.decode(tag.substring(TextSigns.DESIGN.length()));
            else if (tag.startsWith(TextSigns.ID))
                id = tag;
        return design == null || id == null ? null : new Hung(d, design, Direction.fromYRot(d.getYRot()), id);
    }

    private static Hung on(ServerLevel level, BlockPos wall, Direction side) {
        for (Hung h : about(level, wall, side))
            if (h.covers(wall))
                return h;
        return null;
    }

    private static void remove(ServerLevel level, Hung sign) {
        for (Display.TextDisplay part : level.getEntitiesOfClass(Display.TextDisplay.class,
                new AABB(sign.main.position(), sign.main.position()).inflate(0.5), d -> d.entityTags().contains(sign.id)))
            part.discard();
    }

    // ------------------------------------------------------------------------------------------------ down

    /** A player hits a block: whether that was for a sign on it, and not for the block. */
    public static boolean hit(ServerPlayer player, BlockPos pos, Direction side) {
        ServerLevel level = player.level();
        for (Edit edit : EDITS.values())
            if (edit.level == level && edit.cell.equals(pos))
                return true; // somebody is writing on it
        if (side == null || !allowed(player, level, pos))
            return false;
        Integer last = LAST.get(player.getUUID());
        int now = level.getServer().getTickCount();
        if (last != null && now - last < AGAIN && now >= last && last(player, pos))
            return true;
        DeskPlates.Standing plate = lookedAt(player, level);
        if (plate != null && settings(level).byHand()) {
            if (CityWorldServerEvents.mayHit(player, plate.main())) {
                fall(level, plate, !player.getAbilities().instabuild);
                LAST.put(player.getUUID(), now);
                HIT.put(player.getUUID(), pos.immutable());
            }
            return true;
        }
        if (side.getAxis().isVertical())
            return false;
        Hung sign = on(level, pos, side);
        if (sign == null || !settings(level).byHand())
            return false;
        if (!CityWorldServerEvents.mayHit(player, sign.main))
            return true;
        fall(level, sign, pos, !player.getAbilities().instabuild);
        LAST.put(player.getUUID(), now);
        HIT.put(player.getUUID(), pos.immutable());
        return true;
    }

    /** The wall cell each player last took a sign from. */
    private static final Map<UUID, BlockPos> HIT = new HashMap<>();

    private static boolean last(ServerPlayer player, BlockPos pos) {
        return pos.equals(HIT.get(player.getUUID()));
    }

    private static boolean allowed(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return player.mayBuild() && !player.isSpectator() && level.mayInteract(player, pos);
    }

    private static void fall(ServerLevel level, Hung sign, BlockPos from, boolean drops) {
        remove(level, sign);
        sound(level, from, SoundEvents.PAINTING_BREAK);
        if (drops && level.getGameRules().get(GameRules.ENTITY_DROPS))
            Block.popResourceFromFace(level, from, sign.facing, item(sign.design));
    }

    /**
     * A block has changed, and those beside it have been told: a sign on it falls when it is no wall any more. A pick, an
     * explosion, fire, water, falling sand and a command all come here; a piston does not ({@link #moved}).
     */
    public static void gone(ServerLevel level, BlockPos pos, BlockState now) {
        if ((now.isAir() || now.canBeReplaced()) && level.getServer().isSameThread())
            loosen(level, pos);
    }

    /** How far a piston's blocks may lie from it: twelve, and the head. */
    private static final int PUSH = 13;

    /**
     * A piston has moved blocks this way: a sign falls when a block of its wall was among them. Such a cell has another
     * block coming into it now, or none, and its own on the way to the next.
     */
    public static void moved(ServerLevel level, BlockPos piston, Direction way) {
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(piston).inflate(PUSH + 1),
                d -> d.entityTags().contains(DeskPlates.MAIN))) {
            DeskPlates.Standing plate = DeskPlates.standing(d);
            if (plate == null || !settings(level).byHand())
                continue;
            BlockPos under = BlockPos.containing(plate.box().getCenter().x, d.getY() - 0.01, plate.box().getCenter().z);
            BlockState now = level.getBlockState(under), over = level.getBlockState(under.above());
            if (now.isAir() || now.is(Blocks.MOVING_PISTON) || over.is(Blocks.MOVING_PISTON))
                fall(level, plate, true);
        }
        AABB reach = new AABB(piston).inflate(PUSH + ALONG, PUSH + DOWN, PUSH + ALONG);
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, reach, d -> d.entityTags().contains(TextSigns.MAIN))) {
            int[] e = Hung.extent(d);
            if (e == null)
                continue;
            Direction facing = Direction.fromYRot(d.getYRot());
            BlockPos wall = d.blockPosition().relative(facing.getOpposite());
            boolean z = facing.getStepX() != 0;
            for (BlockPos at : BlockPos.betweenClosed(wall.offset(z ? 0 : e[0], e[2], z ? e[0] : 0), wall.offset(z ? 0 : e[1], e[3], z ? e[1] : 0))) {
                if (at.distChessboard(piston) > PUSH)
                    continue;
                BlockState now = level.getBlockState(at);
                if (now.is(Blocks.MOVING_PISTON) || now.isAir() && level.getBlockState(at.relative(way)).is(Blocks.MOVING_PISTON)) {
                    Hung sign = hung(d);
                    if (sign != null && settings(level).byHand())
                        fall(level, sign, at.immutable(), true);
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ on a desk

    /** The desk plate a player looks at: the nearest their eyes meet before any block. */
    private static DeskPlates.Standing lookedAt(ServerPlayer player, ServerLevel level) {
        double reach = player.blockInteractionRange() + 0.5;
        Vec3 eye = player.getEyePosition(), to = eye.add(player.getLookAngle().scale(reach));
        DeskPlates.Standing best = null;
        double least = player.pick(reach, 1, false).getLocation().distanceTo(eye) + 0.05;
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(eye, to).inflate(1),
                d -> d.entityTags().contains(DeskPlates.MAIN))) {
            DeskPlates.Standing plate = DeskPlates.standing(d);
            Vec3 met = plate == null ? null : plate.box().inflate(0.02).clip(eye, to).orElse(null);
            if (met != null && met.distanceTo(eye) < least) {
                least = met.distanceTo(eye);
                best = plate;
            }
        }
        return best;
    }

    /** The desk plates that stand on a block. */
    private static List<DeskPlates.Standing> standingOn(ServerLevel level, BlockPos pos) {
        List<DeskPlates.Standing> out = new ArrayList<>();
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(pos).inflate(1, 0.5, 1),
                d -> d.entityTags().contains(DeskPlates.MAIN))) {
            DeskPlates.Standing plate = DeskPlates.standing(d);
            if (plate != null && plate.on(pos))
                out.add(plate);
        }
        return out;
    }

    private static void remove(ServerLevel level, DeskPlates.Standing plate) {
        for (Display part : level.getEntitiesOfClass(Display.class, new AABB(plate.main().position(), plate.main().position())
                .inflate(0.5), d -> d.entityTags().contains(plate.id())))
            part.discard();
    }

    private static void fall(ServerLevel level, DeskPlates.Standing plate, boolean drops) {
        remove(level, plate);
        BlockPos at = plate.main().blockPosition();
        sound(level, at, SoundEvents.PAINTING_BREAK);
        if (drops && level.getGameRules().get(GameRules.ENTITY_DROPS))
            Block.popResource(level, at, item(plate.design()));
    }

    private static void stand(ServerLevel level, SignDesign design, Direction facing, Spot spot, String id) {
        String of = id == null ? UUID.randomUUID().toString() : id.substring(TextSigns.ID.length());
        for (CompoundTag data : DeskPlates.data(spot.x, spot.y, spot.z, facing, design,
                Math.min(DeskPlates.RANGE, settings(level).viewRange()), of, TextSigns.TAG + ".by_hand"))
            EntityType.loadEntityRecursive(data, level, new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.TRIGGERED, false), e -> {
                level.addFreshEntity(e);
                return e;
            });
    }

    /** Whether something else is where a plate would stand: a block, or another plate than the one it is in place of. */
    private static boolean crowded(ServerLevel level, SignDesign design, Direction facing, Spot spot, String id) {
        AABB box = DeskPlates.box(spot.x, spot.y, spot.z, facing, design);
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (DeskPlates.meets(level.getBlockState(at), at.getX(), at.getY(), at.getZ(), box.move(0, 1e-3, 0)))
                return true;
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, box.inflate(1.5),
                d -> d.entityTags().contains(DeskPlates.MAIN))) {
            DeskPlates.Standing other = DeskPlates.standing(d);
            if (other != null && !other.id().equals(id) && other.box().intersects(box))
                return true;
        }
        return false;
    }

    /** A sign used on the top of a block: a plate there, read from where the player is. */
    private static void setDown(ServerPlayer player, ServerLevel level, ItemStack held, SignDesign design, BlockPos pos, Vec3 at) {
        Direction facing = player.getDirection().getOpposite();
        SignDesign plate = DeskPlates.fitted(design == null || design.text().isBlank() ? DeskPlates.blank()
                : DeskPlates.plate(design), DeskPlates.WIDEST);
        boolean z = facing.getStepX() != 0;
        // where it is put, but whole on the block: its face toward the player, its body behind that
        double half = plate.text().isBlank() ? 0.25 : plate.width() / 2 + DeskPlates.RIM;
        double u = z ? at.z - pos.getZ() : at.x - pos.getX(), d = z ? at.x - pos.getX() : at.z - pos.getZ();
        u = Math.max(half, Math.min(1 - half, u));
        boolean toLow = facing.getStepX() + facing.getStepZ() < 0; // (its body lies toward the block's far side)
        d = toLow ? Math.max(0.01, Math.min(0.99 - DeskPlates.DEEP, d)) : Math.max(0.01 + DeskPlates.DEEP, Math.min(0.99, d));
        Spot spot = new Spot(pos.getX() + (z ? d : u), at.y, pos.getZ() + (z ? u : d), pos.immutable());
        if (crowded(level, plate, facing, spot, null)
                || !CityWorldServerEvents.mayPlace(player, level, pos.above(), Direction.UP)) {
            tell(player, Say.tr("There is no room for a sign here."));
            return;
        }
        if (plate.text().isBlank()) {
            write(player, level, plate, null, facing, spot);
            return;
        }
        stand(level, plate, facing, spot, null);
        sound(level, pos, SoundEvents.PAINTING_PLACE);
        held.consume(1, player);
    }

    /** What a hand does to a plate that stands: an empty one writes, a dye and ink colour and light it. */
    private static void change(ServerPlayer player, ServerLevel level, ItemStack held, DeskPlates.Standing plate) {
        var main = plate.main();
        Spot spot = new Spot(main.getX(), main.getY(), main.getZ(),
                BlockPos.containing(main.getX() - plate.facing().getStepX() * DeskPlates.DEEP / 2, main.getY() - 0.01,
                        main.getZ() - plate.facing().getStepZ() * DeskPlates.DEEP / 2));
        if (held.isEmpty()) {
            write(player, level, plate.design(), plate.id(), plate.facing(), spot);
            return;
        }
        SignDesign is = dyed(plate.design(), held, player.isSecondaryUseActive());
        if (!is.hasBoard() || is.equals(plate.design()))
            return; // (a plate is never without its face)
        remove(level, plate);
        stand(level, is.withBoard(is.board(), false), plate.facing(), spot, plate.id());
        sound(level, main.blockPosition(), used(held));
        held.consume(1, player);
    }

    /** Stands the sign to write on in the first open cell by a plate: its own, the one over it, or those before them. */
    private static void write(ServerPlayer player, ServerLevel level, SignDesign design, String id, Direction facing, Spot spot) {
        BlockPos at = BlockPos.containing(spot.x, spot.y + 0.01, spot.z);
        for (BlockPos cell : List.of(at, at.above(), at.relative(facing), at.relative(facing).above()))
            if (level.getBlockState(cell).isAir()) {
                open(player, level, cell, facing, lines(design), design, id, 0, 0, spot);
                return;
            }
        tell(player, Say.tr("There is no room to write here."));
    }

    private static void written(ServerPlayer player, Edit edit, SignDesign design) {
        ServerLevel level = edit.level;
        DeskPlates.Standing old = null;
        if (edit.id != null)
            for (DeskPlates.Standing plate : standingOn(level, edit.spot.under))
                if (plate.id().equals(edit.id))
                    old = plate;
        ItemStack held = ItemStack.EMPTY;
        if (edit.id != null ? old == null : (held = blank(player)).isEmpty())
            return;
        // as large as it may be again, whatever the last words needed; back on its block if they were set at its edge
        SignDesign fits = DeskPlates.fitted(design.withSize(design.size(), Math.max(design.cap(), DeskPlates.CAPITAL)), DeskPlates.WIDEST);
        boolean z = edit.side.getStepX() != 0;
        double half = fits.width() / 2 + DeskPlates.RIM, low = z ? edit.spot.under.getZ() : edit.spot.under.getX();
        double u = z ? edit.spot.z : edit.spot.x;
        if (old == null || old.design().width() <= 1)
            u = Math.max(low + half, Math.min(low + 1 - half, u));
        Spot spot = new Spot(z ? edit.spot.x : u, edit.spot.y, z ? u : edit.spot.z, edit.spot.under);
        if (crowded(level, fits, edit.side, spot, edit.id)) {
            tell(player, Say.tr("There is no room for a sign here."));
            return;
        }
        if (old != null)
            remove(level, old);
        else
            held.consume(1, player);
        stand(level, fits, edit.side, spot, edit.id);
        sound(level, edit.spot.under, SoundEvents.PAINTING_PLACE);
    }

    // ------------------------------------------------------------------------------------------------ what holds it goes

    private static void loosen(ServerLevel level, BlockPos pos) {
        if (!EDITS.isEmpty())
            for (UUID who : List.copyOf(EDITS.keySet())) {
                Edit edit = EDITS.get(who);
                if (edit.level == level && edit.on().equals(pos))
                    close(who, edit);
            }
        for (DeskPlates.Standing plate : standingOn(level, pos))
            if (settings(level).byHand())
                fall(level, plate, true);
        for (Hung sign : about(level, pos, null))
            if (sign.covers(pos) && settings(level).byHand())
                fall(level, sign, pos, true);
    }

    // ------------------------------------------------------------------------------------------------ up, and changed

    /** A player uses a hand on a block: whether that was for a sign, and not for the block or what is held. */
    public static boolean use(ServerPlayer player, InteractionHand hand, BlockPos pos, Direction side, Vec3 at) {
        double along = side.getStepX() != 0 ? at.z : at.x;
        ServerLevel level = player.level();
        int now = level.getServer().getTickCount();
        Integer last = LAST.get(player.getUUID());
        if (hand == InteractionHand.OFF_HAND && last != null && now - last <= 1 && now >= last)
            return true; // the client asks for the other hand after an empty one
        for (Edit edit : EDITS.values())
            if (edit.level == level && edit.cell.equals(pos))
                return true;
        ItemStack held = player.getItemInHand(hand);
        String carried = carried(held);
        boolean dye = held.getItem() instanceof DyeItem, ink = held.is(Items.INK_SAC), glow = held.is(Items.GLOW_INK_SAC);
        if (carried == null && (hand != InteractionHand.MAIN_HAND || !(held.isEmpty() || dye || ink || glow)))
            return false;
        if (!allowed(player, level, pos))
            return false;
        if (settings(level).byHand()) {
            DeskPlates.Standing plate = lookedAt(player, level);
            if (plate != null) {
                LAST.put(player.getUUID(), now);
                if (carried != null)
                    tell(player, Say.tr("There is a sign here already."));
                else if (CityWorldServerEvents.mayUse(player, plate.main(), hand))
                    change(player, level, held, plate);
                return true;
            }
            if (carried != null && side == Direction.UP
                    && (player.isSecondaryUseActive() || level.getBlockState(pos).getMenuProvider(level, pos) == null)) {
                LAST.put(player.getUUID(), now);
                setDown(player, level, held, SignDesign.decode(carried), pos, at);
                return true;
            }
        }
        if (side.getAxis().isVertical())
            return false;
        Hung sign = on(level, pos, side);
        if (carried != null ? !settings(level).byHand() : sign == null || !settings(level).byHand())
            return false;
        boolean sneaks = player.isSecondaryUseActive();
        if (carried != null) {
            if (!sneaks && level.getBlockState(pos).getMenuProvider(level, pos) != null || !wall(level, pos, side))
                return false; // a chest opens
            LAST.put(player.getUUID(), now);
            if (sign != null)
                tell(player, Say.tr("There is a sign here already."));
            else
                putUp(player, level, held, SignDesign.decode(carried), pos, side, along);
            return true;
        }
        LAST.put(player.getUUID(), now);
        if (!CityWorldServerEvents.mayUse(player, sign.main, hand))
            return true;
        SignDesign was = sign.design, is = was;
        if (held.isEmpty() && !sneaks) {
            write(player, level, sign.design, sign.id, pos, side, sign.along(), sign.middle());
            return true;
        } else if (held.isEmpty()) {
            SignDesign.Size size = was.size() == SignDesign.Size.LARGE || was.size() == SignDesign.Size.PLATE
                    ? SignDesign.Size.SMALL : was.size().next();
            is = resized(level, was, size);
            tell(player, switch (size) {
            case LARGE -> Say.tr("Large sign");
            case NORMAL -> Say.tr("Normal sign");
            default -> Say.tr("Small sign");
            });
        } else
            is = dyed(was, held, sneaks);
        if (is.equals(was))
            return true;
        boolean same = held.isEmpty() || is.hasBoard() != was.hasBoard();
        Fit fit = same ? fit(level, is, side, pos, sign.along(), sign.middle(), is.cap(), sign.id) : null;
        if (same && fit == null) {
            tell(player, Say.tr("There is no room for that here."));
            return true;
        }
        remove(level, sign);
        if (fit != null)
            hang(level, fit, side, sign.id);
        else
            stand(level, is, side, sign.main.getX(), sign.main.getY(), sign.main.getZ(), sign.id);
        sound(level, pos, used(held));
        if (!(dye && was.hasBoard() && !is.hasBoard())) // (taking a board away costs no dye)
            held.consume(1, player);
        return true;
    }

    /** What a dye, a glow ink sac or an ink sac makes of a sign. */
    private static SignDesign dyed(SignDesign was, ItemStack held, boolean sneaks) {
        if (!(held.getItem() instanceof DyeItem dye))
            return was.withLit(held.is(Items.GLOW_INK_SAC));
        if (!sneaks)
            return was.withColor(held.getOrDefault(DataComponents.DYE, net.minecraft.world.item.DyeColor.WHITE).getTextColor());
        int board = held.getOrDefault(DataComponents.DYE, net.minecraft.world.item.DyeColor.WHITE).getTextureDiffuseColor() & 0xFFFFFF;
        SignDesign is = board == was.board() ? was.withBoard(-1, was.rounded())
                : was.withBoard(board, was.hasBoard() ? was.rounded() : true);
        return is.hasBoard() && BuildingSigns.contrast(is.color(), board) < 2 ? is.withColor(plain(board)) : is; // (letters
        // that would not be seen on it)
    }

    private static SoundEvent used(ItemStack held) {
        return held.isEmpty() ? SoundEvents.PAINTING_PLACE : held.getItem() instanceof DyeItem ? SoundEvents.DYE_USE
                : held.is(Items.GLOW_INK_SAC) ? SoundEvents.GLOW_INK_SAC_USE : SoundEvents.INK_SAC_USE;
    }

    private static SignDesign resized(ServerLevel level, SignDesign design, SignDesign.Size size) {
        var sizes = settings(level).sizes();
        SignDesign.Size boldest = SignDesign.Size.of(sizes.boldest(), null);
        SignDesign out = design.withSize(size, BuildingSigns.capital(sizes, size));
        return design.bold() && (boldest == null || size.ordinal() > boldest.ordinal()) ? out.thin() : out;
    }

    private static void putUp(ServerPlayer player, ServerLevel level, ItemStack held, SignDesign design, BlockPos pos,
            Direction side, double along) {
        if (!level.getBlockState(pos.relative(side)).isAir()
                || !CityWorldServerEvents.mayPlace(player, level, pos.relative(side), side)) {
            tell(player, Say.tr("There is no room for a sign here."));
            return;
        }
        double at = Math.round(along * 2) / 2.0;
        if (design == null || design.text().isBlank()) {
            BlockState wall = level.getBlockState(pos);
            SignDesign fresh = new SignDesign("", "", SignDesign.Size.NORMAL, 1, plain(wall.getMapColor(level, pos).col), -1, true,
                    false, false, false, 0, false, false, "", 0, "by_hand");
            write(player, level, resized(level, fresh, SignDesign.Size.NORMAL), null, pos, side, at, pos.getY() + 0.5);
            return;
        }
        double full = design.size() == SignDesign.Size.PLATE ? design.cap()
                : BuildingSigns.capital(settings(level).sizes(), design.size());
        Fit fit = fit(level, design, side, pos, at, pos.getY() + 0.5, full, null);
        if (fit == null) {
            tell(player, Say.tr("There is no room for a sign here."));
            return;
        }
        hang(level, fit, side, null);
        sound(level, pos, SoundEvents.PAINTING_PLACE);
        held.consume(1, player);
    }

    /** Black or white, whichever is read more easily on this. */
    static int plain(int behind) {
        return BuildingSigns.contrast(0x141414, behind) >= BuildingSigns.contrast(0xF4F4F0, behind) ? 0x141414 : 0xF4F4F0;
    }

    // ------------------------------------------------------------------------------------------------ fitted to the wall

    private record Fit(SignDesign design, double along, double foot, BlockPos wall) {
    }

    /** Whether a sign can hang on a cell: a whole face behind it, a window's too. */
    private static boolean wall(ServerLevel level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, side);
    }

    /**
     * Where a sign goes on the wall about a cell: over that cell, its middle as near to ({@code along}, {@code middle})
     * as the wall has room for, its capital letters {@code full} blocks tall or as much smaller as it must be; null for
     * no room. {@code id}: the sign it is in place of, which is not in the way.
     */
    private static Fit fit(ServerLevel level, SignDesign design, Direction side, BlockPos cell, double along, double middle,
            double full, String id) {
        List<Hung> others = about(level, cell, side);
        others.removeIf(h -> h.id.equals(id));
        boolean z = side.getStepX() != 0;
        int c = z ? cell.getZ() : cell.getX();
        Map<BlockPos, Boolean> known = new HashMap<>();
        java.util.function.Predicate<BlockPos> free = at -> known.computeIfAbsent(at, p -> level.isLoaded(p)
                && wall(level, p, side) && level.getBlockState(p.relative(side)).isAir() && others.stream().noneMatch(h -> h.covers(p)));
        for (double cap = full; cap >= Math.min(LEAST, full); cap *= 0.93) {
            SignDesign as = design.withSize(design.size(), cap);
            double wide = as.width(), high = as.height();
            int rows = (int) Math.ceil(high + 2 * MARGIN - 1e-6);
            Fit best = null;
            double least = Double.MAX_VALUE;
            for (int low = cell.getY() - rows + 1; low <= cell.getY(); low++) {
                if (!column(free, cell, z, c, low, rows))
                    continue;
                int a = c, b = c + 1;
                while (c - a < ALONG - 1 && column(free, cell, z, a - 1, low, rows))
                    a--;
                while (b - c < ALONG - 1 && column(free, cell, z, b, low, rows))
                    b++;
                double from = a + MARGIN + wide / 2, to = b - MARGIN - wide / 2;
                if (from > to + 1e-6)
                    continue;
                double at = Math.max(from, Math.min(to, along));
                // where it is asked for, or as near that as it may be between the courses
                double foot = Math.max(low + MARGIN, Math.min(low + rows - MARGIN - high, middle - high / 2));
                if (Math.abs(foot + high / 2 - middle) > 0.02)
                    foot = low + (rows - high) / 2;
                double cost = Math.abs(at - along) + 2 * Math.abs(foot + high / 2 - middle);
                if (cost < least - 1e-6) {
                    least = cost;
                    best = new Fit(as, at, foot, cell);
                }
            }
            if (best != null)
                return best;
        }
        return null;
    }

    private static boolean column(java.util.function.Predicate<BlockPos> free, BlockPos cell, boolean z, int u, int low, int rows) {
        for (int y = low; y < low + rows; y++)
            if (!free.test(z ? new BlockPos(cell.getX(), y, u) : new BlockPos(u, y, cell.getZ())))
                return false;
        return true;
    }

    private static void hang(ServerLevel level, Fit fit, Direction side, String id) {
        int out = side.getStepX() + side.getStepZ();
        double wall = side.getStepX() != 0 ? fit.wall.getX() : fit.wall.getZ();
        double plane = out > 0 ? wall + 1 + TextSigns.OFF_WALL : wall - TextSigns.OFF_WALL;
        stand(level, fit.design, side, side.getStepX() != 0 ? plane : fit.along, fit.foot, side.getStepX() != 0 ? fit.along : plane, id);
    }

    /** The entity the game makes of one of a sign's displays ({@link TextSigns#data}), in no world yet. */
    public static net.minecraft.world.entity.Entity load(ServerLevel level, CompoundTag data) {
        data.putString("id", "minecraft:text_display");
        return EntityType.loadEntityRecursive(data, level, new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.TRIGGERED, false), e -> e);
    }

    /** Stands a sign's displays in the world; {@code id}: the tag of the sign it was, or null for a new one. */
    private static void stand(ServerLevel level, SignDesign design, Direction side, double x, double y, double z, String id) {
        String of = id == null ? UUID.randomUUID().toString() : id.substring(TextSigns.ID.length());
        for (CompoundTag data : TextSigns.data(x, y, z, side, design, design.parts(), settings(level).viewRange(), of,
                TextSigns.TAG + ".by_hand", TextSigns.TAG + ".size." + design.size().key())) {
            data.putString("id", "minecraft:text_display");
            EntityType.loadEntityRecursive(data, level, new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.TRIGGERED, false), e -> {
                level.addFreshEntity(e);
                return e;
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ written

    /** Stands a sign block before the wall and opens it in the game's sign editor, with the sign's own lines in it. */
    private static void write(ServerPlayer player, ServerLevel level, SignDesign design, String id, BlockPos wall, Direction side,
            double along, double middle) {
        open(player, level, wall.relative(side), side, lines(design), design, id, along, middle, null);
    }

    private static void open(ServerPlayer player, ServerLevel level, BlockPos cell, Direction side, List<String> lines,
            SignDesign design, String id, double along, double middle, Spot spot) {
        Edit open = EDITS.get(player.getUUID());
        if (open != null)
            close(player.getUUID(), open);
        if (!level.getBlockState(cell).isAir() || !CityWorldServerEvents.mayPlace(player, level, cell, side)) {
            tell(player, Say.tr("There is no room to write here."));
            return;
        }
        level.setBlock(cell, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, side), QUIETLY);
        if (!(level.getBlockEntity(cell) instanceof SignBlockEntity sign)) {
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), QUIETLY);
            return;
        }
        SignText.Mutable text = sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT).asMutable();
        for (int i = 0; i < lines.size(); i++)
            text.setLine(i, Component.literal(lines.get(i)));
        sign.setText(text.asImmutable(), net.minecraft.world.level.block.entity.SignTextSlot.FRONT);
        sign.setAllowedPlayerEditor(player.getUUID());
        EDITS.put(player.getUUID(), new Edit(level, cell.immutable(), side, design, id, along, middle, lines,
                level.getServer().getTickCount(), spot));
        // the block, then what is on it, then the editor: the client opens it on the sign it has
        player.connection.send(new ClientboundBlockUpdatePacket(level, cell));
        player.connection.send(sign.getUpdatePacket());
        player.openTextEdit(sign, net.minecraft.world.level.block.entity.SignTextSlot.FRONT);
    }

    /** Set for the players who see it and for nothing else: no neighbour is told, nothing drops. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /**
     * Takes the sign block of an edit away, whatever became of the writing. Broken already, with its wall or by an
     * explosion, it has dropped a sign that was never anybody's: that goes too.
     */
    private static void close(UUID who, Edit edit) {
        EDITS.remove(who);
        if (edit.level.getBlockState(edit.cell).is(Blocks.OAK_WALL_SIGN))
            edit.level.setBlock(edit.cell, Blocks.AIR.defaultBlockState(), QUIETLY);
        else
            for (ItemEntity item : edit.level.getEntitiesOfClass(ItemEntity.class, new AABB(edit.cell).inflate(1.5),
                    i -> i.tickCount <= 2 && i.getItem().is(Items.OAK_SIGN))) {
                ItemStack left = item.getItem().copyWithCount(item.getItem().getCount() - 1);
                if (left.isEmpty())
                    item.discard();
                else
                    item.setItem(left);
                break;
            }
    }

    /** Every tick of the server: the signs being written, of which there are none or one or two. */
    public static void tick(MinecraftServer server) {
        if (EDITS.isEmpty())
            return;
        for (UUID who : List.copyOf(EDITS.keySet())) {
            Edit edit = EDITS.get(who);
            ServerPlayer player = server.getPlayerList().getPlayer(who);
            if (player == null || !edit.level.isLoaded(edit.cell) || server.getTickCount() - edit.since > LONGEST_EDIT
                    || !(edit.level.getBlockEntity(edit.cell) instanceof SignBlockEntity sign)) {
                close(who, edit);
                continue;
            }
            if (sign.getPlayerWhoMayEdit() != null)
                continue; // still writing
            List<String> typed = new ArrayList<>();
            for (int i = 0; i < SignText.LINES; i++)
                typed.add(sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT).getMessages(false).get(i).getString().strip());
            close(who, edit);
            written(player, edit, typed);
        }
    }

    private static void written(ServerPlayer player, Edit edit, List<String> typed) {
        if (typed.equals(edit.shown) || typed.stream().allMatch(String::isEmpty))
            return; // left as it was, or nothing said
        SignDesign design = read(edit.design, typed);
        if (edit.spot != null) {
            written(player, edit, design);
            return;
        }
        ServerLevel level = edit.level;
        BlockPos wall = edit.cell.relative(edit.side.getOpposite());
        Hung old = null;
        if (edit.id != null)
            for (Hung h : about(level, wall, edit.side))
                if (h.id.equals(edit.id))
                    old = h;
        ItemStack held = ItemStack.EMPTY;
        if (edit.id != null ? old == null : (held = blank(player)).isEmpty())
            return; // the sign, or the item it was to be made of, has gone meanwhile
        Fit fit = fit(level, design, edit.side, wall, edit.along, edit.middle, design.cap(), edit.id);
        if (fit == null) {
            tell(player, Say.tr("There is no room for a sign here."));
            return;
        }
        if (old != null)
            remove(level, old);
        else
            held.consume(1, player);
        hang(level, fit, edit.side, edit.id);
        sound(level, wall, SoundEvents.PAINTING_PLACE);
    }

    /** The blank sign a player carries, from the hands first. */
    private static ItemStack blank(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values())
            if ("".equals(carried(player.getItemInHand(hand))))
                return player.getItemInHand(hand);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if ("".equals(carried(player.getInventory().getItem(i))))
                return player.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    /** What the game's sign takes on a line, in pixels, and what says that a line goes on in the next. */
    private static final int LINE = 90;
    private static final String GOES_ON = " +";

    /**
     * A sign's text as four lines of the game's own sign. A line too long for one of them goes on in the next and says so
     * with a {@code +} at its end; the small line under a name stands last, in brackets.
     */
    static List<String> lines(SignDesign design) {
        List<String> out = new ArrayList<>();
        for (String line : design.text().split("\n", -1))
            wrap(out, line);
        if (design.hasUnder())
            wrap(out, "(" + design.under() + ")");
        while (out.size() < SignText.LINES)
            out.add("");
        return new ArrayList<>(out.subList(0, SignText.LINES));
    }

    private static void wrap(List<String> out, String line) {
        String rest = line.strip();
        while (GlyphWidths.of(rest, false) > LINE) {
            int cut = -1;
            for (int i = rest.indexOf(' '); i > 0 && GlyphWidths.of(rest.substring(0, i) + GOES_ON, false) <= LINE; i = rest.indexOf(' ', i + 1))
                cut = i;
            if (cut < 0)
                break; // one long word: the game shows it over the sign's edge
            out.add(rest.substring(0, cut) + GOES_ON);
            rest = rest.substring(cut + 1).strip();
        }
        if (!rest.isEmpty())
            out.add(rest);
    }

    /** The sign that four typed lines ask for. */
    static SignDesign read(SignDesign design, List<String> typed) {
        List<String> said = new ArrayList<>();
        boolean goesOn = false;
        for (String line : typed) {
            boolean more = line.endsWith(GOES_ON) || line.equals(GOES_ON.strip());
            String text = more ? line.substring(0, line.length() - 1).strip() : line;
            if (goesOn && !said.isEmpty())
                said.set(said.size() - 1, (said.get(said.size() - 1) + " " + text).strip());
            else if (!text.isEmpty())
                said.add(text);
            goesOn = more;
        }
        String last = said.isEmpty() ? "" : said.get(said.size() - 1), under = "";
        if (said.size() > 1 && last.length() > 2 && last.startsWith("(") && last.endsWith(")")) {
            under = last.substring(1, last.length() - 1).strip();
            said.remove(said.size() - 1);
        }
        return design.withText(String.join("\n", said), under);
    }

    /** A player has left: the sign they were writing is taken away. */
    public static void left(ServerPlayer player) {
        Edit edit = EDITS.get(player.getUUID());
        if (edit != null)
            close(player.getUUID(), edit);
        LAST.remove(player.getUUID());
        HIT.remove(player.getUUID());
    }

    /** The server stops, before it saves: no sign block is left standing. */
    public static void stop() {
        for (UUID who : List.copyOf(EDITS.keySet()))
            close(who, EDITS.get(who));
        LAST.clear();
        HIT.clear();
    }

    // ------------------------------------------------------------------------------------------------ the item

    /** The sign on an item: its design, an empty text for a new one, null for anything else. */
    private static String carried(ItemStack stack) {
        CustomData data = stack.is(Items.PAPER) ? stack.get(DataComponents.CUSTOM_DATA) : null;
        return data == null ? null : data.copyTag().getString(KEY).orElse(null);
    }

    /**
     * A sign to carry; {@code design} null for a new one, which the recipe {@code cityworld:building_sign} makes too: what
     * is written there must be what is written here, or the two do not stack.
     */
    public static ItemStack item(SignDesign design) {
        ItemStack stack = new ItemStack(Items.PAPER);
        CompoundTag data = new CompoundTag();
        data.putString(KEY, design == null ? "" : design.encode());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("oak_sign"));
        stack.set(DataComponents.ITEM_NAME, Say.tr("Building sign"));
        stack.set(DataComponents.LORE, new ItemLore(design == null
                ? List.of(Say.tr("Use it on a wall and write the name."), Say.tr("On top of a desk it is a small name plate."),
                        Say.tr("Hit the sign to take it down."))
                : List.of(Component.literal(design.text().replace('\n', ' ')), Say.tr("Use it on a wall to put it up."),
                        Say.tr("On top of a desk it is a small name plate."))));
        return stack;
    }

    // ------------------------------------------------------------------------------------------------ said and heard

    private static void tell(ServerPlayer player, Component text) {
        player.sendOverlayMessage(text);
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
    }
}
