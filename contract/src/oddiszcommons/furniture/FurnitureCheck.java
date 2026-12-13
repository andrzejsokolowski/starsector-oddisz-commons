package oddiszcommons.furniture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Checks the shared furniture list without the game (1.3.0): the file's header, and that reading rows keeps pieces
 * with an item, drops those without one and comment rows, and falls back to the item's icon for the picture. Never
 * shipped, so file access is fine here.
 */
public final class FurnitureCheck {

    private static int failures;
    private static int checks;

    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(Path.of(Furniture.FILE), StandardCharsets.UTF_8);
        check(!lines.isEmpty() && lines.get(0).equals("id,kind,picture"), "furniture.csv has the header id,kind,picture");

        JSONArray rows = new JSONArray();
        rows.put(new JSONObject().put("id", "a_bed").put("kind", "bed").put("picture", "graphics/a/bed.png"));
        rows.put(new JSONObject().put("id", "a_lamp").put("kind", "light").put("picture", ""));
        rows.put(new JSONObject().put("id", "no_item").put("kind", "pet").put("picture", ""));
        rows.put(new JSONObject().put("id", "#comment").put("kind", "").put("picture", ""));
        rows.put(new JSONObject().put("id", "a_rug").put("kind", JSONObject.NULL).put("picture", JSONObject.NULL));
        int n = Furniture.read(rows, id -> id.startsWith("a_") ? "graphics/icons/" + id + ".png" : null);
        check(n == 3, "three pieces have items (" + n + ")");
        check(Furniture.isPiece("a_bed") && !Furniture.isPiece("no_item") && !Furniture.isPiece("#comment"),
                "pieces without an item and comment rows are left out");
        check("graphics/a/bed.png".equals(Furniture.get("a_bed").picture), "a given picture is kept");
        check("graphics/icons/a_lamp.png".equals(Furniture.get("a_lamp").picture), "a blank picture is the item's icon");
        check("".equals(Furniture.get("a_rug").kind), "a JSON null kind reads as blank, not \"null\"");
        check("graphics/icons/a_rug.png".equals(Furniture.get("a_rug").picture), "a JSON null picture is the icon");
        check(Furniture.all().size() == 3 && Furniture.all().get(0).id.equals("a_bed"), "the list keeps file order");
        check(Furniture.stored("a_bed") == 0, "no sector: the storage reads as empty");

        System.out.println("FurnitureCheck: " + (checks - failures) + "/" + checks + " passed");
        if (failures > 0) System.exit(1);
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }
}
