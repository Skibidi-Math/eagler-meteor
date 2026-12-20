package meteorport.util;

import incari.framework.hud.WorldCanvas;

/**
 * Drawing helpers over the world canvas, Meteor's render utils. The canvas draws in block
 * corners, so fractional boxes are rounded outward by one block until the client's canvas takes
 * fractional boxes (docs/meteor/PATCHES.md); lines draw through the canvas's {@code line}, which
 * fails loudly where the adapter hasn't taken it yet.
 */
public final class RenderUtils {

    private RenderUtils() {}

    /** Draws a box from world coordinates, rounding outward to whole block corners. */
    public static void box(
            WorldCanvas canvas,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            int argb,
            int fillArgb) {
        canvas.box(
                (int) Math.floor(minX),
                (int) Math.floor(minY),
                (int) Math.floor(minZ),
                (int) Math.ceil(maxX),
                (int) Math.ceil(maxY),
                (int) Math.ceil(maxZ),
                argb,
                fillArgb);
    }

    /** Draws a line between two points in world coordinates. */
    public static void line(
            WorldCanvas canvas, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
        canvas.line(x1, y1, z1, x2, y2, z2, argb);
    }

    /** Draws an entity's box in {@code argb}, from its feet to the top of its head. */
    public static void entityBox(WorldCanvas canvas, meteorport.game.EntityView entity, int argb, int fillArgb) {
        double half = entity.boxWidth();
        box(
                canvas,
                entity.x() - half,
                entity.y(),
                entity.z() - half,
                entity.x() + half,
                entity.y() + entity.eyeHeight(),
                entity.z() + half,
                argb,
                fillArgb);
    }

    /** Draws a tracer from the camera to an entity. */
    public static void tracer(WorldCanvas canvas, meteorport.game.EntityView entity, int argb) {
        canvas.line(
                canvas.cameraX(),
                canvas.cameraY(),
                canvas.cameraZ(),
                entity.x(),
                entity.y() + entity.eyeHeight() * 0.5,
                entity.z(),
                argb);
    }

    /** Turns an opaque {@code 0xRRGGBB} and an alpha (0-255) into an {@code 0xAARRGGBB}. */
    public static int withAlpha(int rgb, int alpha) {
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }
}
