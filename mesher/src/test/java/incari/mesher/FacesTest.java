package incari.mesher;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.jupiter.api.Test;

/** 26.4's section format as {@link Faces} writes it: faces, and quad tables in first-seen order. */
class FacesTest {

    @Test
    void blockOffsetsAreFifteenthsPlusSeven() {
        assertThat(Faces.packPosition(0.0F)).isEqualTo(7);
        assertThat(Faces.packPosition(15.0F)).isEqualTo(232);
        // A plant's offset, a quarter block back: the nearest fifteenth.
        assertThat(Faces.packPosition(3.75F)).isEqualTo(63);
        assertThat(Faces.packPosition(-0.25F)).isEqualTo(3);
        assertThat(Faces.unpackPosition(Faces.packPosition(4.0F))).isEqualTo(4.0F);
    }

    @Test
    void aFaceIsLaidOutAsTheGameWritesIt() {
        Bytes.Out out = new Bytes.Out(64);
        Faces.putFace(out, 1.0F, 2.0F, 3.0F, 0xFF102030, 0x04030201, 0xF000A0, 0x500010, 0, 0xF000F0, 9);
        assertThat(out.size()).isEqualTo(32);
        ByteBuffer face = ByteBuffer.wrap(out.array(), 0, 32).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(face.getInt(0)).isEqualTo(22 | 37 << 8 | 52 << 16);
        // Red, green, blue from byte 5 (the game's ABGR int there, its alpha overwritten).
        assertThat(face.get(5)).isEqualTo((byte) 0x10);
        assertThat(face.get(6)).isEqualTo((byte) 0x20);
        assertThat(face.get(7)).isEqualTo((byte) 0x30);
        assertThat(face.getInt(8)).isEqualTo(0x04030201);
        // Each corner's light: block byte, then sky byte.
        assertThat(face.getShort(12) & 0xFFFF).isEqualTo(0xF0A0);
        assertThat(face.getShort(14) & 0xFFFF).isEqualTo(0x5010);
        assertThat(face.getShort(16) & 0xFFFF).isZero();
        assertThat(face.getShort(18) & 0xFFFF).isEqualTo(0xF0F0);
        assertThat(face.getInt(20)).isEqualTo(9);
    }

    @Test
    void modelQuadsByIdAndMadeQuadsByValueInFirstSeenOrder() {
        Faces.QuadTable table = new Faces.QuadTable();
        table.clear(4);
        float[] modelPositions = new float[4 * 12];
        float[] modelUvs = new float[4 * 8];
        modelPositions[2 * 12] = 0.5F;
        float[] made = {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0};
        float[] madeUvs = {0, 0, 0, 1, 1, 1, 1, 0};

        assertThat(table.model(2, modelPositions, modelUvs)).isZero();
        assertThat(table.value(made, madeUvs, 0, Dirs.UP)).isEqualTo(1);
        assertThat(table.model(3, modelPositions, modelUvs)).isEqualTo(2);
        assertThat(table.model(2, modelPositions, modelUvs)).isZero();
        // An equal quad made again is the same entry; the same corners facing the other way aren't.
        assertThat(table.value(made.clone(), madeUvs.clone(), 0, Dirs.UP)).isEqualTo(1);
        assertThat(table.value(made, madeUvs, 0, Dirs.DOWN)).isEqualTo(3);
        float[] lower = made.clone();
        lower[1] = 0.875F;
        assertThat(table.value(lower, madeUvs, 0, Dirs.UP)).isEqualTo(4);
        assertThat(table.count).isEqualTo(5);
        assertThat(table.position(0, 0, 0)).isEqualTo(0.5F);
        assertThat(table.position(4, 0, 1)).isEqualTo(0.875F);

        // A new mesh starts an empty table, however many quads the last one held.
        table.clear(4);
        assertThat(table.model(3, modelPositions, modelUvs)).isZero();
        assertThat(table.value(made, madeUvs, 0, Dirs.UP)).isEqualTo(1);
    }

    @Test
    void manyMadeQuadsStayDistinct() {
        Faces.QuadTable table = new Faces.QuadTable();
        table.clear(0);
        float[] positions = new float[12];
        float[] uvs = new float[8];
        for (int i = 0; i < 2000; i++) {
            positions[1] = i / 2000.0F;
            assertThat(table.value(positions, uvs, 0, Dirs.UP)).isEqualTo(i);
        }
        for (int i = 0; i < 2000; i += 7) {
            positions[1] = i / 2000.0F;
            assertThat(table.value(positions, uvs, 0, Dirs.UP)).isEqualTo(i);
        }
        assertThat(table.bytes.size()).isEqualTo(2000 * Faces.QUAD_BYTES);
    }
}
