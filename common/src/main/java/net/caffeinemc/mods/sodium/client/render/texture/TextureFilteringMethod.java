package net.caffeinemc.mods.sodium.client.render.texture;

public enum TextureFilteringMethod {
    NONE("options.textureFiltering.none"),
    RGSS("options.textureFiltering.rgss");

    private final String translationKey;

    TextureFilteringMethod(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return this.translationKey;
    }
}
