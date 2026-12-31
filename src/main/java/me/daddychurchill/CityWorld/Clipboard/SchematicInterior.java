package me.daddychurchill.CityWorld.Clipboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot;
import me.daddychurchill.CityWorld.Plats.WorkFloors;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Support.CivicPlan;
import me.daddychurchill.CityWorld.Support.DepotFitter;
import me.daddychurchill.CityWorld.Support.FloorGrid;
import me.daddychurchill.CityWorld.Support.FrostedGlass;
import me.daddychurchill.CityWorld.Support.Furniture;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.InteriorPlan;
import me.daddychurchill.CityWorld.Support.InteriorPlan.Flight;
import me.daddychurchill.CityWorld.Support.InteriorPlan.Slot;
import me.daddychurchill.CityWorld.Support.InteriorPlan.Storey;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.OfficeFitter;
import me.daddychurchill.CityWorld.Support.OfficePlan;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Furnishes a schematic that is an empty shell, as its sidecar's {@code Interior:} says (8.2, in worlds made with it;
 * setting {@code treasures.interiors.schematics}). {@link InteriorPlan} finds the storeys, a way up to each and where
 * things can stand; what is stood there is, by the name given for the storey:
 * <ul>
 * <li>{@code offices}, {@code cubicles}, {@code library}, {@code civic_offices}, {@code courtrooms},
 * {@code classrooms}, {@code storage}: a planned floor, as in a building of the city's own ({@link OfficePlan},
 * {@link CivicPlan}), chunk by chunk;</li>
 * <li>any other furnisher of a building kind, and a pack's own name: rooms three by three along the walls, a room file
 * for them first;</li>
 * <li>{@code temple}: shrines, cushions and lamps, above them scriptures, a tea room and at the top a bell;
 * {@code hotel_rooms}: what goes with the beds that are there; {@code empty}: nothing.</li>
 * </ul>
 * The whole build is planned once, from its place and the world's seed, and each of its chunks draws its own part.
 */
final class SchematicInterior {

	static final String TEMPLE = "cityworld:temple", HOTEL = "cityworld:hotel_rooms", NONE = "cityworld:empty";
	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
	private static final Material CANDLE = Material.of("minecraft:candle"), DAIS = Material.POLISHED_GRANITE,
			DAIS_SLAB = Material.of("minecraft:polished_granite_slab"), BAMBOO = Material.of("minecraft:potted_bamboo");
	private static final Material[] CUSHIONS = { Material.RED_CARPET, Material.ORANGE_CARPET };

	/** One block: {@code face} null where it has none; {@code furniture}: a pool's piece, stood as furniture is. */
	private record Put(int x, int y, int z, Material block, BlockFace face, boolean furniture, String... props) {
	}

	private final long key;
	private final InteriorPlan plan;
	private final Material[] blocks;
	private final List<Put> puts = new ArrayList<>();
	private final Map<Slot, RoomProvider> rooms = new HashMap<>();
	private final Map<Storey, String> planned = new IdentityHashMap<>();
	private final java.util.Set<Storey> bare = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
	private final int top;

	static boolean known(String use) {
		return use.equals(TEMPLE) || use.equals(HOTEL) || DataBuildingLot.roomNames().contains(use) || !use.startsWith("cityworld:");
	}

	static void draw(CityWorldGenerator generator, RealBlocks chunk, Clipboard clip, int nwX, int base, int nwZ,
			Rotation rotation, Mirror mirror) {
		if (clip.interior.isEmpty() || !generator.flatWalls || !generator.getSettings().includeBuildingInteriors
				|| !generator.getSettings().interiors.schematics())
			return;
		long key = RoomFiles.mix(generator.getWorldSeed(), 0x696E736964L, nwX, base, nwZ, rotation.ordinal(), mirror.ordinal());
		SchematicInterior inside = clip.interiorPlan;
		if (inside == null || inside.key != key)
			clip.interiorPlan = inside = new SchematicInterior(clip, key, nwX, nwZ, rotation, mirror);
		inside.draw(generator, chunk, clip, nwX, base, nwZ);
	}

