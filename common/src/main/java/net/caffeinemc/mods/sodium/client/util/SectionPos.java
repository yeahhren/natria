package net.caffeinemc.mods.sodium.client.util;

import net.minecraft.util.math.BlockPos;

public class SectionPos {
    public static final int SECTION_BITS = 4;
    public static final int SECTION_SIZE = 16;
    public static final int SECTION_MASK = 15;

    private static final int PACKED_X_LENGTH = 22;
    private static final int PACKED_Z_LENGTH = 22;
    private static final int PACKED_Y_LENGTH = 20;
    private static final long PACKED_X_MASK = (1L << PACKED_X_LENGTH) - 1L;
    private static final long PACKED_Y_MASK = (1L << PACKED_Y_LENGTH) - 1L;
    private static final long PACKED_Z_MASK = (1L << PACKED_Z_LENGTH) - 1L;
    private static final int Y_OFFSET = 0;
    private static final int Z_OFFSET = PACKED_Y_LENGTH;
    private static final int X_OFFSET = PACKED_Y_LENGTH + PACKED_Z_LENGTH;

    private final int x;
    private final int y;
    private final int z;

    private SectionPos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static SectionPos of(int x, int y, int z) {
        return new SectionPos(x, y, z);
    }

    public static SectionPos of(BlockPos pos) {
        return new SectionPos(blockToSectionCoord(pos.getX()), blockToSectionCoord(pos.getY()), blockToSectionCoord(pos.getZ()));
    }

    public static SectionPos of(long packed) {
        return new SectionPos(x(packed), y(packed), z(packed));
    }

    public static int posToSectionCoord(double pos) {
        return blockToSectionCoord((int) Math.floor(pos));
    }

    public static int blockToSectionCoord(int blockCoord) {
        return blockCoord >> SECTION_BITS;
    }

    public static int blockToSectionCoord(double coord) {
        return ((int) Math.floor(coord)) >> SECTION_BITS;
    }

    public static int sectionRelative(int blockCoord) {
        return blockCoord & SECTION_MASK;
    }

    public static int sectionToBlockCoord(int sectionCoord) {
        return sectionCoord << SECTION_BITS;
    }

    public static int sectionToBlockCoord(int sectionCoord, int offset) {
        return (sectionCoord << SECTION_BITS) + offset;
    }

    public static int x(long packed) {
        return (int) (packed << (64 - X_OFFSET - PACKED_X_LENGTH) >> (64 - PACKED_X_LENGTH));
    }

    public static int y(long packed) {
        return (int) (packed << (64 - Y_OFFSET - PACKED_Y_LENGTH) >> (64 - PACKED_Y_LENGTH));
    }

    public static int z(long packed) {
        return (int) (packed << (64 - Z_OFFSET - PACKED_Z_LENGTH) >> (64 - PACKED_Z_LENGTH));
    }

    public static long asLong(int x, int y, int z) {
        long packed = 0L;
        packed |= ((long) x & PACKED_X_MASK) << X_OFFSET;
        packed |= ((long) y & PACKED_Y_MASK) << Y_OFFSET;
        packed |= ((long) z & PACKED_Z_MASK) << Z_OFFSET;
        return packed;
    }

    public static long asLong(BlockPos pos) {
        return asLong(blockToSectionCoord(pos.getX()), blockToSectionCoord(pos.getY()), blockToSectionCoord(pos.getZ()));
    }

    public static long offset(long packed, int dx, int dy, int dz) {
        return asLong(x(packed) + dx, y(packed) + dy, z(packed) + dz);
    }

    public int getX() {
        return this.x;
    }

    public int getY() {
        return this.y;
    }

    public int getZ() {
        return this.z;
    }

    public int x() {
        return this.x;
    }

    public int y() {
        return this.y;
    }

    public int z() {
        return this.z;
    }

    public int minBlockX() {
        return this.x << SECTION_BITS;
    }

    public int minBlockY() {
        return this.y << SECTION_BITS;
    }

    public int minBlockZ() {
        return this.z << SECTION_BITS;
    }

    public int maxBlockX() {
        return (this.x << SECTION_BITS) + SECTION_MASK;
    }

    public int maxBlockY() {
        return (this.y << SECTION_BITS) + SECTION_MASK;
    }

    public int maxBlockZ() {
        return (this.z << SECTION_BITS) + SECTION_MASK;
    }

    public BlockPos origin() {
        return new BlockPos(this.minBlockX(), this.minBlockY(), this.minBlockZ());
    }

    public BlockPos center() {
        return new BlockPos(this.minBlockX() + 8, this.minBlockY() + 8, this.minBlockZ() + 8);
    }

    public long asLong() {
        return asLong(this.x, this.y, this.z);
    }

    public SectionPos offset(int dx, int dy, int dz) {
        return new SectionPos(this.x + dx, this.y + dy, this.z + dz);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        return o instanceof SectionPos other && this.x == other.x && this.y == other.y && this.z == other.z;
    }

    @Override
    public int hashCode() {
        return (this.y + this.z * 31) * 31 + this.x;
    }

    @Override
    public String toString() {
        return "SectionPos{x=" + this.x + ", y=" + this.y + ", z=" + this.z + "}";
    }
}
