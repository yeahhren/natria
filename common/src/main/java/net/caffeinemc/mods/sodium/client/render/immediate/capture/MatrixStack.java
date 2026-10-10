package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import org.joml.Matrix4f;

import java.nio.FloatBuffer;

public class MatrixStack {
    private static int nextVersion = 1;

    private Matrix4f[] stack;
    private int depth;
    private int version;
    private boolean glDirty;

    public MatrixStack(int capacity) {
        this.stack = new Matrix4f[capacity];

        for (int i = 0; i < capacity; i++) {
            this.stack[i] = new Matrix4f();
        }

        this.version = nextVersion++;
    }

    public Matrix4f top() {
        return this.stack[this.depth];
    }

    public int depth() {
        return this.depth;
    }

    public Matrix4f level(int index) {
        return this.stack[index];
    }

    public int version() {
        return this.version;
    }

    public boolean isGlDirty() {
        return this.glDirty;
    }

    public void markGlClean() {
        this.glDirty = false;
    }

    private void changed() {
        this.version = nextVersion++;
        this.glDirty = true;
    }

    public void reset(FloatBuffer values) {
        this.depth = 0;
        this.stack[0].set(values);
        this.version = nextVersion++;
        this.glDirty = false;
    }

    public void push() {
        if (this.depth + 1 >= this.stack.length) {
            Matrix4f[] grown = new Matrix4f[this.stack.length * 2];
            System.arraycopy(this.stack, 0, grown, 0, this.stack.length);

            for (int i = this.stack.length; i < grown.length; i++) {
                grown[i] = new Matrix4f();
            }

            this.stack = grown;
        }

        this.stack[this.depth + 1].set(this.stack[this.depth]);
        this.depth++;
    }

    public boolean pop() {
        if (this.depth == 0) {
            return false;
        }

        this.depth--;
        this.changed();

        return true;
    }

    public void loadIdentity() {
        this.top().identity();
        this.changed();
    }

    public void load(FloatBuffer values) {
        this.top().set(values);
        this.changed();
    }

    public void multiply(FloatBuffer values) {
        Matrix4f other = new Matrix4f().set(values);
        this.top().mul(other);
        this.changed();
    }

    public void translate(float x, float y, float z) {
        this.top().translate(x, y, z);
        this.changed();
    }

    public void scale(float x, float y, float z) {
        this.top().scale(x, y, z);
        this.changed();
    }

    public void rotate(float degrees, float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);

        if (length == 0.0F) {
            return;
        }

        this.top().rotate((float) Math.toRadians(degrees), x / length, y / length, z / length);
        this.changed();
    }

    public void ortho(double left, double right, double bottom, double top, double near, double far) {
        this.top().ortho((float) left, (float) right, (float) bottom, (float) top, (float) near, (float) far);
        this.changed();
    }

    public void perspective(float fovY, float aspect, float near, float far) {
        this.top().perspective((float) Math.toRadians(fovY), aspect, near, far);
        this.changed();
    }
}
