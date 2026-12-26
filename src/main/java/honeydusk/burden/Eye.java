package honeydusk.burden;

import net.minecraft.client.Minecraft;

// how large things look from where the player stands
final class Eye {
    private static long asked = -1L;
    private static double x, y, z, scale, most;

    private Eye() {}

    private static void look() {
        if (asked == Ledger.number) return;
        asked = Ledger.number;
        var game = Minecraft.getInstance();
        var camera = game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        var window = game.getWindow();
        if (camera == null || camera.pos == null || camera.projectionMatrix == null) return;
        x = camera.pos.x();
        y = camera.pos.y();
        z = camera.pos.z();
        scale = window.getHeight() / 2.0 * Math.abs(camera.projectionMatrix.m11());
        most = window.getWidth() * (double) window.getHeight() / 2.0;
    }

    // the pixels of the whole picture
    static double screen() {
        look();
        return most * 2.0;
    }

    // the pixels a thing covers with nothing before it
    static float covers(Thing thing) { return covers(thing.x, thing.y + thing.tall / 2.0, thing.z, thing.wide * thing.tall); }

    static float covers(double atX, double atY, double atZ, double blocks) {
        look();
        double dx = atX - x, dy = atY - y, dz = atZ - z;
        return (float) Math.min(most, blocks * scale * scale / Math.max(0.25, dx * dx + dy * dy + dz * dz));
    }
}
