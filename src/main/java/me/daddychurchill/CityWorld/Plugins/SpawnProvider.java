package me.daddychurchill.CityWorld.Plugins;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.AbstractEntityList;
import me.daddychurchill.CityWorld.Support.AnimalList;
import me.daddychurchill.CityWorld.Support.BeingList;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.SeaAnimalList;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import me.daddychurchill.CityWorld.compat.Block;
import me.daddychurchill.CityWorld.compat.EntityType;
import me.daddychurchill.CityWorld.compat.Location;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * Who lives here — the mobs and spawners CityWorld seeds into its cities, sewers, mines and fields.
 *
 * <p>Runs in the decoration pass, against the live {@code WorldGenLevel} that
 * {@code applyBiomeDecoration} hands over. Three notes on how that changed the port:
 *
 * <p><b>{@code generator.getWorld()} turned out not to be needed</b> — it was recorded as the port's
 * top risk, on the grounds that upstream reached for a whole {@code World} here. It doesn't need
 * one. Bukkit's {@code Location} carried its world, and so does {@code compat/Location}, so the
 * level comes from {@code blocks.getBlockLocation(…).getLevel()} — the same object upstream already
 * had in its hand when it called {@code getWorld()}.
 *
 * <p><b>Spawning is create-then-add, not {@code spawnEntity}.</b> Every modern
 * {@code EntityType.spawn} overload demands a concrete {@code ServerLevel} and would add the mob to
 * the live level, bypassing the region being generated. Vanilla's own worldgen never calls it;
 * {@code OceanMonumentPieces}, {@code SwampHutPiece} and {@code MineshaftPieces} all do
 * {@code create(level.getLevel(), reason)} → {@code snapTo} → {@code finalizeSpawn(region, …)} →
 * {@code region.addFreshEntityWithPassengers(…)}, and so does {@link #placeEntity}. Note the split:
 * {@code getLevel()} bridges to {@code ServerLevel} purely to <em>construct</em> the entity, while
 * everything that places it takes the accessor.
 *
 * <p><b>The biome fixup is gone.</b> Upstream nudged the column's biome to {@code FOREST} before
 * spawning a wolf and {@code JUNGLE} before an ocelot, so the mob would stand in a biome it belonged
 * to. There is no modern equivalent to reinstate: nothing on {@code LevelAccessor},
 * {@code ChunkAccess} or {@code LevelChunk} can write a biome, the section containers are read-only
 * ({@code PalettedContainerRO}), and biomes are settled at the {@code BIOMES} status five steps
 * before {@code FEATURES} — by decoration every consumer has already read them. This was the
 * "BiomeGrid problem" in PORTING.md, and the honest answer is that it belongs to the
 * {@code BiomeSource}, not here. Nothing depends on it: a directly-placed mob is not subject to
 * natural spawn rules, so it spawns regardless. A wolf in a city simply stands in whatever biome
 * the city is.
 */
public class SpawnProvider extends Provider {

    private final static String tagEntities_Goodies = "Entities_For_Goodies";
    /**
     * The spawn reason CityWorld's villagers carry: they are the inhabitants of structures, which is what vanilla
     * calls a village's villagers. It was {@code CHUNK_GENERATION}, and Minecraft Comes Alive converts only
     * {@code natural} and {@code structure} villagers by default, so ours stayed vanilla beside its people (measured
     * with MCA 8.1.11 on 26.2: 3 vanilla villagers and no MCA ones; with this, all MCA). The one thing vanilla does
     * differently for {@code STRUCTURE} is let the villager claim a nearby workstation at once.
     */
    private static final MobSpawnType RESIDENT = MobSpawnType.STRUCTURE;

    private final AbstractEntityList itemsEntities_Goodies = new BeingList(tagEntities_Goodies, EntityType.VILLAGER,
            EntityType.VILLAGER, EntityType.VILLAGER, EntityType.VILLAGER, EntityType.VILLAGER, EntityType.VILLAGER,
            // (the tenth was a witch: one resident in ten, and nothing "Baddies: never" could do about her. She is
            // a baddie, where she already stood twice. Owner, 2026-11-28.)
            EntityType.VILLAGER, EntityType.VILLAGER, EntityType.VILLAGER, EntityType.VILLAGER);

    private final static String tagEntities_Baddies = "Entities_For_Baddies";
    private final AbstractEntityList itemsEntities_Baddies = new BeingList(tagEntities_Baddies, EntityType.CREEPER,
            EntityType.CREEPER, EntityType.CREEPER, EntityType.CREEPER, EntityType.SKELETON, EntityType.SKELETON,
            EntityType.SKELETON, EntityType.SKELETON, EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.ZOMBIE,
            EntityType.ZOMBIE, EntityType.ZOMBIE_HORSE, EntityType.ZOMBIE_VILLAGER, EntityType.SPIDER,
            EntityType.SPIDER, EntityType.SPIDER, EntityType.WITCH, EntityType.WITCH, EntityType.ZOMBIFIED_PIGLIN,
            EntityType.ENDERMAN, EntityType.PHANTOM, EntityType.BLAZE);

    private final static String tagEntities_Animals = "Entities_For_Animals";
    private final AbstractEntityList itemsEntities_Animals = new AnimalList(tagEntities_Animals, EntityType.HORSE,
            EntityType.HORSE, EntityType.DONKEY, EntityType.LLAMA, EntityType.COW, EntityType.COW, EntityType.SHEEP,
            EntityType.SHEEP, EntityType.PIG, EntityType.PIG, EntityType.PARROT, EntityType.PARROT, EntityType.CHICKEN,
            EntityType.CHICKEN, EntityType.CHICKEN, EntityType.CHICKEN, EntityType.CHICKEN, EntityType.CHICKEN,
            EntityType.RABBIT, EntityType.RABBIT, EntityType.RABBIT, EntityType.RABBIT, EntityType.WOLF,
            EntityType.OCELOT, EntityType.CAT, EntityType.FOX);

    private final static String tagEntities_SeaAnimals = "Entities_For_SeaAnimals";
    private final AbstractEntityList itemsEntities_SeaAnimals = new SeaAnimalList(tagEntities_SeaAnimals,
            EntityType.TROPICAL_FISH, EntityType.TROPICAL_FISH, EntityType.TROPICAL_FISH, EntityType.TROPICAL_FISH,
            EntityType.TROPICAL_FISH, EntityType.PUFFERFISH, EntityType.PUFFERFISH, EntityType.PUFFERFISH,
            EntityType.SALMON, EntityType.SALMON, EntityType.SALMON, EntityType.DOLPHIN, EntityType.DOLPHIN,
//			EntityType.GUARDIAN,
//			EntityType.ELDER_GUARDIAN,
            EntityType.SQUID, EntityType.SQUID, EntityType.COD, EntityType.COD, EntityType.COD);

    private final static String tagEntities_Vagrants = "Entities_For_Vagrants";
    private final AbstractEntityList itemsEntities_Vagrants = new BeingList(tagEntities_Vagrants, EntityType.CHICKEN,
            EntityType.CHICKEN, EntityType.RABBIT, EntityType.RABBIT, EntityType.WOLF, EntityType.WOLF, EntityType.FOX,
            EntityType.OCELOT, EntityType.CAT, EntityType.HORSE, EntityType.DONKEY, EntityType.LLAMA,
            EntityType.VILLAGER, EntityType.VILLAGER, EntityType.PARROT,
//			EntityType.POLAR_BEAR,
            EntityType.SPIDER, EntityType.CREEPER);

    private final static String tagEntities_Sewers = "Entities_For_Sewers";
    public final AbstractEntityList itemsEntities_Sewers = new BeingList(tagEntities_Sewers, EntityType.ZOMBIE,
            EntityType.ZOMBIE, EntityType.CREEPER, EntityType.SPIDER, EntityType.BAT, EntityType.BAT, EntityType.BAT,
            EntityType.BAT);

    private final static String tagEntities_Mine = "Entities_For_Mine";
    public final AbstractEntityList itemsEntities_Mine = new BeingList(tagEntities_Mine, EntityType.ZOMBIE,
            EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SKELETON, EntityType.CREEPER, EntityType.CREEPER,
            EntityType.CAVE_SPIDER, EntityType.CAVE_SPIDER, EntityType.BAT, EntityType.BAT, EntityType.BAT,
            EntityType.BAT, EntityType.ENDERMITE, EntityType.CAT);

    private final static String tagEntities_Bunker = "Entities_For_Bunker";
    public final AbstractEntityList itemsEntities_Bunker = new BeingList(tagEntities_Bunker,
            EntityType.ZOMBIFIED_PIGLIN, EntityType.ENDERMAN, EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.BAT,
            EntityType.BAT, EntityType.BLAZE);

    private final static String tagEntities_WaterPit = "Entities_For_WaterPit";
    public final AbstractEntityList itemsEntities_WaterPit = new BeingList(tagEntities_WaterPit, EntityType.SQUID,
            EntityType.SQUID, EntityType.SQUID, EntityType.SQUID, EntityType.SQUID, EntityType.SQUID, EntityType.SQUID,
            EntityType.SQUID, EntityType.GUARDIAN);

    private final static String tagEntities_LavaPit = "Entities_For_LavaPit";
    public final AbstractEntityList itemsEntities_LavaPit = new BeingList(tagEntities_LavaPit, EntityType.BLAZE,
            EntityType.WITHER, EntityType.MAGMA_CUBE, EntityType.SHULKER);

    public SpawnProvider(CityWorldGenerator generator) {
        // Apply any per-world mob-bag overrides from the datapack settings (P7). Each is a no-op when
        // its list is empty, so an unconfigured world keeps every compiled bag above.
        me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
        boolean append = settings.mobsAppend;
        itemsEntities_Goodies.applyOverride(settings.mobGoodies, append);
        itemsEntities_Baddies.applyOverride(settings.mobBaddies, append);
        itemsEntities_Animals.applyOverride(settings.mobAnimals, append);
        itemsEntities_SeaAnimals.applyOverride(settings.mobSeaAnimals, append);
        itemsEntities_Vagrants.applyOverride(settings.mobVagrants, append);
        itemsEntities_Sewers.applyOverride(settings.mobSewers, append);
        itemsEntities_Mine.applyOverride(settings.mobMine, append);
        itemsEntities_Bunker.applyOverride(settings.mobBunker, append);
        itemsEntities_WaterPit.applyOverride(settings.mobWaterPit, append);
        itemsEntities_LavaPit.applyOverride(settings.mobLavaPit, append);
    }

    // https://en.wikipedia.org/wiki/List_of_English_terms_of_venery,_by_animal
    public final void spawnAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z) {
        spawnAnimals(generator, blocks, odds, x, y, z, itemsEntities_Animals.getRandomEntity(odds));
    }

    public final void spawnAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity) {
        spawnAnimals(generator, blocks, odds, x, y, z, entity, false);
    }

    /** As above, but {@code ignoreFlood} skips the "above the water table" check — needed for a dry
     *  <em>sunken</em> enclosure whose floor sits below sea level (a normal spawn would reject it as
     *  flooded and place nothing). */
    public final void spawnAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean ignoreFlood) {
        if (!generator.decaysBuildings()) {
            int herdSize = itemsEntities_Animals.getHerdSize(odds, entity);
            if (herdSize > 0)
                spawnAnimal(generator, blocks, odds, x, y, z, entity, ignoreFlood);
            if (herdSize > 1)
                spawnAnimal(generator, blocks, odds, x + 1, y, z, entity, ignoreFlood);
            if (herdSize > 2)
                spawnAnimal(generator, blocks, odds, x, y, z + 1, entity, ignoreFlood);
            if (herdSize > 3)
                spawnAnimal(generator, blocks, odds, x + 1, y, z + 1, entity, ignoreFlood);
            if (herdSize > 4)
                spawnAnimal(generator, blocks, odds, x - 1, y, z, entity, ignoreFlood);
            if (herdSize > 5)
                spawnAnimal(generator, blocks, odds, x, y, z - 1, entity, ignoreFlood);
        }
    }

    /** How a zoo resident is spawned (see {@link #spawnZooAnimals}); null for everything else. */
    private record ZooSpawn(boolean finalizeSpawn, float babyChance) {
    }

    /**
     * A zoo pen's residents: {@code count} of {@code entity} around (x, z), a {@code babyChance} of each being a
     * baby, and {@code finalizeSpawn} false to skip the mob's spawn setup (a modded mob whose setup reads the world
     * is not safe on a worldgen thread). Like every animal, none in a decayed world, and each one subject to the
     * world's {@code spawnAnimals} odds.
     */
    public final void spawnZooAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z, EntityType entity, int count, float babyChance, boolean finalizeSpawn, boolean ignoreFlood) {
        if (generator.decaysBuildings() || entity == null)
            return;
        ZooSpawn zoo = new ZooSpawn(finalizeSpawn, babyChance);
        int[][] around = { { 0, 0 }, { 1, 0 }, { 0, 1 }, { 1, 1 }, { -1, 0 }, { 0, -1 }, { -1, -1 }, { 1, -1 },
                { -1, 1 }, { 2, 0 }, { 0, 2 }, { -2, 0 } };
        for (int i = 0; i < count; i++) {
            int[] d = around[i % around.length];
            int ax = x + d[0], az = z + d[1];
            if (odds.playOdds(generator.getSettings().spawnAnimals) && blocks.insideXYZ(ax, y, az))
                spawnEntity(generator, blocks, odds, ax, y, az, entity, ignoreFlood, true, null, zoo);
        }
    }

    private void spawnAnimal(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean ignoreFlood) {
        if (odds.playOdds(generator.getSettings().spawnAnimals) && blocks.insideXYZ(x, y, z))
            spawnEntity(generator, blocks, odds, x, y, z, entity, ignoreFlood, true);
    }

    public final void spawnSeaAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z) {
        spawnSeaAnimals(generator, blocks, odds, x, y, z, itemsEntities_SeaAnimals.getRandomEntity(odds));
    }

    private void spawnSeaAnimals(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity) {
        if (!generator.decaysBuildings()) {
            int herdSize = itemsEntities_SeaAnimals.getHerdSize(odds, entity);
            if (herdSize > 0)
                spawnSeaAnimal(generator, blocks, odds, x, y, z, entity);
            if (herdSize > 1)
                spawnSeaAnimal(generator, blocks, odds, x + 1, y, z, entity);
            if (herdSize > 2)
                spawnSeaAnimal(generator, blocks, odds, x, y, z + 1, entity);
            if (herdSize > 3)
                spawnSeaAnimal(generator, blocks, odds, x + 1, y, z + 1, entity);
            if (herdSize > 4)
                spawnSeaAnimal(generator, blocks, odds, x - 1, y, z, entity);
            if (herdSize > 5)
                spawnSeaAnimal(generator, blocks, odds, x, y, z - 1, entity);
        }
    }

    private void spawnSeaAnimal(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity) {
        if (odds.playOdds(generator.getSettings().spawnAnimals) && blocks.insideXYZ(x, y, z)) {
            if (blocks.isWater(x, y - 1, z) && blocks.isWater(x, y, z)) {
                spawnEntity(generator, blocks, odds, x, y, z, entity, true, false);
            }
        }
    }

    /** Spawn a specific ambient critter at (x,y,z) for the lush-cave pass — axolotls/tropical fish in the
     *  pools ({@code inWater} = true, ignore the flood check), frogs on the bank (land, needs headroom).
     *  Rolls {@code spawnAnimals} like other ambient life. */
    public final void spawnCritter(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean inWater) {
        if (odds.playOdds(generator.getSettings().spawnAnimals))
            spawnEntity(generator, blocks, odds, x, y, z, entity, inWater, !inWater);
    }

    /** Set while placing an aquarium's fish, so {@link #placeEntity} marks them never to despawn. */
    private static final ThreadLocal<Boolean> KEEP = ThreadLocal.withInitial(() -> false);

    /**
     * A tropical fish in an aquarium's water at (x, y, z): always placed (a shop's tank is stocked, it does not
     * roll the animal chance), with its pattern from the normal spawn, and marked as if released from a bucket,
     * which is vanilla's way of keeping a fish for good — a pet shop's fish must not despawn when you walk off.
     */
    public final void spawnAquariumFish(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z) {
        KEEP.set(true);
        try {
            spawnEntity(generator, blocks, odds, x, y, z, EntityType.TROPICAL_FISH, true, false);
        } finally {
            KEEP.set(false);
        }
    }

    /**
     * A workplace's one resident (a factory floor, a storage yard, a subway hall, a mall unit): tried at all with
     * the chance {@code spawns.residents.places}, by where it stands (no roll taken from the lot's dice), and then
     * as any being.
     */
    public final void spawnBeing(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z) {
        EntityType goody = itemsEntities_Goodies.getRandomEntity(odds), baddy = itemsEntities_Baddies.getRandomEntity(odds);
        double places = generator.getSettings().residents.places();
        if (places < 1.0) {
            long h = generator.getWorldSeed() ^ 0x706C61636573L ^ (blocks.getBlockX(x) * 0xC2B2AE3D27D4EB4FL)
                    ^ (y * 0x9E3779B97F4A7C15L) ^ (blocks.getBlockZ(z) * 0x165667B19E3779F9L);
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            if ((h >>> 11) * 0x1.0p-53 >= places)
                return;
        }
        spawnBeing(generator, blocks, odds, x, y, z, goody, baddy);
    }

    /**
     * A street's residents: {@code tries} of them (settings {@code spawns.residents.streets}; the part after the
     * point is the chance of one more), each at a place of its own between {@code from} and {@code to} across the
     * chunk both ways, each rolling {@code spawnBeings}. (It was one or two tries a chunk, side by side.)
     */
    public final void spawnBeings(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int from, int to, int y,
            double tries) {
        int count = (int) Math.floor(tries);
        if (odds.playOdds(tries - count))
            count++;
        for (int i = 0; i < count; i++) {
            int x = odds.calcRandomRange(from, to), z = odds.calcRandomRange(from, to);
            spawnBeing(generator, blocks, odds, x, y, z, itemsEntities_Goodies.getRandomEntity(odds),
                    itemsEntities_Baddies.getRandomEntity(odds));
        }
    }

    /**
     * Someone on a floor of a building, at exactly this cell (the caller has found it clear, on a floor, inside the
     * walls): rolls {@code spawnBeings}, and is a baddie as often as any being is.
     */
    public final void spawnResident(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z) {
        if (!odds.playOdds(generator.getSettings().spawnBeings))
            return;
        boolean bad = generator.decaysBuildings() || odds.playOdds(generator.getSettings().spawnBaddies);
        spawnEntity(generator, blocks, odds, x, y, z,
                bad ? itemsEntities_Baddies.getRandomEntity(odds) : itemsEntities_Goodies.getRandomEntity(odds), false, false);
    }

    public final void spawnBeing(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType goody, EntityType baddy) {
        if (odds.playOdds(generator.getSettings().spawnBeings))
            spawnGoodOrBad(generator, blocks, odds, x, y, z, goody, baddy);
    }

    /**
     * A rural household: 1-4 residents sharing a surname, a mix of grown-ups and kids (gender isn't
     * modelled — everyone's welcome here). Rolls {@code spawnBeings} like a lone resident would; when it
     * fires, a whole family moves into the house rather than a single villager.
     */
    public final void spawnFamily(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z) {
        // Only some rural houses are actually occupied — a family is 1-4 villagers, so without this extra
        // gate (on top of the world's spawnBeings odds) the streets swarm. ~1/3 of would-be homes here.
        if (!odds.playOdds(generator.getSettings().spawnBeings) || !odds.playOdds(Odds.oddsSomewhatLikely))
            return;
        String surname = generator.getSettings().nameVillagers
                ? generator.odonymProvider.generateSurname(generator, odds)
                : null;
        int count = 1 + odds.getRandomInt(4); // 1..4 in the household
        int adults = Math.min(count, 1 + odds.getRandomInt(2)); // 1 or 2 grown-ups, the rest kids
        for (int i = 0; i < count; i++)
            spawnHouseholdMember(generator, blocks, odds, blocks.clampXZ(x + (i % 3) - 1), y,
                    blocks.clampXZ(z + i / 3), surname, i >= adults);
    }

    private void spawnHouseholdMember(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z, String surname, boolean child) {
        if (!blocks.isEmpty(x, y, z) || blocks.isEmpty(x, y - 1, z))
            return; // want a clear spot standing on a solid floor
        Location at = blocks.getBlockLocation(x, y, z);
        LevelAccessor level = at.getLevel();
        if (!(level instanceof ServerLevelAccessor server))
            return;
        Entity being = EntityType.VILLAGER.getType().create(server.getLevel());
        if (!(being instanceof Villager villager))
            return;
        villager.moveTo(at.getBlockX() + 0.5, at.getBlockY(), at.getBlockZ() + 0.5, 0.0F, 0.0F);
        finalizeGenerated(villager, server, RESIDENT); // 1.20.1: and the entity tag
        villager.setBaby(child);
        if (surname != null) {
            villager.setCustomName(Component.literal(generator.odonymProvider.fullName(generator,
                    generator.odonymProvider.generateGivenName(generator, odds), surname)));
            if (generator.getSettings().showVillagersNames)
                villager.setCustomNameVisible(true);
        }
        server.addFreshEntityWithPassengers(villager);
    }

    public final void spawnVagrants(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z) {
        EntityType goodies = itemsEntities_Vagrants.getRandomEntity(odds);
        EntityType baddies = itemsEntities_Baddies.getRandomEntity(odds);
        int count = odds.getRandomInt(1, 3); // shimmy
        for (int i = 0; i < count; i++)
            spawnVagrant(generator, blocks, odds, blocks.clampXZ(x + i), y, blocks.clampXZ(z + i), goodies, baddies);
    }

    public final void spawnVagrant(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType goody, EntityType baddy) {
        if (odds.playOdds(generator.getSettings().spawnVagrants))
            spawnGoodOrBad(generator, blocks, odds, x, y, z, goody, baddy);
    }

    /** A hospital doctor — a cleric villager named "Dr. &lt;surname&gt;". Rolls {@code spawnBeings}. */
    public final void spawnMedic(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z) {
        if (!blocks.isEmpty(x, y, z) || blocks.isEmpty(x, y - 1, z)
                || !odds.playOdds(generator.getSettings().spawnBeings))
            return;
        Location at = blocks.getBlockLocation(x, y, z);
        if (!(at.getLevel() instanceof ServerLevelAccessor server))
            return;
        Entity being = EntityType.VILLAGER.getType().create(server.getLevel());
        if (!(being instanceof Villager villager))
            return;
        villager.moveTo(at.getBlockX() + 0.5, at.getBlockY(), at.getBlockZ() + 0.5, 0.0F, 0.0F);
        finalizeGenerated(villager, server, RESIDENT); // 1.20.1: and the entity tag
        employ(server.getLevel(), villager, new ResourceLocation("cleric"));
        if (generator.getSettings().nameVillagers) {
            villager.setCustomName(Component.literal(generator.odonymProvider.doctorName(generator,
                    generator.odonymProvider.generateSurname(generator, odds))));
            if (generator.getSettings().showVillagersNames)
                villager.setCustomNameVisible(true);
        }
        server.addFreshEntityWithPassengers(villager);
    }

    private void spawnGoodOrBad(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType goody, EntityType baddy) {
        // Something to stand on. (This asked for the spot ITSELF to be solid too, and spawnEntity then asks for
        // that same spot to be empty: on a roadway, a floor or a yard the spot is air, so nearly every being was
        // refused before its odds were looked at. The original plugin reads the same. Measured 2026-11-28 on 961
        // chunks of a Modern city: 48 villagers at "Beings: Always" with the old test, 273 with this one.)
        if (!blocks.isEmpty(x, y - 1, z))
            if (generator.decaysBuildings() || odds.playOdds(generator.getSettings().spawnBaddies))
                spawnEntity(generator, blocks, odds, x, y, z, baddy, false, true);
            else
                spawnEntity(generator, blocks, odds, x, y, z, goody, false, true);
    }

    /**
     * Put an <b>employed</b> villager here — a shopkeeper / farmer / fisher of the given vanilla
     * profession, standing at the workstation just placed (see {@code ShopFitter}, {@code FarmLot},
     * {@code FishPondLot}). It is given the profession outright and a role-themed name, so a villager
     * doesn't have to wander in and claim the job block for the trade to read. No worker if villagers
     * are switched off ({@code spawnBeings} is 0).
     */
    public final void spawnWorker(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            ResourceLocation profession) {
        if (profession == null || !odds.playOdds(generator.getSettings().spawnBeings))
            return;
        spawnEntity(generator, blocks, odds, x, y, z, EntityType.VILLAGER, false, true, profession);
    }

    /**
     * A worker the building is nothing without — a Pokémon Center's nurse: spawned whenever beings are on at all
     * ({@code spawnBeings} above zero), never rolled. {@link #spawnWorker} rolls those odds for the ordinary staff.
     */
    public final void spawnKeyWorker(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            ResourceLocation profession) {
        if (profession == null || generator.getSettings().spawnBeings <= 0)
            return;
        spawnEntity(generator, blocks, odds, x, y, z, EntityType.VILLAGER, false, true, profession);
    }

    /**
     * Put one there, if there is room and it is above the water.
     *
     * <p>The {@code insideXYZ} guard is not the politeness it was under Bukkit — it is what keeps
     * the server up. {@code WorldGenRegion.addFreshEntity} does <em>not</em> consult
     * {@code ensureCanWrite} the way {@code setBlock} does; it resolves the target chunk directly,
     * and a chunk outside the region's cache throws {@code ReportedException} rather than declining.
     * Since the shimmy below moves {@code x}/{@code z} around, both it and the guard clamp to this
     * chunk.
     */
    private void spawnEntity(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean ignoreFlood, boolean ensureSpace) {
        spawnEntity(generator, blocks, odds, x, y, z, entity, ignoreFlood, ensureSpace, null);
    }

    /** As above, but if {@code workerProfession} is set the villager is employed into that trade. */
    private void spawnEntity(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean ignoreFlood, boolean ensureSpace, ResourceLocation workerProfession) {
        spawnEntity(generator, blocks, odds, x, y, z, entity, ignoreFlood, ensureSpace, workerProfession, null);
    }

    private void spawnEntity(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean ignoreFlood, boolean ensureSpace, ResourceLocation workerProfession, ZooSpawn zoo) {
        if (!blocks.insideXYZ(x, y, z) || entity == null)
            return;
        // an abandoned district (decay.zones): nobody home, whoever they would have been (a resident, a shopkeeper,
        // a worker, something hostile). Its animals stay. Asked here, where every one of them comes through.
        if (CityWorldGenerator.drawingZone() == CityWorldGenerator.Zone.ABANDONED) {
            var category = entity.getType().getCategory();
            if (category == net.minecraft.world.entity.MobCategory.MISC
                    || category == net.minecraft.world.entity.MobCategory.MONSTER)
                return;
        }

        // make sure we have room
        if (ensureSpace) {
            boolean foundSpot = false;
            int countDown = 10;
            while (countDown > 0) {
                int emptyY = blocks.findFirstEmptyAbove(x, y, z, y + 3);
                if (blocks.isEmpty(x, y, z) && blocks.isEmpty(x, y + 1, z)) {
                    y = emptyY;
                    foundSpot = true;
                    break;
                } else
                    countDown--;

                // shimmy
                x = blocks.clampXZ(x + odds.calcRandomRange(-2, 2));
                z = blocks.clampXZ(z + odds.calcRandomRange(-2, 2));
            }
            if (!foundSpot)
                return;
        }
        Location at = blocks.getBlockLocation(x, y, z);

        // ignore flood level or make sure that we are above it
        if (ignoreFlood || y > generator.shapeProvider.findFloodY(generator, at.getBlockX(), at.getBlockZ())) {

            // make sure there is a clear space
            if (ensureSpace)
                blocks.clearBlocks(x, y, y + 2, z);

            placeEntity(generator, odds, at, entity, workerProfession, zoo);
        }
    }

    /**
     * The group data a zombie (any kind: villager, husk, drowned, piglin) is finalised with here: the baby roll
     * vanilla makes itself, but never a chicken jockey. With no group data, {@code Zombie.finalizeSpawn} makes a
     * baby one time in twenty and then, one baby in twenty, builds a chicken and finalises it as
     * {@code JOCKEY} — a second {@code FinalizeSpawnEvent} from inside ours. A mod that skips worldgen spawns
     * by their reason ({@code STRUCTURE}, {@code CHUNK_GENERATION}) cannot tell that one came from a generating
     * chunk, and SporeWithin then read the height of the REAL level from the worldgen worker:
     * {@code Level.getChunk} joins the server thread, which was waiting for this chunk, and the server hung
     * (issue #8, under Chunky). Vanilla turns jockeys off the same way for its strider's rider.
     */
    private static SpawnGroupData noJockey(Mob mob, ServerLevelAccessor server) {
        return mob instanceof Zombie ? new Zombie.ZombieGroupData(Zombie.getSpawnAsBabyOdds(server.getRandom()), false)
                : null;
    }

    /**
     * Held while a villager or zombie villager is finalised. Its {@code finalizeSpawn} asks
     * {@code VillagerType.byBiome}, and Lithostitched caches that answer in a plain HashMap: two generating threads
     * at once (C2ME, or vanilla's own workers) threw ConcurrentModificationException, the chunk failed to load,
     * and a new world never got past "Preparing spawn area: 16%" (owner's 26.2 Fabric pack, 2026-12-15).
     */
    private static final Object VILLAGER_TYPES = new Object();

    /** Finalises a mob CityWorld places while generating: through the loader's event, never a jockey's parent. */
    public static void finalizeGenerated(Mob mob, ServerLevelAccessor server, MobSpawnType reason) {
        if (mob.getType() == net.minecraft.world.entity.EntityType.VILLAGER
                || mob.getType() == net.minecraft.world.entity.EntityType.ZOMBIE_VILLAGER) {
            synchronized (VILLAGER_TYPES) {
                mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), reason,
                        noJockey(mob, server), null); // 1.20.1: and the entity tag
            }
            return;
        }
        mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), reason,
                noJockey(mob, server), null); // 1.20.1: and the entity tag
    }

    /** The three-step vanilla worldgen spawn — see this class's notes. */
    private void placeEntity(CityWorldGenerator generator, Odds odds, Location at, EntityType entity,
            ResourceLocation workerProfession, ZooSpawn zoo) {
        LevelAccessor level = at.getLevel();
        if (!(level instanceof ServerLevelAccessor server))
            return;

        // villagers (and their zombies) are residents of what we build; everything else just generated here
        MobSpawnType reason = entity == EntityType.VILLAGER || entity == EntityType.ZOMBIE_VILLAGER ? RESIDENT
                : MobSpawnType.CHUNK_GENERATION;
        if (readsTheWorldsRandom(entity.getType()) || NOT_HERE.contains(entity.getType())) {
            placeByData(server, odds, at, entity, zoo);
            return;
        }
        Entity being;
        try {
            being = entity.getType().create(server.getLevel());
        } catch (RuntimeException e) {
            // another mod's mob that does what the bee does, without the bee's tag: a zoo takes any animal by its id
            if (NOT_HERE.add(entity.getType()))
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info("CityWorld: {} cannot be made while a chunk is generated ({}); it is placed as data instead",
                        entity.getType(), String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
            placeByData(server, odds, at, entity, zoo);
            return;
        }
        if (being == null)
            return;

        // Bukkit spawned at the location's corner; vanilla centres on the block, which is what keeps
        // a mob out of the wall it was placed against.
        being.moveTo(at.getBlockX() + 0.5, at.getBlockY(), at.getBlockZ() + 0.5, 0.0F, 0.0F);

        // Gives the mob its equipment, variant and group data — what "being spawned" means beyond
        // existing at a position. Takes the accessor, not the level.
        //
        // Via ForgeEventFactory rather than Mob.finalizeSpawn directly: the loader marks the latter
        // @ApiStatus.OverrideOnly, and going through here fires FinalizeSpawnEvent so other mods get
        // their say on our mobs. It must follow snapTo, since the event reports the mob's position.
        // A cancelled spawn needs no handling on our side — Forge marks the mob and
        // WorldGenRegion.addFreshEntity drops it.
        if (being instanceof Mob mob && (zoo == null || zoo.finalizeSpawn()))
            finalizeGenerated(mob, server, reason);
        // a zoo's young, after the spawn setup (which may roll its own baby); and a zoo animal stays put
        if (zoo != null) {
            if (being instanceof net.minecraft.world.entity.AgeableMob young && zoo.babyChance() > 0
                    && odds.getRandomDouble() < zoo.babyChance())
                young.setBaby(true);
            if (being instanceof Mob kept)
                kept.setPersistenceRequired();
        }

        being.setDeltaMovement(odds.getRandomVelocity());
        if (KEEP.get() && being instanceof net.minecraft.world.entity.animal.Bucketable kept)
            kept.setFromBucket(true);

        // employ a worker villager into its trade, and give it a role-themed name
        boolean employed = false;
        if (workerProfession != null && being instanceof Villager villager) {
            employed = employ(server.getLevel(), villager, workerProfession);
            if (employed && generator.getSettings().nameVillagers) {
                being.setCustomName(Component.literal(
                        generator.odonymProvider.generateWorkerName(generator, odds, workerProfession.getPath())));
                if (generator.getSettings().showVillagersNames)
                    being.setCustomNameVisible(true);
            }
        }

        if (!employed && generator.getSettings().nameVillagers && entity == EntityType.VILLAGER) {
            String beingName = generator.odonymProvider.generateVillagerName(generator, odds);
            being.setCustomName(Component.literal(beingName));
            if (generator.getSettings().showVillagersNames)
                being.setCustomNameVisible(true);
        }

        server.addFreshEntityWithPassengers(being);
    }

    /**
     * Whether building one of these rolls the LIVE level's random source: on Minecraft 1.20.1 and 1.21.1 a bee's
     * constructor does, twice (its "go to the hive" and "go to a known flower" goals); from 1.21.11 on no mob of the
     * game does (the self-test makes one of each and looks: {@code spawn.reads_world_random}). That source belongs to the server thread and we are on
     * a generating one. C2ME refuses such a read, so the chunk was lost, and a full save then waited for it for ever:
     * a square hole in the city where a flower forest biodome or a zoo's bees should be (measured 2027-01-01 with
     * C2ME 0.4.0-alpha.0.124, 8.1.0 against this; the picture of issue #20 is such a place). Without C2ME the two
     * threads can meet in it, which the game answers by stopping ("Accessing LegacyRandomSource from multiple
     * threads"). The tag is the game's own; another mod's bee is covered when its mod put it there.
     */
    public static boolean readsTheWorldsRandom(net.minecraft.world.entity.EntityType<?> type) {
        return type.builtInRegistryHolder().is(net.minecraft.tags.EntityTypeTags.BEEHIVE_INHABITORS);
    }

    /** The kinds of mob that refused to be made on a generating thread: named in the log once, and not asked again. */
    private static final java.util.Set<net.minecraft.world.entity.EntityType<?>> NOT_HERE =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Writes the mob into the chunk as data, as the vehicles are (see {@code worldgen/Spawns}): the game builds it on
     * the server thread when the chunk is ready. It takes the same rolls from {@code odds} as {@link #placeEntity}, so
     * what is drawn after it in the chunk does not change.
     */
    private void placeByData(ServerLevelAccessor server, Odds odds, Location at, EntityType entity, ZooSpawn zoo) {
        CompoundTag data = new CompoundTag();
        if (zoo != null) {
            if (zoo.babyChance() > 0 && odds.getRandomDouble() < zoo.babyChance())
                data.putInt("Age", net.minecraft.world.entity.AgeableMob.BABY_START_AGE);
            data.putBoolean("PersistenceRequired", true);
        }
        var velocity = odds.getRandomVelocity();
        var chunk = server.getChunk(at.getBlockX() >> 4, at.getBlockZ() >> 4);
        if (!(chunk instanceof ProtoChunk proto) || chunk instanceof ImposterProtoChunk)
            return; // (a chunk that is finished already drops what is written to it)
        data.putString("id", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        data.put("Pos", doubles(at.getBlockX() + 0.5,
                at.getBlockY() + me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(server), at.getBlockZ() + 0.5));
        data.put("Motion", doubles(velocity.x, velocity.y, velocity.z));
        proto.addEntity(data);
    }

    private static ListTag doubles(double... values) {
        ListTag list = new ListTag();
        for (double value : values)
            list.add(DoubleTag.valueOf(value));
        return list;
    }

    /**
     * Give a villager a profession outright (the shopkeeper's trade), keep it an adult, and rebuild its
     * brain so the AI matches. Wrapped defensively — a villager that fails to take the job simply spawns
     * as an ordinary resident rather than taking the chunk down. Returns whether it took.
     */
    private boolean employ(ServerLevel level, Villager villager, ResourceLocation profession) {
        try {
            villager.setBaby(false);
            VillagerProfession found = BuiltInRegistries.VILLAGER_PROFESSION.get(profession);
            if (found == null)
                return false;
            villager.setVillagerData(villager.getVillagerData().setProfession(found));
            villager.setVillagerXp(1);
            villager.refreshBrain(level);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public final void setSpawnOrSpawner(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y,
            int z, boolean doSpawner, AbstractEntityList entities) {
        EntityType entity = entities.getRandomEntity(odds);
        if (doSpawner)
            setSpawner(generator, blocks, odds, x, y, z, entity);
        else
            spawnEntity(generator, blocks, odds, x, y, z, entity, false, true);
    }

    public final void setSpawner(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            AbstractEntityList list) {
        setSpawner(generator, blocks, odds, x, y, z, list.getRandomEntity(odds));
    }

    /**
     * A spawner, wound up for one kind of mob.
     *
     * <p>Upstream wrote the block, called {@code getState().update(true)} "for good measure", then
     * re-read the block to check the write had landed. Both belong to Bukkit's copy-on-read block
     * states — the block entity here is the live one, so there is nothing to push back and nothing
     * to re-check.
     *
     * <p>No {@code setLevel} dance either, unlike {@code SupportBlocks.setSignText}:
     * {@code SpawnerBlockEntity.setEntityId} passes its (possibly null) level straight through to
     * {@code BaseSpawner}, which declares it {@code @Nullable}, and the {@code setChanged()} that
     * follows guards on it. This is exactly what {@code MineshaftPieces} does to place its cave
     * spider spawners during generation.
     */
    public void setSpawner(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity) {
        setSpawner(generator, blocks, odds, x, y, z, entity, false);
    }

    /**
     * As above, but {@code force} bypasses the {@code spawnBaddies} roll. Use it where a spawner is the
     * whole point of a deliberately-placed feature (e.g. a cave-spider nest strung across a mine
     * corridor) rather than a random baddie sprinkled through the world.
     */
    public void setSpawner(CityWorldGenerator generator, SupportBlocks blocks, Odds odds, int x, int y, int z,
            EntityType entity, boolean force) {
        if (entity == null || (!force && !odds.playOdds(generator.getSettings().spawnBaddies)))
            return;

        Block block = blocks.getActualBlock(x, y, z);
        block.setType(Material.SPAWNER);
        if (block.getState() instanceof SpawnerBlockEntity spawner)
            spawner.setEntityId(entity.getType(), RandomSource.create(odds.getRandomLong()));
    }
}
