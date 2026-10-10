package net.caffeinemc.mods.sodium.client.config.search;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resource.language.Language;

public abstract class SearchIndex {
    private final Runnable registerCallback;
    private Language builtLanguage;

    SearchIndex(Runnable registerCallback) {
        this.registerCallback = registerCallback;
    }

    public abstract void register(TextSource source);

    abstract void buildIndexInitial();

    abstract void rebuildIndex();

    abstract void invalidateSourcesForRebuild();

    protected abstract SearchQuerySession createQuery();

    public SearchQuerySession startQuery() {
        var currentLanguage = Minecraft.getInstance().getLanguageManager().getLanguage();
        if (this.builtLanguage == null) {
            this.builtLanguage = currentLanguage;
            this.registerCallback.run();
            this.buildIndexInitial();
        } else if (this.builtLanguage != currentLanguage) {
            this.builtLanguage = currentLanguage;
            this.invalidateSourcesForRebuild();
            this.rebuildIndex();
        }

        return this.createQuery();
    }
}
