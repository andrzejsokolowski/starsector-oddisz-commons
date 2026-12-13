package oddiszcommons.savedelete;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Checks, without the game running, that the save deletion popup is where {@link DeletePopup} expects it: the
 * popup class it names still holds the delete title and button text and the methods it calls, and the save list
 * still opens that class. A hotfix that renames the popup, or hands its name to another class, fails here instead
 * of in game. Never shipped, so file access and reflection are fine here.
 */
public final class SaveDeleteCheck {

    private static final String POPUP = "com.fs.starfarer.campaign.save.K";
    private static final String SAVE_LIST = "com.fs.starfarer.campaign.save.LoadGameDialog";

    private static int failures;
    private static int checks;

    public static void main(String[] args) throws Exception {
        String popup = constants(POPUP);
        check(popup.contains(DeletePopup.TITLE), "the popup class has the title \"" + DeletePopup.TITLE + "\"");
        check(popup.contains("Save will be permanently deleted"), "the popup class is the one that asks to type DELETE");
        check(popup.contains("requireTypingDeleteToDeleteSave"), "the popup class reads requireTypingDeleteToDeleteSave");
        check(popup.contains(DeletePopup.DELETE), "the popup class has the button \"" + DeletePopup.DELETE + "\"");
        check(constants(SAVE_LIST).contains(POPUP.replace('.', '/')), "the save list opens that popup class");

        // Do not initialise the game classes: their UI parents need a running game.
        ClassLoader loader = SaveDeleteCheck.class.getClassLoader();
        Class<?> popupClass = Class.forName(POPUP, false, loader);
        check(publicMethod(popupClass, "getInnerPanel") != null, "the popup has getInnerPanel()");
        check(publicMethod(popupClass, "makeOptionInstant", int.class) != null, "the popup has makeOptionInstant(int)");
        check(publicMethod(popupClass, "actionPerformed", Object.class, Object.class) != null,
                "the popup has actionPerformed(Object, Object)");
        for (String state : new String[] {"com.fs.starfarer.title.TitleScreenState", "com.fs.starfarer.campaign.CampaignState"}) {
            check(publicMethod(Class.forName(state, false, loader), "getScreenPanel") != null,
                    state.substring(state.lastIndexOf('.') + 1) + " has getScreenPanel()");
        }

        String settings = Files.readString(Path.of("data/config/settings.json"), StandardCharsets.UTF_8);
        check(settings.contains("\"" + TitleHook.class.getName() + "\""), "settings.json lists the title screen hook");
        String luna = Files.readString(Path.of("data/config/LunaSettings.csv"), StandardCharsets.UTF_8);
        check(luna.contains("\n" + SaveDelete.SETTING + ",Disable save deletion confirmation,Boolean,false,"),
                "LunaSettings.csv has the setting, off by default");

        System.out.println("Save deletion checks: " + (checks - failures) + "/" + checks + " passed");
        if (failures > 0) System.exit(1);
    }

    /** The class file as Latin-1 text: its constant pool strings can be searched as plain text. */
    private static String constants(String className) throws Exception {
        String resource = "/" + className.replace('.', '/') + ".class";
        try (InputStream in = SaveDeleteCheck.class.getResourceAsStream(resource)) {
            if (in == null) {
                check(false, className + " exists");
                return "";
            }
            return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
    }

    private static Method publicMethod(Class<?> type, String name, Class<?>... params) {
        try {
            Method method = type.getMethod(name, params);
            return Modifier.isPublic(method.getModifiers()) ? method : null;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) failures++;
        System.out.println((ok ? "ok   " : "FAIL ") + what);
    }
}
