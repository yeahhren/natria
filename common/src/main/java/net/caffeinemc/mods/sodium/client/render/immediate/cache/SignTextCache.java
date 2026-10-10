package net.caffeinemc.mods.sodium.client.render.immediate.cache;

import net.caffeinemc.mods.sodium.client.render.immediate.text.TextLayouts;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

// Apparently, sign text are slow
// This should help with it
// Mainly useful in hypixel housing
public class SignTextCache {
    private final Text[] sources;
    private final List<Text>[] wrapped;
    private final String[] formatted;
    private final int[] widths;
    private int generation = -1;

    @SuppressWarnings("unchecked")
    public SignTextCache(int lines) {
        this.sources = new Text[lines];
        this.wrapped = new List[lines];
        this.formatted = new String[lines];
        this.widths = new int[lines];
    }

    private void validate() {
        int current = TextLayouts.generation();

        if (this.generation != current) {
            this.generation = current;
            Arrays.fill(this.sources, null);
            Arrays.fill(this.wrapped, null);
            Arrays.fill(this.formatted, null);
        }
    }

    public List<Text> getWrapped(int line, Text source) {
        this.validate();

        if (line < 0 || line >= this.sources.length || this.sources[line] != source) {
            return null;
        }

        return this.wrapped[line];
    }

    public void putWrapped(int line, Text source, List<Text> wrapped) {
        if (line < 0 || line >= this.sources.length) {
            return;
        }

        this.sources[line] = source;
        this.wrapped[line] = wrapped;
        this.formatted[line] = null;
    }

    public String getFormatted(Text text) {
        for (int i = 0; i < this.wrapped.length; i++) {
            List<Text> list = this.wrapped[i];

            if (list != null && !list.isEmpty() && list.getFirst() == text) {
                String value = this.formatted[i];

                if (value == null) {
                    value = text.getFormattedString();
                    this.formatted[i] = value;
                    this.widths[i] = -1;
                }

                return value;
            }
        }

        return null;
    }

    public int getWidth(String text) {
        for (int i = 0; i < this.formatted.length; i++) {
            if (Objects.equals(this.formatted[i], text)) {
                return this.widths[i];
            }
        }

        return Integer.MIN_VALUE;
    }

    public void putWidth(String text, int width) {
        for (int i = 0; i < this.formatted.length; i++) {
            if (Objects.equals(this.formatted[i], text)) {
                this.widths[i] = width;
                return;
            }
        }
    }
}
