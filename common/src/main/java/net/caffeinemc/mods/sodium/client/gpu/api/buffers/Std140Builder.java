package net.caffeinemc.mods.sodium.client.gpu.api.buffers;

import org.joml.Matrix4fc;
import org.joml.Vector2fc;
import org.joml.Vector2ic;
import org.joml.Vector3fc;
import org.joml.Vector3ic;
import org.joml.Vector4fc;
import org.joml.Vector4ic;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class Std140Builder {
    private final ByteBuffer buffer;
    private final int start;

    private Std140Builder(ByteBuffer buffer) {
        this.buffer = buffer.order(ByteOrder.nativeOrder());
        this.start = buffer.position();
    }

    public static Std140Builder intoBuffer(ByteBuffer buffer) {
        return new Std140Builder(buffer);
    }

    public static Std140Builder onStack(MemoryStack stack, int size) {
        return new Std140Builder(stack.malloc(size));
    }

    public ByteBuffer get() {
        return this.buffer.flip();
    }

    public Std140Builder align(int alignment) {
        int position = this.buffer.position() - this.start;
        int aligned = (position + alignment - 1) & -alignment;
        this.buffer.position(this.start + aligned);
        return this;
    }

    public Std140Builder putFloat(float value) {
        this.align(4);
        this.buffer.putFloat(value);
        return this;
    }

    public Std140Builder putInt(int value) {
        this.align(4);
        this.buffer.putInt(value);
        return this;
    }

    public Std140Builder putVec2(float x, float y) {
        this.align(8);
        this.buffer.putFloat(x);
        this.buffer.putFloat(y);
        return this;
    }

    public Std140Builder putVec2(Vector2fc vec) {
        return this.putVec2(vec.x(), vec.y());
    }

    public Std140Builder putIVec2(int x, int y) {
        this.align(8);
        this.buffer.putInt(x);
        this.buffer.putInt(y);
        return this;
    }

    public Std140Builder putIVec2(Vector2ic vec) {
        return this.putIVec2(vec.x(), vec.y());
    }

    public Std140Builder putVec3(float x, float y, float z) {
        this.align(16);
        this.buffer.putFloat(x);
        this.buffer.putFloat(y);
        this.buffer.putFloat(z);
        return this;
    }

    public Std140Builder putVec3(Vector3fc vec) {
        return this.putVec3(vec.x(), vec.y(), vec.z());
    }

    public Std140Builder putIVec3(int x, int y, int z) {
        this.align(16);
        this.buffer.putInt(x);
        this.buffer.putInt(y);
        this.buffer.putInt(z);
        return this;
    }

    public Std140Builder putIVec3(Vector3ic vec) {
        return this.putIVec3(vec.x(), vec.y(), vec.z());
    }

    public Std140Builder putVec4(float x, float y, float z, float w) {
        this.align(16);
        this.buffer.putFloat(x);
        this.buffer.putFloat(y);
        this.buffer.putFloat(z);
        this.buffer.putFloat(w);
        return this;
    }

    public Std140Builder putVec4(Vector4fc vec) {
        return this.putVec4(vec.x(), vec.y(), vec.z(), vec.w());
    }

    public Std140Builder putIVec4(int x, int y, int z, int w) {
        this.align(16);
        this.buffer.putInt(x);
        this.buffer.putInt(y);
        this.buffer.putInt(z);
        this.buffer.putInt(w);
        return this;
    }

    public Std140Builder putIVec4(Vector4ic vec) {
        return this.putIVec4(vec.x(), vec.y(), vec.z(), vec.w());
    }

    public Std140Builder putMat4f(Matrix4fc mat) {
        this.align(16);
        int position = this.buffer.position();
        mat.get(position, this.buffer);
        this.buffer.position(position + 64);
        return this;
    }
}