	private SchematicInterior(Clipboard clip, long key, int nwX, int nwZ, Rotation rotation, Mirror mirror) {
		this.key = key;
		Templates.Cells cells = clip.cells();
		boolean swap = Clipboard.swapsFootprint(rotation);
		int w = swap ? clip.sizeZ : clip.sizeX, l = swap ? clip.sizeX : clip.sizeZ, h = clip.sizeY;
		byte[] kinds = new byte[cells.palette().size()];
		Material[] made = new Material[kinds.length];
		for (int i = 0; i < kinds.length; i++) {
			kinds[i] = kind(cells.palette().get(i));
			made[i] = Material.of(cells.palette().get(i).getBlock());
		}
		int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
		for (int[] c : new int[][] { { 0, 0 }, { clip.sizeX - 1, 0 }, { 0, clip.sizeZ - 1 }, { clip.sizeX - 1, clip.sizeZ - 1 } }) {
			BlockPos t = StructureTemplate.transform(new BlockPos(c[0], 0, c[1]), mirror, rotation, BlockPos.ZERO);
			minX = Math.min(minX, t.getX());
			minZ = Math.min(minZ, t.getZ());
		}
		byte[] what = new byte[w * h * l];
		blocks = new Material[w * h * l];
		for (int x = 0; x < clip.sizeX; x++)
			for (int z = 0; z < clip.sizeZ; z++) {
				BlockPos t = StructureTemplate.transform(new BlockPos(x, 0, z), mirror, rotation, BlockPos.ZERO);
				int px = t.getX() - minX, pz = t.getZ() - minZ;
				for (int y = 0; y < h; y++) {
					int state = cells.at()[(y * clip.sizeZ + z) * clip.sizeX + x], c = (y * l + pz) * w + px;
					if (state >= 0) {
						what[c] = kinds[state];
						blocks[c] = made[state];
					}
				}
			}
		plan = new InteriorPlan(w, h, l, what, Math.floorMod(nwX, 16), Math.floorMod(nwZ, 16), key);
		int most = 0;
		for (Storey s : plan.storeys)
			most = Math.max(most, s.number);
		top = most;
		for (Storey s : plan.storeys) {
			String use = clip.interior.get(Math.min(s.number, clip.interior.size() - 1));
			if (use.equals(NONE))
				bare.add(s);
			else if (use.equals(TEMPLE))
				temple(s);
			else if (use.equals(HOTEL))
				hotel(s);
			else if (plansFloor(use))
				planned.put(s, use);
			else {
				RoomProvider provider = DataBuildingLot.furnisher(use);
				if (provider != null)
					for (Slot slot : plan.slots(s))
						rooms.put(slot, provider);
			}
		}
	}

