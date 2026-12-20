package incari.client.render.mesher;

import com.mojang.blaze3d.vertex.MeshData;
import incari.mesher.Facings;
import incari.mesher.MeshResult;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks Incari's mesher against the game's section compiler: with {@code
 * -Dincari.mesher=verify} on the desktop, every section is meshed both ways and the two compared
 * byte for byte, in the game's own format (26.4's faces, then the table of quads they show): every
 * layer's faces in order, its table entry by entry, the translucent layer's sorted indices, the
 * visibility set, the block entities. The bytes the game leaves as they were are skipped.
 * Differences are logged with the face and block they're at; the game draws its own mesh either
 * way.
 *
 * <p>Incari's mesher writes the solid and cutout faces grouped by facing (ADR 0030), so the game's
 * faces of those layers are grouped the same way, by the same rule, before they're compared, and the
 * runs' lengths are compared too.
 */
final class MeshVerifier {

    private static final Logger LOGGER = LoggerFactory.getLogger(MeshVerifier.class);
    private static final int MAX_REPORTS = 40;
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final AtomicInteger compared = new AtomicInteger();
    private static final AtomicInteger differed = new AtomicInteger();
    private static final AtomicInteger reports = new AtomicInteger();

    private MeshVerifier() {}

    /** The sections compared so far, and how many of them differed. */
    static int[] counts() {
        return new int[] {compared.get(), differed.get()};
    }

