package net.caffeinemc.mods.sodium.client.render.immediate.model;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.resource.model.BlockElement;
import net.minecraft.client.resource.model.BlockElementFace;
import net.minecraft.client.resource.model.BlockElementTexture;
import net.minecraft.util.math.Direction;
import org.lwjgl.util.vector.Vector3f;

import java.util.BitSet;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;

public class ImprovedItemModelBuilderBase {
    // Offset to apply to the side-quads of item models per overlay layer to prevent z-fighting
    public static final float LAYER_XY_BIAS = 0.005F;

    private static final float MIN_Z = 7.5F;
    private static final float MAX_Z = 8.5F;
    private static final float UV_SHRINK = 0.1F;

    public enum SideDirection {
        UP(Direction.UP, 0, -1),
        DOWN(Direction.DOWN, 0, 1),
        LEFT(Direction.EAST, -1, 0),
        RIGHT(Direction.WEST, 1, 0);

        private final Direction direction;
        private final int offsetX;
        private final int offsetY;

        SideDirection(Direction direction, int offsetX, int offsetY) {
            this.direction = direction;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

        public Direction getDirection() {
            return this.direction;
        }

        public boolean isHorizontal() {
            return this == DOWN || this == UP;
        }
    }

    private static boolean isTransparent(TextureAtlasSprite sprite, int frame, int x, int y, int width, int height) {
        return x < 0 || y < 0 || x >= width || y >= height || (sprite.getFrame(frame)[0][y * width + x] >> 24 & 0xFF) == 0;
    }

    public static Collection<SideFace> buildSideFaces(TextureAtlasSprite sprite) {
        var width = sprite.getWidth();
        var height = sprite.getHeight();
        var storage = new FaceStorage();

        // For each pixel in each frame, attempts to insert side faces of the pixel into the face storage.
        // All frames are included to avoid missing sides on animated textures with inconsistent shapes.
        for (int frame = 0; frame < sprite.getFrameCount(); frame++) {
            for (var pixelY = 0; pixelY < height; pixelY++) {
                for (var pixelX = 0; pixelX < width; pixelX++) {
                    storage.tryInsertPixel(
                            sprite,
                            frame,
                            pixelX,
                            pixelY,
                            width,
                            height
                    );
                }
            }
        }

        // Merge stored side faces.
        return storage.buildSideFaces();
    }

    /*Coordinates of the sprite:

    (0,0) ------ (width, 0)
      |
      |
      |
    (0, height)

    For SideDirection.UP/DOWN (plane horizontal)

       min(x) max(x)
         |      |
    +-----------+----+--
    |    |      |    ||\                                        ||
    |    |      |    || anchor(y)                               || Plane normal is vertical, parallel to the direction
    |    |      |    ||/                                        || vector of UP/DOWN.
    +----A------B----+-- <-- plane of anchor y                  \/
    +----------------+-- <-- plane of anchor y + v (v > 0)
    +----------------+
    So:
    The coordinate of the start point of the quad (A) is (min, anchor).
    The coordinate of the end point of the quad (B) is (max, anchor).
    Side quad AB is on the plane of anchor y.

    For SideDirection.LEFT/RIGHT (plane vertical):

    anchor(x)
    /     \
    |<--->|
    +-----+---+------+
    |     |   |      |
    |     A----------+-- min(y)   Plane normal is horizontal, parallel to the direction vector of LEFT/RIGHT.
    |     |   |      |               ----->
    |     B----------+-- max(y)
    |     |   |      |
    +-----+---+------+
          ^   ^
          |   plane of anchor x + v (v > 0)
    plane of anchor x
    So:
    The coordinate of the start point of the quad (A) is (anchor, min).
    The coordinate of the end point of the quad (B) is (anchor, max).
    Side quad AB is on the plane of anchor x.*/

