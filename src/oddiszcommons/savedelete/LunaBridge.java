package oddiszcommons.savedelete;

import lunalib.lunaSettings.LunaSettings;
import lunalib.lunaSettings.LunaSettingsListener;

/** The only class that names LunaLib. Loaded only when LunaLib is enabled: OddiszCommons does not require it. */
final class LunaBridge implements LunaSettingsListener {

    private LunaBridge() {
    }

    static void listen() {
        LunaSettings.addSettingsListener(new LunaBridge());
    }

    static Boolean bool(String id) {
        return LunaSettings.getBoolean(SaveDelete.MOD_ID, id);
    }

    @Override
    public void settingsChanged(String modId) {
        if (SaveDelete.MOD_ID.equals(modId)) SaveDelete.settingsChanged();
    }
}
