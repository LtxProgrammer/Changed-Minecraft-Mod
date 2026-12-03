package net.ltxprogrammer.changed.client;

import net.ltxprogrammer.changed.client.renderer.layers.CustomEyesLayer;
import net.ltxprogrammer.changed.util.Color3;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public interface RenderColorData {
    Color3 getColor();

    float getAlpha();

    RenderType getRenderType(ResourceLocation texture);

    static RenderColorData ofColor(Color3 color) {
        return new RenderColorData() {
            @Override
            public Color3 getColor() {
                return color;
            }

            @Override
            public float getAlpha() {
                return 1;
            }

            @Override
            public RenderType getRenderType(ResourceLocation texture) {
                return RenderType.entityCutout(texture);
            }
        };
    }

    static RenderColorData ofTranslucentColor(Color3 color, float alpha) {
        if (alpha >= 1.0f)
            return ofColor(color);

        return new RenderColorData() {
            @Override
            public Color3 getColor() {
                return color;
            }

            @Override
            public float getAlpha() {
                return alpha;
            }

            @Override
            public RenderType getRenderType(ResourceLocation texture) {
                return RenderType.entityTranslucent(texture);
            }
        };
    }

    static RenderColorData ofEmissiveColor(Color3 color) {
        return new RenderColorData() {
            @Override
            public Color3 getColor() {
                return color;
            }

            @Override
            public float getAlpha() {
                return 1;
            }

            @Override
            public RenderType getRenderType(ResourceLocation texture) {
                return RenderType.eyes(texture);
            }
        };
    }
}