	private static byte kind(BlockState state) {
		var block = state.getBlock();
		if (block instanceof net.minecraft.world.level.block.DoorBlock || block instanceof net.minecraft.world.level.block.FenceGateBlock)
			return InteriorPlan.DOOR;
		if (block instanceof net.minecraft.world.level.block.LadderBlock || block instanceof net.minecraft.world.level.block.VineBlock)
			return InteriorPlan.CLIMB;
		if (block instanceof net.minecraft.world.level.block.SlabBlock && state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
				== net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
			return InteriorPlan.LOW;
		if (block instanceof net.minecraft.world.level.block.StairBlock || block instanceof net.minecraft.world.level.block.SlabBlock)
			return InteriorPlan.STEP;
		var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		if (shape.isEmpty() || block instanceof net.minecraft.world.level.block.CarpetBlock)
			return InteriorPlan.THIN;
		return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && state.canOcclude() ? InteriorPlan.FULL
				: InteriorPlan.PART;
	}

	// ---- what stands where -----------------------------------------------------------------------------------

	private void put(int x, int y, int z, Material block, BlockFace face, String... props) {
		if (block != null)
			puts.add(new Put(x, y, z, block, face, false, props));
	}

	private void temple(Storey s) {
		if (s.number == 0 || s.number > 0 && s.number < top && plan.corners(s).size() >= 3)
			shrines(s);
		else if (s.number == top)
			bell(s);
		else if (s.number % 2 == 1)
			scriptures(s);
		else
			tea(s);
	}

	private void cushion(Storey s, int x, int z, int colour) {
		if (s.free(x, z))
			put(x, s.y, z, CUSHIONS[Math.floorMod(colour, CUSHIONS.length)], null);
	}

	/** A shrine in every corner, rows of cushions round the middle, and bamboo and pots by the ways in. */
	private void shrines(Storey s) {
		int y = s.y;
		for (int[] c : plan.corners(s)) {
			int x = c[0], z = c[1], ax = -InteriorPlan.DX[c[3]], az = -InteriorPlan.DZ[c[2]];
			if (!s.has(x + ax, z) || !s.has(x, z + az) || !s.has(x + ax, z + az)
					|| !s.stand(s.cell(x, z), s.cell(x + ax, z), s.cell(x, z + az), s.cell(x + ax, z + az)))
				continue;
			put(x, y, z, DAIS, null);
			put(x, y + 1, z, DAIS, null);
			put(x, y + 2, z, Material.GOLD_BLOCK, null);
			for (int[] side : new int[][] { { x + ax, z }, { x, z + az } }) {
				put(side[0], y, side[1], DAIS, null);
				put(side[0], y + 1, side[1], CANDLE, BlockFace.NORTH, "candles", "3", "lit", "true");
			}
			put(x + ax, y, z + az, DAIS_SLAB, null);
		}
		int mx = (s.x1 + s.x2) / 2, mz = (s.z1 + s.z2) / 2;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				int ring = Math.max(Math.abs(x - mx), Math.abs(z - mz));
				if (ring >= 3 && ring % 2 == 1 && Math.floorMod(x - mx + z - mz, 2) == 0 && Math.abs(x - mx) != Math.abs(z - mz))
					cushion(s, x, z, ring / 2);
			}
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (s.free(x, z) && againstWall(s, x, z) && byKept(s, x, z) && s.stand(s.cell(x, z))) {
					clearPut(x, y, z); // (a cushion)
					if (plan.tie(x, y, z) < 0.5)
						put(x, y, z, Material.DECORATED_POT, BlockFace.NORTH);
					else {
						put(x, y, z, DAIS, null);
						put(x, y + 1, z, BAMBOO, null);
					}
				}
	}

	private void clearPut(int x, int y, int z) {
		puts.removeIf(p -> p.x == x && p.y == y && p.z == z);
	}

	private boolean againstWall(Storey s, int x, int z) {
		for (int side = 0; side < 4; side++)
			if (s.wall(x, z, side, 2))
				return true;
		return false;
	}

	private boolean byKept(Storey s, int x, int z) {
		for (int side = 0; side < 4; side++) {
			int nx = x + InteriorPlan.DX[side], nz = z + InteriorPlan.DZ[side];
			if (s.has(nx, nz) && s.keep[s.cell(nx, nz)])
				return true;
		}
		return false;
	}

