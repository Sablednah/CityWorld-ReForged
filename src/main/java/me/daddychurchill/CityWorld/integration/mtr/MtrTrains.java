package me.daddychurchill.CityWorld.integration.mtr;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * The trains of a line given to Minecraft Transit Railway ({@link MtrTrack}): for each track a siding on the line's own
 * track a little past one station's platform ({@link MtrLayout#siding}), a depot round it, a route each way through the
 * track's platforms, and a train in the siding. A track runs to a timetable (MTR sends its train out by itself, to and
 * fro between the platforms) or keeps its train for a driver (it waits in the siding until a player with a driver's
 * key takes it out), as {@code cities.railways.trains.service} has it.
 * <p>All of it is MTR's own records, given through the same request a player's dashboard sends ({@code update_data}),
 * then MTR's own "refresh the depot" ({@code generate_by_depot_ids}); nothing here names an MTR class. The siding's
 * train is the cars {@code cities.railways.mtr.cars} names, each as MTR's own vehicle list (its
 * {@code mtr_custom_resources.json}) gives its size.
 */
final class MtrTrains {

    private MtrTrains() {
    }

    /** What a track has: a train to a timetable, or one kept for a driver. */
    static final int TIMETABLE = 1, DRIVE = 2;

    /** The service of a track ({@code number} from 1), by the setting; 0 for none. */
    static int serviceOf(CityWorldSettingsData.Railways.Trains trains, int number) {
        return switch (trains.service()) {
            case CityWorldSettingsData.Railways.Trains.SERVICE_NONE -> 0;
            case CityWorldSettingsData.Railways.Trains.SERVICE_TIMETABLE -> TIMETABLE;
            case CityWorldSettingsData.Railways.Trains.SERVICE_DRIVE -> DRIVE;
            // both: the first track's train is a driver's, the second's (a main line's) runs to the timetable
            default -> number % 2 == 1 ? DRIVE : TIMETABLE;
        };
    }

    /** The siding asked of a layout: none where no track would have a train. */
    static int sidingLength(CityWorldSettingsData.Railways railways) {
        CityWorldSettingsData.Railways.Trains trains = railways.trains();
        return CityWorldSettingsData.Railways.Trains.SERVICE_NONE.equals(trains.service()) ? 0 : trains.siding();
    }

    // --- MTR's vehicles, by id ---------------------------------------------------------------------------------------

    private static volatile Map<String, JsonObject> vehicles;

