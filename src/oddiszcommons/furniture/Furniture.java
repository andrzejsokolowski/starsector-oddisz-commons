package oddiszcommons.furniture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

/**
 * Furniture shared by every mod (1.3.0, From Zero FZ-48): one list of pieces, one storage in the save and one item
 * type, so a piece found anywhere can go wherever a mod lets the player place it (a home, the captain's cabin).
 *
 * <p>A piece is a special item whose plugin is {@link FurnitureItemPlugin}, listed in
 * {@code data/config/oddisz_commons/furniture.csv} (merged across mods, columns {@code id,kind,picture}). The item
 * gives the name, price and icon; {@code kind} groups pieces (bed, wall, pet...); {@code picture} is the sprite drawn
 * where the piece is placed, the item's icon when blank. Each mod that has places for furniture registers a
 * {@link Place} so the item's tooltip says what the piece does there, and keeps its own record of what is placed:
 * placing takes a piece out of the storage ({@link #take}), taking it back out puts it in again ({@link #store}).
 */
public final class Furniture {

    public static final String FILE = "data/config/oddisz_commons/furniture.csv";
    /** Sector persistent data: piece id to count, a plain map so the save holds no class of this mod. */
    public static final String STORAGE_KEY = "oddisz_furniture";

    private static final Logger log = Logger.getLogger(Furniture.class);

    /** One piece of furniture. */
    public static final class Piece {
        public final String id;
        public final String kind;
        /** The sprite drawn where it is placed; never null (the item's icon when the file gives none). */
        public final String picture;

        public Piece(String id, String kind, String picture) {
            this.id = id;
            this.kind = kind == null ? "" : kind;
            this.picture = picture;
        }
    }

    /** A place a mod lets the player put furniture: a home, a cabin. */
    public interface Place {
        /**
         * Writes what the piece does in this place into an item tooltip, starting {@code pad} below the last line.
         * Returns false and writes nothing when the piece does nothing there.
         */
        boolean describe(String pieceId, TooltipMakerAPI tooltip, float pad);
    }

    private static final Map<String, Piece> PIECES = new LinkedHashMap<>();
    private static final Map<String, Place> PLACES = new LinkedHashMap<>();

    private Furniture() {
    }

    /** Called once from onApplicationLoad. Rows without an item are logged and left out. */
    public static void load() {
        try {
            JSONArray rows = Global.getSettings().getMergedSpreadsheetDataForMod("id", FILE, "oddisz_commons");
            int n = read(rows, id -> {
                try {
                    SpecialItemSpecAPI spec = Global.getSettings().getSpecialItemSpec(id);
                    return spec == null ? null : spec.getIconName();
                } catch (RuntimeException e) {
                    return null;
                }
            });
            log.info("OddiszCommons: " + n + " pieces of furniture");
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError && !(t instanceof StackOverflowError)) throw (VirtualMachineError) t;
            log.warn("OddiszCommons: the furniture list could not be read", t);
        }
    }

    /** The item's icon, or null when no such item exists. */
    interface Icons {
        String icon(String itemId);
    }

    /** Reads the rows into the list. Returns how many pieces it holds. Package-private for the headless check. */
    static int read(JSONArray rows, Icons icons) {
        PIECES.clear();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || row.isNull("id")) continue;
            String id = row.optString("id", "").trim();
            if (id.isEmpty() || id.startsWith("#")) continue;
            String icon = icons.icon(id);
            if (icon == null) {
                log.warn("OddiszCommons: furniture " + id + " has no special item and is left out");
                continue;
            }
            String kind = row.isNull("kind") ? "" : row.optString("kind", "").trim();
            String picture = row.isNull("picture") ? "" : row.optString("picture", "").trim();
            PIECES.put(id, new Piece(id, kind, picture.isEmpty() ? icon : picture));
        }
        return PIECES.size();
    }

    // ---- The list ----

    public static boolean isPiece(String id) {
        return id != null && PIECES.containsKey(id);
    }

    public static Piece get(String id) {
        return id == null ? null : PIECES.get(id);
    }

    /** Every piece, in the order the merged file lists them. */
    public static List<Piece> all() {
        return Collections.unmodifiableList(new ArrayList<>(PIECES.values()));
    }

    /** The piece's item name, or its id. */
    public static String name(String id) {
        try {
            SpecialItemSpecAPI spec = Global.getSettings().getSpecialItemSpec(id);
            if (spec != null) return spec.getName();
        } catch (RuntimeException ignored) {
            // Not an item: fall through to the id.
        }
        return id;
    }

    // ---- Places ----

    /** Registers (or replaces) a mod's place for furniture, by a key of the mod's choosing. */
    public static void addPlace(String key, Place place) {
        if (key == null || place == null) return;
        PLACES.put(key, place);
    }

    static List<Place> places() {
        return new ArrayList<>(PLACES.values());
    }

    // ---- The storage ----

    @SuppressWarnings("unchecked")
    private static Map<String, Integer> map(boolean create) {
        if (Global.getSector() == null) return null;
        Map<String, Object> data = Global.getSector().getPersistentData();
        Object saved = data.get(STORAGE_KEY);
        if (saved instanceof Map) return (Map<String, Integer>) saved;
        if (!create) return null;
        Map<String, Integer> fresh = new HashMap<>();
        data.put(STORAGE_KEY, fresh);
        return fresh;
    }

    /** How many of the piece are in the storage. */
    public static int stored(String id) {
        Map<String, Integer> m = map(false);
        Integer n = m == null || id == null ? null : m.get(id);
        return n == null ? 0 : Math.max(0, n);
    }

    /** Every piece in the storage with its count, in list order, then any piece no mod lists any more. */
    public static Map<String, Integer> storage() {
        Map<String, Integer> out = new LinkedHashMap<>();
        Map<String, Integer> m = map(false);
        if (m == null) return out;
        for (String id : PIECES.keySet()) {
            int n = stored(id);
            if (n > 0) out.put(id, n);
        }
        for (Map.Entry<String, Integer> e : m.entrySet()) {
            if (!out.containsKey(e.getKey()) && e.getValue() != null && e.getValue() > 0) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    /** Puts pieces into the storage. */
    public static void store(String id, int count) {
        if (id == null || count <= 0) return;
        Map<String, Integer> m = map(true);
        if (m == null) return;
        m.put(id, stored(id) + count);
    }

    /** Takes one piece out of the storage. False when there is none. */
    public static boolean take(String id) {
        int n = stored(id);
        if (n <= 0) return false;
        Map<String, Integer> m = map(true);
        if (n == 1) m.remove(id);
        else m.put(id, n - 1);
        return true;
    }
}
