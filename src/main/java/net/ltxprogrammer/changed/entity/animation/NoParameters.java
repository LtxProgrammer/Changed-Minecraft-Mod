package net.ltxprogrammer.changed.entity.animation;

import com.mojang.serialization.Codec;

public enum NoParameters implements AnimationParameters {
    INSTANCE;

    public static Codec<NoParameters> CODEC = Codec.unit(() -> INSTANCE);

    @Override
    public AnimationAssociation.Match matchesAssociation(AnimationAssociation animationSetup) {
        return AnimationAssociation.Match.DEFAULT;
    }
}