    // Stores the side faces using BitSet maps. Each direction has its own map to avoid performance overhead of
    // enumerating all faces from different directions together.
    // Each map contains bit sets that represent "planes" of anchors in the same direction.
    // The bits in the bit set indicate which parts of the plane have per-pixel side quads.
    public record FaceStorage(
            Int2ObjectMap<BitSet> up,
            Int2ObjectMap<BitSet> down,
            Int2ObjectMap<BitSet> left,
            Int2ObjectMap<BitSet> right
    ) {
        public FaceStorage() {
            this(
                    new Int2ObjectOpenHashMap<>(),
                    new Int2ObjectOpenHashMap<>(),
                    new Int2ObjectOpenHashMap<>(),
                    new Int2ObjectOpenHashMap<>()
            );
        }

        public void tryInsertPixel(
                TextureAtlasSprite sprite,
                int frame,
                int pixelX,
                int pixelY,
                int width,
                int height
        ) {
            // If the pixel is transparent, any side quads would also be invisible.
            // Skip the transparent pixel to avoid generating redundant invisible quad faces.
            var opaque = !isTransparent(
                    sprite,
                    frame,
                    pixelX,
                    pixelY,
                    width,
                    height
            );

            if (opaque) {
                // Try insert per-pixel side quads for each side of the pixel.
                tryInsertFace(this.up, SideDirection.UP, sprite, frame, pixelX, pixelY, width, height);
                tryInsertFace(this.down, SideDirection.DOWN, sprite, frame, pixelX, pixelY, width, height);
                tryInsertFace(this.left, SideDirection.LEFT, sprite, frame, pixelX, pixelY, width, height);
                tryInsertFace(this.right, SideDirection.RIGHT, sprite, frame, pixelX, pixelY, width, height);
            }
        }

        public List<SideFace> buildSideFaces() {
            var output = new ReferenceArrayList<SideFace>();

            // Merges and collects all faces from different directions.
            buildMergedFaces(output, this.up, SideDirection.UP);
            buildMergedFaces(output, this.down, SideDirection.DOWN);
            buildMergedFaces(output, this.left, SideDirection.LEFT);
            buildMergedFaces(output, this.right, SideDirection.RIGHT);

            return output;
        }

        private static void tryInsertFace(
                Int2ObjectMap<BitSet> storage,
                SideDirection faceFacing,
                TextureAtlasSprite sprite,
                int frame,
                int pixelX,
                int pixelY,
                int width,
                int height
        ) {
            // Check if the neighbor pixel in the corresponding direction is transparent.
            var neighborTransparent = isTransparent(
                    sprite,
                    frame,
                    pixelX + faceFacing.offsetX,
                    pixelY + faceFacing.offsetY,
                    width,
                    height
            );

            // Only insert a per-pixel side quad if the side face is exposed (not blocked by opaque neighbors).
            if (neighborTransparent) {
                // Calculate the anchor and the pixel-level offset on the plane of the anchor,
                var anchor = faceFacing.isHorizontal() ? pixelY : pixelX;
                var offset = faceFacing.isHorizontal() ? pixelX : pixelY;

                // Mark the corresponding part of the plane of given anchor as occupied.
                storage.computeIfAbsent(anchor, _ -> new BitSet()).set(offset);
            }
        }

        /*
          <--merged-->    <-----merged----->
        001111111111110000111111111111111111
          ^           ^
          |           |
        min = ?     max = index - 1 = 14 - 1 = 13
        accum = 0   accum = 12
                    min = index - accum = 14 - 12 = 2
        SideFace(facing, anchor, min=2, max=13)
         */
        private static void buildMergedFaces(
                Collection<SideFace> faceOutput,
                Int2ObjectMap<BitSet> storage,
                SideDirection faceFacing
        ) {
            // Merge all planes (anchors) in the map.
            for (int anchor : storage.keySet()) {
                var faces = storage.get(anchor); // Get the plane bit set.
                var accum = 0; // Initialize the merge accumulation counter.

                // For all bits in the plane, scan the occupied bits (per-pixel side quads) and merge consecutive bits
                // into segments as SideFace.
                // The scan starts from the position (index) of the first per-pixel side quad (first set bit) to the
                // last per-pixel side quad (highest set bit).
                // The scan runs to faces.length() + 1 is to ensure that the final accumulated segment is also emitted,
                // since the bit immediately after the highest set bit is always clear.
                for (var index = faces.nextSetBit(0); index < faces.length() + 1; index++) {
                    if (faces.get(index)) {
                        // The bit is set, accumulate the length of the segment.
                        accum++;
                    } else {
                        // The bit is clear, meaning that the previous consecutive segment has ended, or a new segment
                        // has not started yet.
                        // If we do have a previously accumulated segment,
                        if (accum > 0) {
                            // Pop the segment out to the faceOutput as a merged SideFace.
                            faceOutput.add(new SideFace(
                                    faceFacing,
                                    index - accum,
                                    index - 1,
                                    anchor
                            ));
                        }

                        // Reset the accumulation counter for new segments.
                        accum = 0;
                    }
                }
            }
        }
    }

