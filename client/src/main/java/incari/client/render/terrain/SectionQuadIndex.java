package incari.client.render.terrain;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.resources.model.geometry.BakedQuad;

/**
 * The game's section builder's table of the distinct quads it has written (26.4's
 * {@code SectionBufferBuilder}), looked up by identity for model quads. The game keys the table by
 * value: every face hashes and compares a record of four vectors, four longs, a direction and a
 * material, on the page's main thread when it meshes. Model quads are baked once and reused, so
 * the same quad is the same object; only fluids make a new quad for each face they write, and those
 * (no material) are still looked up by value.
 *
 * <p>Where two model quad objects are equal, the game's table holds one and this holds both: the
 * table is a little larger, and each face still points at a quad with the same corners and UVs,
 * so what's drawn and how translucent faces sort (by those corners) don't change.
 *
 * <p>{@code putIfAbsent} is the only lookup the game makes on it. One per
 * section layer being built, on that build's thread. Hot path: one identity lookup per face.
 */
public final class SectionQuadIndex extends Object2IntOpenHashMap<BakedQuad> {

    private static final long serialVersionUID = 1L;

    private final Reference2IntOpenHashMap<BakedQuad> models = new Reference2IntOpenHashMap<>();

    /** Both tables answer -1 for a quad they didn't hold, as the game sets its own. */
    public SectionQuadIndex() {
        defaultReturnValue(-1);
        models.defaultReturnValue(-1);
    }

    @Override
    public int putIfAbsent(BakedQuad quad, int index) {
        return quad.materialInfo() != null ? models.putIfAbsent(quad, index) : super.putIfAbsent(quad, index);
    }
}