	/** Shelves of scriptures in rows either side of the middle, a lectern at the end of each, cushions between. */
	private void scriptures(Storey s) {
		int mx = (s.x1 + s.x2) / 2, mz = (s.z1 + s.z2) / 2;
		boolean alongX = plan.tie(s.y, 3, 5) < 0.5;
		int reach = (alongX ? s.x2 - s.x1 : s.z2 - s.z1) / 2 - 1, deep = (alongX ? s.z2 - s.z1 : s.x2 - s.x1) / 2 - 1;
		for (int row = -deep + 1; row <= deep - 1; row++) {
			if (Math.floorMod(row, 3) != 1 && deep > 3)
				continue;
			for (int half = -1; half <= 1; half += 2) {
				int long_ = Math.min(5, reach - 2);
				int[] cells = new int[Math.max(0, long_)];
				boolean ok = cells.length >= 2;
				for (int i = 0; i < cells.length && ok; i++) {
					int along = half * (2 + i), x = alongX ? mx + along : mx + row, z = alongX ? mz + row : mz + along;
					ok = s.free(x, z);
					if (ok)
						cells[i] = s.cell(x, z);
				}
				if (!ok || !s.stand(cells))
					continue;
				for (int i = 0; i < cells.length; i++) {
					int x = cells[i] / plan.l, z = cells[i] % plan.l;
					BlockFace face = alongX ? row > 0 ? BlockFace.NORTH : BlockFace.SOUTH : row > 0 ? BlockFace.WEST : BlockFace.EAST;
					if (i == 0) {
						put(x, s.y, z, Material.LECTERN, alongX ? half > 0 ? BlockFace.WEST : BlockFace.EAST
								: half > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
						continue;
					}
					for (int up = 0; up < 2; up++)
						put(x, s.y + up, z, plan.tie(x, s.y + up, z) < 0.3 ? Material.CHISELED_BOOKSHELF : Material.BOOKSHELF, face);
				}
			}
		}
		for (int i = -reach; i <= reach; i += 2)
			cushion(s, alongX ? mx + i : mx, alongX ? mz : mz + i, i / 2);
	}

	/** Low tables, a cushion on each side of them. */
	private void tea(Storey s) {
		int mx = (s.x1 + s.x2) / 2, mz = (s.z1 + s.z2) / 2;
		for (int x = s.x1 + 1; x < s.x2; x++)
			for (int z = s.z1 + 1; z < s.z2; z++) {
				if (Math.floorMod(x - mx, 4) != 2 || Math.floorMod(z - mz, 4) != 2)
					continue;
				boolean ok = s.free(x, z);
				for (int d = 0; d < 4 && ok; d++)
					ok = s.free(x + InteriorPlan.DX[d], z + InteriorPlan.DZ[d]);
				if (!ok || !s.stand(s.cell(x, z)))
					continue;
				put(x, s.y, z, Material.DARK_OAK_SLAB, null);
				for (int d = 0; d < 4; d++)
					cushion(s, x + InteriorPlan.DX[d], z + InteriorPlan.DZ[d], d / 2);
			}
	}

	/** The top of it: a bell in a frame, candles round it, and what the temple keeps up here. */
	private void bell(Storey s) {
		int bx = -1, bz = -1;
		double near = 99;
		int mx = (s.x1 + s.x2) / 2, mz = (s.z1 + s.z2) / 2;
		for (int x = s.x1 + 1; x < s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				double away = Math.hypot(x - mx, z - mz);
				if (away < near && s.free(x - 1, z) && s.free(x, z) && s.free(x + 1, z) && plan.at(x, s.y + 2, z) == InteriorPlan.AIR
						&& s.joined(s.cell(x - 1, z), s.cell(x, z), s.cell(x + 1, z))) {
					near = away;
					bx = x;
					bz = z;
				}
			}
		if (bx >= 0 && s.stand(s.cell(bx - 1, bz), s.cell(bx, bz), s.cell(bx + 1, bz))) {
			for (int side = -1; side <= 1; side += 2)
				for (int up = 0; up < 2; up++)
					put(bx + side, s.y + up, bz, Material.DARK_OAK_FENCE, null);
			for (int side = -1; side <= 1; side++)
				put(bx + side, s.y + 2, bz, Material.DARK_OAK_PLANKS, null);
			put(bx, s.y + 1, bz, Material.BELL, BlockFace.NORTH, "attachment", "ceiling");
		}
		int found = 0;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				boolean edge = !s.has(x - 1, z) && !s.has(x, z - 1) || !s.has(x + 1, z) && !s.has(x, z + 1)
						|| !s.has(x - 1, z) && !s.has(x, z + 1) || !s.has(x + 1, z) && !s.has(x, z - 1);
				if (edge && s.stand(s.cell(x, z))) {
					put(x, s.y, z, found++ == 0 ? Material.CHEST : DAIS, x > mx ? BlockFace.WEST : BlockFace.EAST);
					if (found > 1)
						put(x, s.y + 1, z, CANDLE, BlockFace.NORTH, "candles", "4", "lit", "true");
				}
			}
	}