    public record SideFace(
            SideDirection facing,
            int min,
            int max,
            int anchor
    ) {

    }

    public static List<BlockElement> buildSideElements(TextureAtlasSprite sprite, String key, int layer) {
        var elements = new ReferenceArrayList<BlockElement>();

        var xScale = 16.0F / sprite.getWidth();
        var yScale = 16.0F / sprite.getHeight();

        var layerBias = layer * ImprovedItemModelBuilderBase.LAYER_XY_BIAS;

        for (ImprovedItemModelBuilderBase.SideFace sideFace : ImprovedItemModelBuilderBase.buildSideFaces(sprite)) {
            var faceFacing = sideFace.facing();
            var faceAnchor = sideFace.anchor();
            var faceMin = sideFace.min();
            var faceMax = sideFace.max();

            // Calculate the start coordinate and length of the side quad using the side face properties, as described
            // in the diagram in FaceStorage.
            float minX = faceFacing.isHorizontal() ? faceMin : faceAnchor;
            float minY = faceFacing.isHorizontal() ? faceAnchor : faceMin;
            float length = faceMax - faceMin + 1.0F;

            var u0 = 0.0F;
            var v0 = 0.0F;

            var u1 = 0.0F;
            var v1 = 0.0F;

            if (faceFacing.isHorizontal()) {
                u0 = minX;
                v0 = minY + UV_SHRINK;
                u1 = minX + length;
                v1 = minY + 1.0F - UV_SHRINK;
            } else {
                u0 = minX + UV_SHRINK;
                v0 = minY + length;
                u1 = minX + 1.0F - UV_SHRINK;
                v1 = minY;
            }

            var fromX = minX;
            var fromY = minY;
            var toX = minX;
            var toY = minY;

            switch (faceFacing) {
                case UP -> {
                    toX = minX + length;
                }
                case LEFT -> {
                    toY = minY + length;
                }
                case DOWN -> {
                    fromY = minY + 1.0F;
                    toY = minY + 1.0F;
                    toX = minX + length;
                }
                case RIGHT -> {
                    fromX = minX + 1.0F;
                    toX = minX + 1.0F;
                    toY = minY + length;
                }
            }

            fromX *= xScale;
            fromY *= yScale;
            toX *= xScale;
            toY *= yScale;

            fromY = 16.0F - fromY;
            toY = 16.0F - toY;

            // Offset side quads along their normals to prevent z-fighting
            // and expand them to cover the geometry without gaps.
            switch (faceFacing) {
                case RIGHT -> {
                    fromY += layerBias;
                    toY -= layerBias;
                    fromX = toX = toX + layerBias;
                }
                case DOWN -> {
                    fromX -= layerBias;
                    toX += layerBias;
                    fromY = toY = toY - layerBias;
                }
                case LEFT -> {
                    fromY += layerBias;
                    toY -= layerBias;
                    fromX = toX = fromX - layerBias;
                }
                case UP -> {
                    fromX -= layerBias;
                    toX += layerBias;
                    fromY = toY = fromY + layerBias;
                }
            }

            var faces = new EnumMap<Direction, BlockElementFace>(Direction.class);
            faces.put(faceFacing.getDirection(), new BlockElementFace(null, layer, key,
                    new BlockElementTexture(new float[] { u0 * xScale, v0 * yScale, u1 * xScale, v1 * yScale }, 0)));

            elements.add(new BlockElement(new Vector3f(fromX, fromY, MIN_Z), new Vector3f(toX, toY, MAX_Z), faces, null, true));
        }

        return elements;
    }
}
