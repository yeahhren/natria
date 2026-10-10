package net.caffeinemc.mods.sodium.client.render.immediate.text;

public interface BatchedTextRenderer {
    void sodium$beginDeferred();

    void sodium$endDeferred();

    void sodium$flush();

    TextMesh sodium$layout(String text);
}
