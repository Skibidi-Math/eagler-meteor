package incari.mesher;

import java.util.Arrays;

/**
 * 26.4's section format, which the terrain shader pulls by vertex id: a layer is its faces, then
 * the table of the distinct quads they show. Little-endian throughout, as the game writes it.
 *
 * <p>A face, {@link #FACE_BYTES}: where its block sits in the section as three bytes (x, y and z,
 * each in fifteenths of a block, {@link #packPosition}) and a zero byte; a byte the game leaves as it
 * was; the color's red, green and blue; the four corners' brightness, a byte each; their light, two
 * bytes each (block light, then sky light, sixteen to a level); the quad's index in the table; and
 * eight bytes the game leaves as they were. A quad, {@link #QUAD_BYTES}: per corner its position in
 * the block as three floats and its texture coordinates as the game packs them (u's bits low, v's
 * high), then twelve bytes left as they were. The mesher writes zeros where the game leaves bytes.
 *
 * <p>Each layer's table is in the order its quads were first written. A model quad is the same quad
 * wherever it's written (the tables' id, as the game's builder knows it by identity); a fluid's,
 * made for each face, is the same as an earlier one with the same corners, coordinates and direction.
 *
 * <p>Worker-side, no game objects. Hot path: nothing allocated once the arrays have grown.
 */
final class Faces {

    static final int FACE_BYTES = 32;
    static final int CORNER_BYTES = 32;
    static final int QUAD_BYTES = 4 * CORNER_BYTES;

    static final int FACE_COLOR = 5;
    static final int FACE_BRIGHTNESS = 8;
    static final int FACE_LIGHT = 12;
    static final int FACE_QUAD = 20;

    private Faces() {}

    /** A block offset as the game packs it: the nearest fifteenth, plus 7, in a byte. */
    static int packPosition(float value) {
        return Math.round(value * 15.0F) + 7 & 0xFF;
    }

    /** The offset a packed byte stands for, as the game's sorting reads it back. */
    static float unpackPosition(int packed) {
        return ((packed & 0xFF) - 7) / 15.0F;
    }

    /** A corner's light coordinates as the face keeps them: the block byte, then the sky byte. */
    static int packLight(int lightCoords) {
        return ((lightCoords & 0xFF) | (lightCoords >>> 8 & 0xFF00)) & 0xFFFF;
    }

    /**
     * Writes a face.
     *
     * @param color ARGB; its alpha isn't kept
     * @param brightness the four corners' brightness, a byte each from corner 0 up
     * @param light0 corner 0's light coordinates, and so on
     */
    static void putFace(
            Bytes.Out out,
            float x,
            float y,
            float z,
            int color,
            int brightness,
            int light0,
            int light1,
            int light2,
            int light3,
            int quad) {
        int at = out.reserve(FACE_BYTES);
        byte[] data = out.array();
        Arrays.fill(data, at, at + FACE_BYTES, (byte) 0);
        data[at] = (byte) packPosition(x);
        data[at + 1] = (byte) packPosition(y);
        data[at + 2] = (byte) packPosition(z);
        data[at + FACE_COLOR] = (byte) (color >> 16);
        data[at + FACE_COLOR + 1] = (byte) (color >> 8);
        data[at + FACE_COLOR + 2] = (byte) color;
        Bytes.putIntAt(data, at + FACE_BRIGHTNESS, brightness);
        Bytes.putIntAt(data, at + FACE_LIGHT, packLight(light0) | packLight(light1) << 16);
        Bytes.putIntAt(data, at + FACE_LIGHT + 4, packLight(light2) | packLight(light3) << 16);
        Bytes.putIntAt(data, at + FACE_QUAD, quad);
    }

    /**
     * A layer's table of distinct quads, and the lookups that find a quad already in it: by the
     * tables' id for model quads, by value for quads made per face.
     */
    static final class QuadTable {

        final Bytes.Out bytes = new Bytes.Out(16 * 1024);
        int count;

        /** Per model quad id: its index here, valid where its stamp is this mesh's. */
        private int[] modelIndex = new int[0];

        private int[] modelStamp = new int[0];
        private int stamp;

        /** Quads made per face, by value: an open-addressed table of their indices plus one. */
        private int[] valueSlots = new int[256];

        private int values;
        /** Per table index: the hash of a quad made per face (0 for model quads). */
        private int[] hashes = new int[256];
        /** Per table index: a quad made per face's direction, or -1 for model quads. */
        private byte[] directions = new byte[256];