	/** What an hotel has beside the bed: a television on its cabinet, somewhere to write, a wardrobe, a lamp. */
	private void hotel(Storey s) {
		Odds odds = new Odds(RoomFiles.mix(key, s.y, s.x1, s.z1));
		if (s.cells > 90)
			return; // a landing, a lobby
		Material cabinet = FurnitureTags.pick(FurnitureTags.DRAWER, odds, 1, 1, 1), tv = FurnitureTags.pick(FurnitureTags.TV, odds, 1, 1, 1),
				wardrobe = FurnitureTags.pick(FurnitureTags.WARDROBE, odds, 1, 1, 2), desk = FurnitureTags.pick(FurnitureTags.DESK, odds, 1, 1, 1),
				chair = FurnitureTags.pick(FurnitureTags.CHAIR, odds, 1, 1, 2), lamp = FurnitureTags.pick(FurnitureTags.FLOOR_LAMP, odds, 1, 1, 2);
		boolean pack = tv != null && !tv.equals(cabinet);
		int[] at = spot(s, true, 11);
		if (at != null) {
			furnish(at[0], s.y, at[1], cabinet == null ? Material.BARREL : cabinet, FACES[at[2] ^ 1]);
			if (pack)
				furnish(at[0], s.y + 1, at[1], tv, FACES[at[2] ^ 1]);
		}
		at = spot(s, false, 13);
		if (at != null) {
			int side = at[2] ^ 1, cx = at[0] + InteriorPlan.DX[side], cz = at[1] + InteriorPlan.DZ[side];
			if (desk != null)
				furnish(at[0], s.y, at[1], desk, FACES[side]);
			else
				put(at[0], s.y, at[1], Material.SPRUCE_SLAB, null, "type", "top");
			if (s.stand(s.cell(cx, cz)))
				furnish(cx, s.y, cz, chair == null ? Material.SPRUCE_STAIRS : chair, chair == null ? FACES[side] : FACES[side ^ 1]);
		}
		at = wardrobe == null ? null : spot(s, true, 17);
		if (at != null)
			furnish(at[0], s.y, at[1], wardrobe, FACES[at[2] ^ 1]);
		at = lamp == null ? null : spot(s, false, 19);
		if (at != null)
			furnish(at[0], s.y, at[1], lamp, FACES[at[2] ^ 1]);
	}

	private void furnish(int x, int y, int z, Material block, BlockFace look) {
		puts.add(new Put(x, y, z, block, look, true));
	}

	/** A place against a wall with floor before it, taken: {@code {x, z, side}}; which is the place's own chance. */
	private int[] spot(Storey s, boolean solid, int salt) {
		int[] best = null;
		double most = -1;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				for (int side = 0; side < 4; side++) {
					int fx = x - InteriorPlan.DX[side], fz = z - InteriorPlan.DZ[side];
					if (!s.free(x, z) || !s.wall(x, z, side, solid ? 2 : 1) || !s.has(fx, fz) || s.taken[s.cell(fx, fz)]
							|| plan.at(fx, s.y, fz) != InteriorPlan.AIR)
						continue;
					double t = plan.tie(x * 4 + side, salt + s.y, z);
					if (t > most && s.joined(s.cell(x, z))) {
						most = t;
						best = new int[] { x, z, side };
					}
				}
		if (best != null)
			s.take(best[0], best[1]);
		return best;
	}

	// ---- drawing ---------------------------------------------------------------------------------------------

	private void draw(CityWorldGenerator generator, RealBlocks chunk, Clipboard clip, int nwX, int base, int nwZ) {
		int ox = nwX - chunk.getOriginX(), oz = nwZ - chunk.getOriginZ();
		for (int[] r : plan.raised)
			if (in(r[0] + ox, r[2] + oz))
				whole(chunk, r[0] + ox, base + r[1], r[2] + oz);
		for (int[] c : plan.cut)
			if (in(c[0] + ox, c[2] + oz))
				chunk.setBlock(c[0] + ox, base + c[1], c[2] + oz, Material.AIR);
		for (Flight f : plan.flights)
			flight(chunk, f, ox, base, oz);
		for (int[] r : plan.rails)
			if (in(r[0] + ox, r[2] + oz) && chunk.isEmpty(r[0] + ox, base + r[1], r[2] + oz)) {
				Material rail = like(r[0], r[1] - 1, r[2], "fence", Material.DARK_OAK_FENCE);
				chunk.setBlock(r[0] + ox, base + r[1], r[2] + oz, rail);
				chunk.reconnect(r[0] + ox, base + r[1], r[2] + oz);
			}
		for (Put p : puts) {
			int x = p.x + ox, y = base + p.y, z = p.z + oz;
			if (!in(x, z) || !chunk.isEmpty(x, y, z))
				continue;
			if (p.furniture)
				chunk.setFurniture(x, y, z, p.block, FurnitureTags.facingFor(p.block, p.face));
			else if (p.props.length > 0)
				chunk.setBlock(x, y, z, p.block, p.face == null ? BlockFace.NORTH : p.face, p.props);
			else if (p.face != null)
				chunk.setBlock(x, y, z, p.block, p.face);
			else
				chunk.setBlock(x, y, z, p.block);
			chunk.reconnect(x, y, z);
		}
		for (Map.Entry<Slot, RoomProvider> e : rooms.entrySet())
			room(generator, chunk, e.getKey(), e.getValue(), ox, base, oz);
		for (Storey s : plan.storeys)
			if (planned.containsKey(s))
				floor(generator, chunk, s, planned.get(s), ox, base, oz);
		lamps(generator, chunk, ox, base, oz);
	}

