package oddiszcommons.music;

import org.lwjgl.opengl.GL11;

import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.util.Misc;

/** 1.5.0, shared since 1.6.0: the Previous and Next icons drawn on the game's own buttons, in the button text's colour. */
public final class MusicIcons {

    private MusicIcons() {
    }

    /** |< on `prev` and >| on `next`; either may be null. Dimmed on a disabled button. */
    public static void draw(ButtonAPI prev, ButtonAPI next, float alphaMult) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        if (prev != null) skip(prev, false, alphaMult);
        if (next != null) skip(next, true, alphaMult);
        GL11.glPopAttrib();
    }

    /** A bar and a triangle, centred on the button: the triangle points the way it skips. */
    private static void skip(ButtonAPI b, boolean forward, float alphaMult) {
        java.awt.Color c = Misc.getBasePlayerColor();
        float a = alphaMult * (b.isEnabled() ? 1f : 0.35f);
        GL11.glColor4f(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, a);
        float cx = b.getPosition().getCenterX();
        float cy = b.getPosition().getCenterY();
        float h = 8f;
        float w = 7f;
        float bar = 2f;
        float left = cx - (w + bar + 1f) / 2f;
        float barX = forward ? left + w + 1f : left;
        float triX = forward ? left : left + bar + 1f;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(barX, cy - h / 2f);
        GL11.glVertex2f(barX + bar, cy - h / 2f);
        GL11.glVertex2f(barX + bar, cy + h / 2f);
        GL11.glVertex2f(barX, cy + h / 2f);
        GL11.glEnd();
        GL11.glBegin(GL11.GL_TRIANGLES);
        if (forward) {
            GL11.glVertex2f(triX, cy - h / 2f);
            GL11.glVertex2f(triX, cy + h / 2f);
            GL11.glVertex2f(triX + w, cy);
        } else {
            GL11.glVertex2f(triX + w, cy - h / 2f);
            GL11.glVertex2f(triX + w, cy + h / 2f);
            GL11.glVertex2f(triX, cy);
        }
        GL11.glEnd();
    }
}
