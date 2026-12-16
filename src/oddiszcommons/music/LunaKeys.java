package oddiszcommons.music;

import lunalib.lunaSettings.LunaSettings;
import lunalib.lunaSettings.LunaSettingsListener;

/** Names LunaLib for the music keys. Loaded only when LunaLib is enabled: OddiszCommons does not require it. */
final class LunaKeys implements LunaSettingsListener {

    private static final String MOD_ID = "oddisz_commons";

    private LunaKeys() {
    }

    static void listen() {
        LunaSettings.addSettingsListener(new LunaKeys());
    }

    static Integer key(String id) {
        return LunaSettings.getInt(MOD_ID, id);
    }

    @Override
    public void settingsChanged(String modId) {
        if (MOD_ID.equals(modId)) MusicKeys.changed();
    }
}