        void clear(int modelQuads) {
            bytes.clear();
            count = 0;
            if (modelStamp.length < modelQuads) {
                modelIndex = new int[modelQuads];
                modelStamp = new int[modelQuads];
                stamp = 0;
            }
            if (++stamp == 0) {
                Arrays.fill(modelStamp, 0);
                stamp = 1;
            }
            if (values > 0) {
                Arrays.fill(valueSlots, 0);
                values = 0;
            }
        }

        /** The index of model quad {@code q}, added from the tables' corners if it's new. */
        int model(int q, float[] positions, float[] uvs) {
            if (modelStamp[q] == stamp) {
                return modelIndex[q];
            }
            modelStamp[q] = stamp;
            int index = add(positions, q * 12, uvs, q * 8, -1, 0);
            modelIndex[q] = index;
            return index;
        }

        /**
         * The index of a quad made for a face, added if no equal one is here yet.
         *
         * @param positions four corners' x y z from {@code at * 12}
         * @param uvs four corners' u v from {@code at * 8}
         */
        int value(float[] positions, float[] uvs, int at, int direction) {
            int hash = direction;
            for (int i = 0; i < 12; i++) {
                hash = hash * 31 + Float.floatToIntBits(positions[at * 12 + i]);
            }
            for (int i = 0; i < 8; i++) {
                hash = hash * 31 + Float.floatToIntBits(uvs[at * 8 + i]);
            }
            hash ^= hash >>> 16;
            int mask = valueSlots.length - 1;
            int slot = hash & mask;
            while (valueSlots[slot] != 0) {
                int index = valueSlots[slot] - 1;
                if (hashes[index] == hash && directions[index] == direction && equal(index, positions, uvs, at)) {
                    return index;
                }
                slot = slot + 1 & mask;
            }
            int index = add(positions, at * 12, uvs, at * 8, direction, hash);
            valueSlots[slot] = index + 1;
            if (++values * 2 > valueSlots.length) {
                rehash();
            }
            return index;
        }

        private int add(float[] positions, int p, float[] uvs, int u, int direction, int hash) {
            int index = count++;
            if (index == hashes.length) {
                hashes = Arrays.copyOf(hashes, index * 2);
                directions = Arrays.copyOf(directions, index * 2);
            }
            hashes[index] = hash;
            directions[index] = (byte) direction;
            int at = bytes.reserve(QUAD_BYTES);
            byte[] data = bytes.array();
            Arrays.fill(data, at, at + QUAD_BYTES, (byte) 0);
            for (int corner = 0; corner < 4; corner++) {
                int c = at + corner * CORNER_BYTES;
                Bytes.putFloatAt(data, c, positions[p + corner * 3]);
                Bytes.putFloatAt(data, c + 4, positions[p + corner * 3 + 1]);
                Bytes.putFloatAt(data, c + 8, positions[p + corner * 3 + 2]);
                Bytes.putIntAt(data, c + 12, Float.floatToIntBits(uvs[u + corner * 2]));
                Bytes.putIntAt(data, c + 16, Float.floatToIntBits(uvs[u + corner * 2 + 1]));
            }
            return index;
        }

        /** Whether table entry {@code index} holds exactly these corners and coordinates. */
        private boolean equal(int index, float[] positions, float[] uvs, int at) {
            byte[] data = bytes.array();
            int base = index * QUAD_BYTES;
            for (int corner = 0; corner < 4; corner++) {
                int c = base + corner * CORNER_BYTES;
                for (int axis = 0; axis < 3; axis++) {
                    if (Bytes.intAt(data, c + axis * 4)
                            != Float.floatToIntBits(positions[at * 12 + corner * 3 + axis])) {
                        return false;
                    }
                }
                if (Bytes.intAt(data, c + 12) != Float.floatToIntBits(uvs[at * 8 + corner * 2])
                        || Bytes.intAt(data, c + 16) != Float.floatToIntBits(uvs[at * 8 + corner * 2 + 1])) {
                    return false;
                }
            }
            return true;
        }

        private void rehash() {
            int[] grown = new int[valueSlots.length * 2];
            int mask = grown.length - 1;
            for (int entry : valueSlots) {
                if (entry != 0) {
                    int slot = hashes[entry - 1] & mask;
                    while (grown[slot] != 0) {
                        slot = slot + 1 & mask;
                    }
                    grown[slot] = entry;
                }
            }
            valueSlots = grown;
        }

        /** Corner {@code corner}'s position on {@code axis} (x 0, y 1, z 2) of table entry {@code index}. */
        float position(int index, int corner, int axis) {
            return Float.intBitsToFloat(
                    Bytes.intAt(bytes.array(), index * QUAD_BYTES + corner * CORNER_BYTES + axis * 4));
        }
    }
}