    /** MTR's own vehicle list (its client resources, which its jar carries on a server too), read once. */
    private static Map<String, JsonObject> vehicles() {
        Map<String, JsonObject> known = vehicles;
        if (known != null)
            return known;
        known = new HashMap<>();
        try {
            var file = net.minecraftforge.fml.ModList.get().getModFileById("mtr");
            Path path = file == null ? null : file.getFile().findResource("assets", "mtr", "mtr_custom_resources.json");
            if (path != null && Files.isRegularFile(path))
                try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
                    for (JsonElement e : root.getAsJsonArray("vehicles")) {
                        JsonObject v = e.getAsJsonObject();
                        if (v.has("id"))
                            known.put(v.get("id").getAsString(), v);
                    }
                }
        } catch (Exception e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not read Minecraft Transit Railway's list of trains: {}", e.toString());
        }
        vehicles = known;
        return known;
    }

    /**
     * The train as MTR's siding record wants it: each car's id and size. A car MTR does not list is left out (with a
     * warning); the cars past what the siding holds MTR leaves out itself.
     */
    static JsonArray cars(List<String> ids) {
        JsonArray out = new JsonArray();
        Map<String, JsonObject> known = vehicles();
        for (String id : ids) {
            JsonObject v = known.get(id);
            if (v == null) {
                CityWorldMod.LOGGER.warn("CityWorld: Minecraft Transit Railway has no train car '{}' (cities.railways.mtr.cars)", id);
                continue;
            }
            JsonObject car = new JsonObject();
            car.addProperty("vehicleId", id);
            car.addProperty("length", number(v, "length", 25));
            car.addProperty("width", number(v, "width", 2));
            car.addProperty("capacity", 0);
            car.addProperty("bogie1Position", number(v, "bogie1Position", -8.5));
            car.addProperty("bogie2Position", number(v, "bogie2Position", 8.5));
            car.addProperty("couplingPadding1", number(v, "couplingPadding1", 0));
            car.addProperty("couplingPadding2", number(v, "couplingPadding2", 0));
            out.add(car);
        }
        return out;
    }

    private static double number(JsonObject v, String key, double otherwise) {
        try {
            return v.has(key) ? v.get(key).getAsDouble() : otherwise;
        } catch (RuntimeException e) {
            return otherwise;
        }
    }

    // --- the records ------------------------------------------------------------------------------------------------

    /** One track's train: where its siding's nodes are, its platforms in order along the track, its names. */
    record Track(int number, int service, MtrLayout.Node sidingA, MtrLayout.Node sidingB, List<MtrLayout.Node[]> platforms,
            String line, String key) {
    }

    /** What was asked of MTR for a line's trains, for the log and the survey. */
    record Asked(int sidings, int routes, int depots, List<Long> depotIds, List<String> missing) {
    }

    static long id(String key, String what) {
        long h = 0x7A1_0000_D3E0_7L;
        for (byte b : ("cityworld:train:" + key + ":" + what).getBytes(StandardCharsets.UTF_8))
            h = (h ^ b) * 0x100000001B3L;
        h ^= h >>> 31;
        return h == 0 ? 1 : Math.abs(h);
    }

    private static boolean at(JsonObject position, MtrLayout.Node node) {
        return position != null && position.get("x").getAsLong() == node.x() && position.get("y").getAsLong() == node.y()
                && position.get("z").getAsLong() == node.z();
    }

    private static boolean between(JsonObject record, MtrLayout.Node a, MtrLayout.Node b) {
        JsonObject p1 = record.getAsJsonObject("position1"), p2 = record.getAsJsonObject("position2");
        return at(p1, a) && at(p2, b) || at(p1, b) && at(p2, a);
    }

    private static JsonObject position(long x, long y, long z) {
        JsonObject p = new JsonObject();
        p.addProperty("x", x);
        p.addProperty("y", y);
        p.addProperty("z", z);
        return p;
    }

    private static List<JsonObject> objects(JsonObject have, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (have.has(key))
            for (JsonElement e : have.getAsJsonArray(key))
                list.add(e.getAsJsonObject());
        return list;
    }

    /**
     * From MTR's list of everything (asked after the line's rails were given): the sidings MTR made of our siding rails
     * with their trains set, a route each way through each track's platforms, and a depot round each siding. A track
     * whose siding or platforms MTR has not got is left out ({@code missing}); a depot or route of ours MTR has already
     * (a line given twice) is sent again as it was, which changes nothing.
     */
    static Asked request(List<Track> tracks, JsonObject have, CityWorldSettingsData.Railways settings, JsonObject into) {
        CityWorldSettingsData.Railways.Mtr mtr = settings.mtr();
        JsonArray sidings = new JsonArray(), routes = new JsonArray(), depots = new JsonArray(), cars = cars(mtr.cars());
        List<Long> depotIds = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<JsonObject> listed = objects(have, "sidings"), platforms = objects(have, "platforms");
        int colour = 0xC8102E;
        for (Track t : tracks) {
            JsonObject siding = null;
            for (JsonObject s : listed)
                if (between(s, t.sidingA, t.sidingB))
                    siding = s;
            List<Long> stops = new ArrayList<>();
            for (MtrLayout.Node[] ends : t.platforms)
                for (JsonObject p : platforms)
                    if (between(p, ends[0], ends[1]) && p.has("id")) {
                        stops.add(p.get("id").getAsLong());
                        break;
                    }
            if (siding == null || stops.size() != t.platforms.size() || stops.size() < 2 || cars.isEmpty()) {
                missing.add(t.key + " track " + t.number + (siding == null ? ": no siding" : stops.size() < t.platforms.size()
                        ? ": " + stops.size() + " of " + t.platforms.size() + " platforms" : cars.isEmpty() ? ": no train cars" : ""));
                continue;
            }
            boolean drive = t.service == DRIVE;
            // the siding's train: one only (a track is used both ways); a driver's waits for its driver
            siding.add("vehicleCars", cars);
            siding.addProperty("maxVehicles", drive ? -1 : 1);
            siding.addProperty("maxManualSpeed", mtr.driveSpeed() / 3600.0); // (km/h as metres a millisecond)
            siding.addProperty("manualToAutomaticTime", mtr.takeOver() * 1000L);
            siding.addProperty("name", t.line + (drive ? " (driver)" : ""));
            sidings.add(siding);
            // a route out and a route back: the depot runs them in turn
            long out = id(t.key, t.number + ":out"), back = id(t.key, t.number + ":back");
            for (int r = 0; r < 2; r++) {
                JsonObject route = new JsonObject();
                route.addProperty("id", r == 0 ? out : back);
                route.addProperty("transportMode", "TRAIN");
                route.addProperty("name", t.line);
                route.addProperty("color", colour);
                route.addProperty("routeType", "NORMAL");
                route.addProperty("routeNumber", "");
                route.addProperty("hidden", false);
                route.addProperty("circularState", "NONE");
                JsonArray calls = new JsonArray();
                for (int k = 0; k < stops.size(); k++) {
                    JsonObject call = new JsonObject();
                    call.addProperty("platformId", stops.get(r == 0 ? k : stops.size() - 1 - k));
                    call.addProperty("customDestination", "");
                    calls.add(call);
                }
                route.add("routePlatformData", calls);
                routes.add(route);
            }
            // the depot: the siding's ground only (MTR puts a siding in the depot whose box holds its middle)
            long depotId = id(t.key, t.number + ":depot");
            JsonObject depot = new JsonObject();
            depot.addProperty("id", depotId);
            depot.addProperty("transportMode", "TRAIN");
            depot.addProperty("name", t.line + " depot " + t.number);
            depot.addProperty("color", colour);
            depot.add("position1", position(Math.min(t.sidingA.x(), t.sidingB.x()) - 1, Long.MIN_VALUE,
                    Math.min(t.sidingA.z(), t.sidingB.z()) - 1));
            depot.add("position2", position(Math.max(t.sidingA.x(), t.sidingB.x()) + 1, Long.MAX_VALUE,
                    Math.max(t.sidingA.z(), t.sidingB.z()) + 1));
            JsonArray ids = new JsonArray();
            ids.add(out);
            ids.add(back);
            depot.add("routeIds", ids);
            depot.addProperty("useRealTime", false);
            JsonArray frequencies = new JsonArray();
            for (int h = 0; h < 24; h++)
                frequencies.add(drive ? 0 : mtr.trainsPerHour() * 4); // (MTR's unit: a quarter of a train an hour)
            depot.add("frequencies", frequencies);
            depot.add("realTimeDepartures", new JsonArray());
            depot.addProperty("repeatInfinitely", false);
            depot.addProperty("cruisingAltitude", 256);
            depots.add(depot);
            depotIds.add(depotId);
        }
        for (String k : new String[] { "stations", "depots", "platforms", "sidings", "routes", "lifts", "rails",
                "signalModifications", "homes", "landmarks" })
            into.add(k, k.equals("sidings") ? sidings : k.equals("routes") ? routes : k.equals("depots") ? depots : new JsonArray());
        return new Asked(sidings.size(), routes.size(), depots.size(), depotIds, missing);
    }

    /** From MTR's list: how each of these depots' last refresh went, and how many sidings it holds. */
    static String status(JsonObject have, List<Long> depotIds) {
        StringBuilder out = new StringBuilder();
        for (JsonObject d : objects(have, "depots")) {
            if (!d.has("id") || !depotIds.contains(d.get("id").getAsLong()))
                continue;
            if (out.length() > 0)
                out.append("; ");
            out.append(d.has("name") ? d.get("name").getAsString() : "?").append(": ")
                    .append(d.has("lastGeneratedStatus") ? d.get("lastGeneratedStatus").getAsString() : "not refreshed");
        }
        return out.length() == 0 ? "none of its depots in MTR" : out.toString();
    }
}
