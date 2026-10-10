package net.caffeinemc.mods.sodium.client.gpu.api.vertex;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class VertexFormat {
    private final List<VertexFormatElement> elements;
    private final int vertexSize;
    private final int stepRate;

    private VertexFormat(List<VertexFormatElement> elements, int vertexSize, int stepRate) {
        this.elements = Collections.unmodifiableList(elements);
        this.vertexSize = vertexSize;
        this.stepRate = stepRate;
    }

    public static Builder builder(int stepRate) {
        return new Builder(stepRate);
    }

    public List<VertexFormatElement> getElements() {
        return this.elements;
    }

    public int getVertexSize() {
        return this.vertexSize;
    }

    public int getStepRate() {
        return this.stepRate;
    }

    public VertexFormatElement getElement(String name) {
        for (VertexFormatElement element : this.elements) {
            if (element.name().equals(name)) {
                return element;
            }
        }

        throw new IllegalArgumentException("No such vertex attribute: " + name);
    }

    public static class Builder {
        private final List<VertexFormatElement> elements = new ArrayList<>();
        private final int stepRate;
        private int offset;

        private Builder(int stepRate) {
            this.stepRate = stepRate;
        }

        public Builder addAttribute(String name, GpuFormat format) {
            this.elements.add(new VertexFormatElement(name, this.elements.size(), format, this.offset));
            this.offset += format.pixelSize();
            return this;
        }

        public Builder padding(int bytes) {
            this.offset += bytes;
            return this;
        }

        public VertexFormat build() {
            return new VertexFormat(new ArrayList<>(this.elements), this.offset, this.stepRate);
        }
    }
}
