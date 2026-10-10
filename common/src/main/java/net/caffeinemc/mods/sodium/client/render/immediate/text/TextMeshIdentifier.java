package net.caffeinemc.mods.sodium.client.render.immediate.text;

public class TextMeshIdentifier {
    String text;
    int color;
    int flags;
    private int hash;

    public TextMeshIdentifier set(String text, int color, boolean shadow, boolean unicode, boolean bidirectional) {
        this.text = text;
        this.color = color;
        this.flags = (shadow ? 1 : 0) | (unicode ? 2 : 0) | (bidirectional ? 4 : 0);
        this.hash = (text.hashCode() * 31 + color) * 31 + this.flags;
        return this;
    }

    public TextMeshIdentifier copy() {
        TextMeshIdentifier key = new TextMeshIdentifier();
        key.text = this.text;
        key.color = this.color;
        key.flags = this.flags;
        key.hash = this.hash;
        return key;
    }

    @Override
    public int hashCode() {
        return this.hash;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof TextMeshIdentifier other && this.color == other.color && this.flags == other.flags && this.text.equals(other.text);
    }
}