	/** The slab that lies here, whatever the build's or a fit-out's own is, made whole. */
	private static void whole(RealBlocks chunk, int x, int y, int z) {
		BlockState slab = chunk.getActualBlock(x, y, z).getBlockData();
		if (slab.getBlock() instanceof net.minecraft.world.level.block.SlabBlock)
			chunk.setBlockState(x, y, z, slab.setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
					net.minecraft.world.level.block.state.properties.SlabType.DOUBLE)
					.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, false));
	}

	private static boolean in(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16;
	}

	private Material block(int x, int y, int z) {
		return x < 0 || x >= plan.w || y < 0 || y >= plan.h || z < 0 || z >= plan.l ? null : blocks[(y * plan.l + z) * plan.w + x];
	}

	/** A shape of the block at a cell of the build (its floor's stairs, its fence), or where there is none another. */
	private Material like(int x, int y, int z, String shape, Material other) {
		Material of = block(x, y, z);
		Material found = of == null ? null : DataBuildingLot.shapeOf(of, shape);
		if (found == null && of != null && shape.equals("fence"))
			found = DataBuildingLot.shapeOf(of, "wall");
		return found == null ? other : found;
	}

	private void flight(RealBlocks chunk, Flight f, int ox, int base, int oz) {
		int dx = InteriorPlan.DX[f.side()], dz = InteriorPlan.DZ[f.side()];
		if (f.wide() == 0) {
			if (in(f.x() + ox, f.z() + oz))
				chunk.setLadder(f.x() + ox, base + f.y(), base + f.y() + f.rise(), f.z() + oz, FACES[f.wall() ^ 1]);
			return;
		}
		Material stairs = like(f.x() + dx * f.rise(), f.y() + f.rise() - 1, f.z() + dz * f.rise(), "stairs", Material.DARK_OAK_STAIRS);
		for (int j = 0; j < f.wide(); j++)
			for (int i = 0; i < f.rise(); i++) {
				int x = f.x() - InteriorPlan.DX[f.wall()] * j + dx * i + ox, z = f.z() - InteriorPlan.DZ[f.wall()] * j + dz * i + oz;
				if (in(x, z))
					chunk.setStair(x, base + f.y() + i, z, stairs, FACES[f.side()]);
			}
	}

	private void room(CityWorldGenerator generator, RealBlocks chunk, Slot slot, RoomProvider provider, int ox, int base, int oz) {
		int x = slot.x() + ox, z = slot.z() + oz, y = base + slot.storey().y;
		if (!in(x, z) || !in(x + 2, z + 2))
			return;
		int height = slot.storey().ceiling(slot.x() + 1, slot.z() + 1) - slot.storey().y;
		Odds odds = new Odds(RoomFiles.mix(key, slot.x(), slot.storey().y, slot.z()));
		BlockFace side = FACES[slot.side()];
		if (!RoomFiles.drawGridRoom(generator, chunk, provider, provider.roomCount(), x, y, z, 3, height, 3, side, (a, b) -> false)) {
			provider.drawFixtures(generator, chunk, odds, slot.storey().number, x, y, z, 3, height, 3, side, wall(slot.storey()),
					Material.GLASS_PANE);
			Furniture.accentRoom(generator, chunk, odds, x, y, z, 3, 3);
		}
	}

	/** What most of a storey's walls are of: a room built in it is of the same. */
	private Material wall(Storey s) {
		Map<Material, Integer> seen = new HashMap<>();
		Material most = Material.WHITE_CONCRETE;
		int best = 0;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				for (int d = 0; d < 4; d++)
					if (s.has(x, z) && s.wall(x, z, d, 1)) {
						Material m = block(x + InteriorPlan.DX[d], s.y, z + InteriorPlan.DZ[d]);
						int n = seen.merge(m, 1, Integer::sum);
						if (n > best) {
							best = n;
							most = m;
						}
					}
		return most;
	}

	private static boolean plansFloor(String use) {
		return switch (use) {
		case "cityworld:offices", "cityworld:cubicles", "cityworld:library", "cityworld:civic_offices", "cityworld:courtrooms",
				"cityworld:classrooms", "cityworld:storage" -> true;
		default -> false;
		};
	}

	/** This chunk's part of a storey, planned as a floor of the city's own buildings is. */
	private void floor(CityWorldGenerator generator, RealBlocks chunk, Storey s, String use, int ox, int base, int oz) {
		boolean[] solid = new boolean[256], block = new boolean[256], hall = new boolean[256], open = new boolean[4];
		int x1 = 16, x2 = -1, z1 = 16, z2 = -1, cells = 0;
		boolean kept = false;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				int px = x - ox, pz = z - oz, c = x * 16 + z;
				boolean mine = s.has(px, pz) && !s.taken[s.cell(px, pz)] && plan.at(px, s.y, pz) == InteriorPlan.AIR;
				solid[c] = !mine;
				block[c] = !mine && !s.has(px, pz) && plan.at(px, s.y, pz) != InteriorPlan.AIR && plan.at(px, s.y, pz) != InteriorPlan.DOOR;
				if (!s.has(px, pz))
					continue;
				x1 = Math.min(x1, x);
				x2 = Math.max(x2, x);
				z1 = Math.min(z1, z);
				z2 = Math.max(z2, z);
				if (mine) {
					cells++;
					hall[c] = s.keep[s.cell(px, pz)];
					kept |= hall[c];
				}
			}
		if (cells < 12)
			return;
		// where the storey goes on into the next chunk: a way across, two cells wide, in the middle of the widest of it
		for (int side = 0; side < 4; side++) {
			int from = -1, best = 0, mid = -1;
			for (int i = 0; i <= 16; i++) {
				int x = side < 2 ? i : side == 2 ? 0 : 15, z = side == 0 ? 0 : side == 1 ? 15 : i;
				boolean on = i < 16 && !solid[x * 16 + z] && s.has(x - ox + InteriorPlan.DX[side], z - oz + InteriorPlan.DZ[side])
						&& !s.taken[s.cell(x - ox + InteriorPlan.DX[side], z - oz + InteriorPlan.DZ[side])];
				if (on && from < 0)
					from = i;
				if (!on && from >= 0) {
					if (i - from > best) {
						best = i - from;
						mid = (from + i - 1) / 2;
					}
					from = -1;
				}
			}
			if (best == 0)
				continue;
			open[side] = true;
			for (int i = mid; i <= Math.min(mid + 1, 15); i++) {
				int c = side < 2 ? i * 16 + (side == 0 ? 0 : 15) : (side == 2 ? 0 : 15) * 16 + i;
				if (!solid[c]) {
					hall[c] = true;
					kept = true;
				}
			}
		}
		if (!kept)
			return;
		var set = generator.getSettings().interiors.offices();
		long here = RoomFiles.mix(key, chunk.getBlockX(0), s.y, chunk.getBlockZ(0));
		double up = top == 0 ? 0 : (double) s.number / top, chance = RoomFiles.unit(here);
		boolean first = !open[0] && !open[2], cubicles = use.equals("cityworld:cubicles")
				|| RoomFiles.unit(RoomFiles.mix(key, s.y)) < set.cubicles();
		int filing = use.equals("cityworld:library") ? 0 : (int) (set.filingCabinets() + chance);
		OfficePlan.Brief brief = new OfficePlan.Brief(cubicles, false,
				Math.min(0.9, set.privateShare() + (set.topPrivateShare() - set.privateShare()) * up), 4 + (int) Math.round(up),
				(int) (set.meetingRooms() + RoomFiles.unit(RoomFiles.mix(here, 1))), RoomFiles.unit(RoomFiles.mix(here, 2)) < set.teaCorners(),
				set.aisle(), first && s.number == 0, filing, first ? set.stalls() : 0, RoomFiles.mix(key, 0x77617368L));
		OfficePlan.Shape shape = new OfficePlan.Shape(open[2] ? 0 : x1, open[3] ? 15 : x2, open[0] ? 0 : z1, open[1] ? 15 : z2, open,
				solid, block, hall, new int[0], here, brief);
		CivicPlan.Use civic = switch (use) {
		case "cityworld:library" -> CivicPlan.Use.LIBRARY;
		case "cityworld:civic_offices" -> CivicPlan.Use.CITY_HALL;
		case "cityworld:courtrooms" -> CivicPlan.Use.COURT;
		case "cityworld:classrooms" -> CivicPlan.Use.SCHOOL;
		case "cityworld:storage" -> CivicPlan.Use.DEPOT;
		default -> null;
		};
		var city = generator.getSettings().interiors.civic();
		OfficePlan floor = civic == null ? OfficePlan.of(shape) : CivicPlan.of(shape, new CivicPlan.Civic(civic, first, first && s.number == 0,
				s.number == 0, s.number == top, city.largeRooms(), city.stackAisle(), city.reading(), false));
		if (floor == null)
			return;
		int y = base + s.y;
		Material wall = wall(s), door = Material.DARK_OAK_DOOR;
		for (int c = 0; c < 256; c++)
			if (floor.kind[c] == FloorGrid.WALL) {
				int x = c / 16, z = c % 16, over = base + s.ceiling(x - ox, z - oz);
				chunk.setBlocks(x, y, over, z, wall);
			}
		int mid = floor.items.isEmpty() ? -1 : floor.items.get(0).x() * 16 + floor.items.get(0).z();
		int height = mid < 0 ? 3 : s.ceiling(mid / 16 - ox, mid % 16 - oz) - s.y;
		for (FloorGrid.Room room : floor.rooms)
			chunk.setDoor(room.doorX, y, room.doorZ, door, room.doorSide >= 2 ? BlockFace.WEST_NORTH_WEST : BlockFace.NORTH_NORTH_WEST);
		for (FloorGrid.Room room : floor.rooms)
			if (room.use.equals("washroom"))
				FrostedGlass.frost(generator, chunk, room.x1 - 1, room.x2 + 1, y, room.z1 - 1, room.z2 + 1, height, key);
		OfficeFitter.furnish(generator, chunk, floor, y, height, key, door, set);
		if (civic == CivicPlan.Use.DEPOT)
			DepotFitter.furnish(generator, chunk, (CivicPlan) floor, y, height, DepotFitter.Goods.MIXED,
					generator.getSettings().interiors.warehouses());
		for (int[] at : WorkFloors.lights(floor))
			lamp(generator, chunk, at[0], base + s.ceiling(at[0] - ox, at[1] - oz), at[1], y, true);
	}

	private void lamps(CityWorldGenerator generator, RealBlocks chunk, int ox, int base, int oz) {
		for (Storey s : plan.storeys)
			if (!planned.containsKey(s) && !bare.contains(s))
				for (int[] l : plan.lamps(s, 5))
					if (in(l[0] + ox, l[2] + oz))
						lamp(generator, chunk, l[0] + ox, base + l[1], l[2] + oz, base + s.y, false);
	}

	/** A lamp under a ceiling: a pack's strip light over work, else a lantern, on a chain where it is high. */
	private static void lamp(CityWorldGenerator generator, RealBlocks chunk, int x, int ceiling, int z, int floor, boolean work) {
		if (chunk.isEmpty(x, ceiling, z) || !chunk.isEmpty(x, ceiling - 1, z) || !chunk.isEmpty(x, floor + 1, z))
			return;
		List<Material> strips = work ? MaterialTags.resolve(MaterialTags.LIGHT_STRIP) : List.of();
		if (!strips.isEmpty()) {
			chunk.setBlockState(x, ceiling - 1, z, MaterialTags.mounted(strips.get(0),
					net.minecraft.world.level.block.state.properties.AttachFace.CEILING, net.minecraft.core.Direction.EAST));
			return;
		}
		int at = Math.min(ceiling - 1, Math.max(floor + 3, ceiling - 4));
		for (int y = ceiling - 1; y > at; y--)
			chunk.setBlock(x, y, z, Material.IRON_CHAIN);
		chunk.setHangingLantern(x, at, z, Material.LANTERN);
	}
}
