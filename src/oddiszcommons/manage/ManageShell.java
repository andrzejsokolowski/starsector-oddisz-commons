package oddiszcommons.manage;

import java.util.List;

/**
 * The game shows a bottom bar tab as one of its own panels, and tells that panel when the tab
 * closes. This is that panel. It holds the {@link ManageScreen} and nothing else.
 *
 * <p>The only class that names hidden game classes: the tab panel (the type of the core screen's
 * {@code getCurrentTab()}; {@code ui.interfacenew} in 0.98.5a-RC10 and RC8, {@code ui.z} in RC9) and the tab-closed hook
 * ({@code ui.newui.o0oo} in RC10, {@code ui.newui.b} before). A game hotfix that renames them needs a change here.
 */
public class ManageShell extends com.fs.starfarer.ui.interfacenew implements com.fs.starfarer.ui.newui.o0oo {

    private final ManageScreen screen;

    ManageShell(List<Tenant> tenants, float width, float height) {
        super(width, height);
        screen = new ManageScreen(tenants, width, height);
        addComponent(screen.root()).inTL(0f, 0f);
    }

    ManageScreen screen() {
        return screen;
    }

    @Override
    public void tabClosed() {
        screen.closed();
        ManageBar.shellClosed(this);
    }
}