    static void compare(
            SectionPos section,
            RenderSectionRegion region,
            SectionCompiler.Results vanilla,
            MeshResult incari,
            List<BlockEntity> blockEntities) {
        StringBuilder problems = new StringBuilder();
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            MeshData mesh = vanilla.renderedLayers.get(layer);
            int ours = incari.vertexCount(Layers.index(layer));
            int theirs = mesh == null ? 0 : mesh.drawState().vertexCount();
            if (ours != theirs) {
                problems.append(String.format(
                        Locale.ROOT, "%n  %s: %d vertices, the game has %d", layer.label(), ours, theirs));
            }
            if (mesh == null || ours == 0) {
                continue;
            }
            int faces = theirs / 4;
            int faceSize = MeshResult.faceBytes();
            int quadSize = MeshResult.quadBytes();
            ByteBuffer buffer = mesh.vertexBuffer().order(ByteOrder.LITTLE_ENDIAN);
            ByteBuffer table = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            table.position(buffer.position() + faces * faceSize);
            int quads = table.remaining() / quadSize;
            int ourQuads = incari.quadCount(Layers.index(layer));
            if (quads != ourQuads) {
                problems.append(String.format(
                        Locale.ROOT, "%n  %s: %d distinct quads, the game has %d", layer.label(), ourQuads, quads));
            }
            ByteBuffer expected = buffer;
            if (!layer.translucent()) {
                int[] runs = new int[Facings.COUNT];
                expected = groupedByFacing(buffer, table, faces, runs);
                for (int run = 0; run < Facings.COUNT; run++) {
                    if (runs[run] != incari.facingRun(Layers.index(layer), run)) {
                        problems.append(String.format(
                                Locale.ROOT,
                                "%n  %s: %d faces facing %d, the game has %d",
                                layer.label(),
                                incari.facingRun(Layers.index(layer), run),
                                Facings.facingOfRun(run),
                                runs[run]));
                    }
                }
            }
            ByteBuffer actual =
                    ByteBuffer.wrap(incari.vertexBytes(Layers.index(layer))).order(ByteOrder.LITTLE_ENDIAN);
            ByteBuffer ourTable =
                    ByteBuffer.wrap(incari.quadTableBytes(Layers.index(layer))).order(ByteOrder.LITTLE_ENDIAN);
            int shown = 0;
            for (int f = 0; f < Math.min(ours, theirs) / 4 && shown < 3; f++) {
                if (!sameBytes(expected, expected.position() + f * faceSize, actual, f * faceSize, FACE_KEPT)) {
                    problems.append(String.format(
                            Locale.ROOT,
                            "%n  %s face %d: ours %s, the game's %s%s",
                            layer.label(),
                            f,
                            describeFace(actual, f * faceSize),
                            describeFace(expected, expected.position() + f * faceSize),
                            blockAt(section, region, expected, expected.position() + f * faceSize)));
                    shown++;
                }
            }
            for (int q = 0; q < Math.min(quads, ourQuads) && shown < 3; q++) {
                int at = table.position() + q * quadSize;
                for (int corner = 0; corner < 4; corner++) {
                    int c = corner * quadSize / 4;
                    if (!sameBytes(table, at + c, ourTable, q * quadSize + c, CORNER_KEPT)) {
                        problems.append(String.format(
                                Locale.ROOT,
                                "%n  %s quad %d corner %d: ours %s, the game's %s",
                                layer.label(),
                                q,
                                corner,
                                describeCorner(ourTable, q * quadSize + c),
                                describeCorner(table, at + c)));
                        shown++;
                        break;
                    }
                }
            }
            if (layer == ChunkSectionLayer.TRANSLUCENT) {
                ByteBuffer indices = mesh.indexBuffer();
                if (indices == null) {
                    problems.append("\n  translucent: the game has no sorted indices");
                } else {
                    byte[] ourIndices = incari.sortedIndexBytes();
                    int count = incari.sortedIndexByteCount();
                    if (count != indices.remaining()) {
                        problems.append(String.format(
                                Locale.ROOT,
                                "%n  translucent: %d index bytes, the game has %d",
                                count,
                                indices.remaining()));
                    } else {
                        for (int i = 0; i < count; i++) {
                            if (ourIndices[i] != indices.get(indices.position() + i)) {
                                problems.append(String.format(
                                        Locale.ROOT, "%n  translucent: sorted indices differ from byte %d", i));
                                break;
                            }
                        }
                    }
                }
            }
        }
        for (int a = 0; a < 6; a++) {
            for (int b = 0; b < 6; b++) {
                boolean ours = (incari.visibility & 1L << (a + 6 * b)) != 0;
                boolean theirs = vanilla.visibilitySet.visibilityBetween(DIRECTIONS[a], DIRECTIONS[b]);
                if (ours != theirs) {
                    problems.append(String.format(
                            Locale.ROOT,
                            "%n  visibility %s-%s: ours %b, the game's %b",
                            DIRECTIONS[a],
                            DIRECTIONS[b],
                            ours,
                            theirs));
                }
            }
        }
        if (!blockEntities.equals(vanilla.blockEntities)) {
            problems.append(String.format(
                    Locale.ROOT, "%n  block entities: ours %s, the game's %s", blockEntities, vanilla.blockEntities));
        }
        int total = compared.incrementAndGet();
        if (!problems.isEmpty()) {
            int count = differed.incrementAndGet();
            if (reports.incrementAndGet() <= MAX_REPORTS) {
                LOGGER.warn(
                        "Mesher differs from the game at section {} {} {}:{}",
                        section.x(),
                        section.y(),
                        section.z(),
                        problems);
            }
            if (count % 100 == 0) {
                LOGGER.warn("Mesher: {} of {} sections differ", count, total);
            }
        }
        if (total % 1000 == 0) {
            LOGGER.info("Mesher verified {} sections, {} differ", total, differed.get());
        }
    }

    /** The bytes of a face the game writes: all but byte 4 and the last eight. */
    private static final int FACE_KEPT = 0x00FFFFEF;

    /** The bytes of a quad's corner the game writes: its position and texture coordinates. */
    private static final int CORNER_KEPT = 0x000FFFFF;

    /** Whether the bytes {@code kept} marks (bit i, byte i) are the same in both. */
    private static boolean sameBytes(ByteBuffer a, int atA, ByteBuffer b, int atB, int kept) {
        for (int i = 0; i < 32; i++) {
            if ((kept & 1 << i) != 0 && a.get(atA + i) != b.get(atB + i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * A copy of the game's faces (from {@code faces}' position) grouped by facing as Incari's mesher
     * groups them, by the facing of the quad each shows, counting each run into {@code runs}.
     */
    private static ByteBuffer groupedByFacing(ByteBuffer faces, ByteBuffer table, int count, int[] runs) {
        int faceSize = MeshResult.faceBytes();
        int quadSize = MeshResult.quadBytes();
        int corner = quadSize / 4;
        int base = faces.position();
        int[] facing = new int[count];
        for (int f = 0; f < count; f++) {
            int quad = table.position() + faces.getInt(base + f * faceSize + 20) * quadSize;
            facing[f] = Facings.runOf(Facings.of(
                    table.getFloat(quad),
                    table.getFloat(quad + 4),
                    table.getFloat(quad + 8),
                    table.getFloat(quad + corner),
                    table.getFloat(quad + corner + 4),
                    table.getFloat(quad + corner + 8),
                    table.getFloat(quad + 2 * corner),
                    table.getFloat(quad + 2 * corner + 4),
                    table.getFloat(quad + 2 * corner + 8),
                    table.getFloat(quad + 3 * corner),
                    table.getFloat(quad + 3 * corner + 4),
                    table.getFloat(quad + 3 * corner + 8)));
            runs[facing[f]]++;
        }
        int[] next = new int[Facings.COUNT];
        for (int run = 1; run < Facings.COUNT; run++) {
            next[run] = next[run - 1] + runs[run - 1];
        }
        ByteBuffer grouped = ByteBuffer.allocate(count * faceSize).order(ByteOrder.LITTLE_ENDIAN);
        for (int f = 0; f < count; f++) {
            grouped.put(next[facing[f]]++ * faceSize, faces, base + f * faceSize, faceSize);
        }
        return grouped;
    }

    /** A face: its block's offset (packed), color, corners' brightness and light, quad. */
    private static String describeFace(ByteBuffer buffer, int at) {
        return String.format(
                Locale.ROOT,
                "(at %d %d %d rgb #%02x%02x%02x brightness #%08x light #%016x quad %d)",
                buffer.get(at) & 0xFF,
                buffer.get(at + 1) & 0xFF,
                buffer.get(at + 2) & 0xFF,
                buffer.get(at + 5) & 0xFF,
                buffer.get(at + 6) & 0xFF,
                buffer.get(at + 7) & 0xFF,
                buffer.getInt(at + 8),
                buffer.getLong(at + 12),
                buffer.getInt(at + 20));
    }

    /** A quad's corner: position and texture coordinates. */
    private static String describeCorner(ByteBuffer buffer, int at) {
        return String.format(
                Locale.ROOT,
                "(%.5f %.5f %.5f uv %.6f %.6f)",
                buffer.getFloat(at),
                buffer.getFloat(at + 4),
                buffer.getFloat(at + 8),
                buffer.getFloat(at + 12),
                buffer.getFloat(at + 16));
    }

    private static String blockAt(SectionPos section, RenderSectionRegion region, ByteBuffer buffer, int at) {
        // The block's offset in fifteenths, plus 7; a model's own offset is at most a quarter.
        BlockPos pos = new BlockPos(
                section.minBlockX() + Math.round(((buffer.get(at) & 0xFF) - 7) / 15.0F),
                section.minBlockY() + Math.round(((buffer.get(at + 1) & 0xFF) - 7) / 15.0F),
                section.minBlockZ() + Math.round(((buffer.get(at + 2) & 0xFF) - 7) / 15.0F));
        return " near " + pos.toShortString() + " " + region.getBlockState(pos);
    }
}
