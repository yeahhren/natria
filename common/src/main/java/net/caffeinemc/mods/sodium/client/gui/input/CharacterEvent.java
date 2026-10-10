package net.caffeinemc.mods.sodium.client.gui.input;

import net.minecraft.SharedConstants;

public record CharacterEvent(int codepoint, int modifiers) {
    public String codepointAsString() {
        return Character.toString(this.codepoint);
    }

    public boolean isAllowedChatCharacter() {
        return SharedConstants.isValidChatChar((char) this.codepoint);
    }
}
