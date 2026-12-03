package net.ltxprogrammer.changed.client.renderer.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.ltxprogrammer.changed.Changed;
import net.ltxprogrammer.changed.client.RenderColorData;
import net.ltxprogrammer.changed.client.RenderColorFunction;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.ltxprogrammer.changed.entity.BasicPlayerInfo;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.EyeStyle;
import net.ltxprogrammer.changed.extension.ChangedCompatibility;
import net.ltxprogrammer.changed.util.Color3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class CustomEyesLayer<M extends AdvancedHumanoidModel<T>, T extends ChangedEntity> extends RenderLayer<T, M> {
    public enum HeadShape implements StringRepresentable {
        NORMAL("normal", 0, 0, -4, -8, -4, 8, 8, 8, new CubeDeformation(0.0025f)),
        PUP_CONCAVE("pup_concave", 2, 2, -4, -4, -6, 8, 8, 6, new CubeDeformation(0.0025f)),
        PUP("pup", 2, 2, -4, -4, -7, 8, 8, 6, new CubeDeformation(0.0025f));
        final String serializedName;
        final int texX, texY;
        final int x, y, z, width, height, depth;
        final CubeDeformation deformation;

        HeadShape(String serializedName, int texX, int texY, int x, int y, int z, int width, int height, int depth) {
            this(serializedName, texX, texY, x, y, z, width, height, depth, CubeDeformation.NONE);
        }

        HeadShape(String serializedName, int texX, int texY, int x, int y, int z, int width, int height, int depth, CubeDeformation deformation) {
            this.serializedName = serializedName;
            this.texX = texX;
            this.texY = texY;
            this.x = x;
            this.y = y;
            this.z = z;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.deformation = deformation;
        }

        CubeListBuilder create() {
            return CubeListBuilder.create().texOffs(texX, texY).addBox(x, y, z, width, height, depth, deformation);
        }

        @Override
        public @NotNull String getSerializedName() {
            return serializedName;
        }
    }

    public static final ModelLayerLocation HEAD = new ModelLayerLocation(Changed.modResource("head"), "main");
    private final Map<HeadShape, ModelPart> shapedHeads;
    private final RenderColorFunction<T> scleraColorFn;
    private final RenderColorFunction<T> irisColorLeftFn;
    private final RenderColorFunction<T> irisColorRightFn;
    private final RenderColorFunction<T> eyeBrowsColorFn;
    private final RenderColorFunction<T> eyeLashesColorFn;

    private static final RenderColorData BLINK_COLOR = RenderColorData.ofColor(Color3.fromInt(0x6d6d6d));

    private HeadShape headShape = HeadShape.NORMAL;

    public CustomEyesLayer<M, T> setHeadShape(HeadShape shape) {
        headShape = shape;
        return this;
    }

    public static <T extends ChangedEntity> RenderColorData noRender(T entity, BasicPlayerInfo bpi) {
        return null;
    }

    public static <T extends ChangedEntity> RenderColorData irisColorLeft(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofColor(bpi.getLeftIrisColor());
    }

    public static <T extends ChangedEntity> RenderColorData irisColorRight(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofColor(bpi.getRightIrisColor());
    }

    public static <T extends ChangedEntity> RenderColorData glowingIrisColorLeft(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofEmissiveColor(bpi.getLeftIrisColor());
    }

    public static <T extends ChangedEntity> RenderColorData glowingIrisColorRight(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofEmissiveColor(bpi.getRightIrisColor());
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> translucentIrisColorLeft(float alpha) {
        return (entity, bpi) -> RenderColorData.ofTranslucentColor(bpi.getLeftIrisColor(), alpha);
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> translucentIrisColorRight(float alpha) {
        return (entity, bpi) -> RenderColorData.ofTranslucentColor(bpi.getRightIrisColor(), alpha);
    }

    public static <T extends ChangedEntity> RenderColorData scleraColor(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofColor(bpi.getScleraColor());
    }

    public static <T extends ChangedEntity> RenderColorData hairColor(T entity, BasicPlayerInfo bpi) {
        return RenderColorData.ofColor(bpi.getHairColor());
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> fixedColor(Color3 color) {
        final RenderColorData colorData = RenderColorData.ofColor(color);
        return (entity, bpi) -> colorData;
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> fixedColorGlowing(Color3 color) {
        final RenderColorData colorData = RenderColorData.ofEmissiveColor(color);
        return (entity, bpi) -> colorData;
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> fixedColor(Color3 color, float alpha) {
        final RenderColorData colorData = RenderColorData.ofTranslucentColor(color, alpha);
        return (entity, bpi) -> colorData;
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> fixedIfNotDarkLatexOverrideLeft(Color3 color) {
        final RenderColorData colorData = RenderColorData.ofColor(color);
        return (entity, bpi) -> bpi.isOverrideIrisOnDarkLatex() ? RenderColorData.ofColor(bpi.getLeftIrisColor()) : colorData;
    }

    public static <T extends ChangedEntity> RenderColorFunction<T> fixedIfNotDarkLatexOverrideRight(Color3 color) {
        final RenderColorData colorData = RenderColorData.ofColor(color);
        return (entity, bpi) -> bpi.isOverrideIrisOnDarkLatex() ? RenderColorData.ofColor(bpi.getRightIrisColor()) : colorData;
    }

    public CustomEyesLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
        this(parent, modelSet, CustomEyesLayer::scleraColor, CustomEyesLayer::irisColorLeft, CustomEyesLayer::irisColorRight, CustomEyesLayer::noRender);
    }

    @Deprecated
    public CustomEyesLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet, RenderColorFunction<T> scleraColorFn, RenderColorFunction<T> irisColorDualFn) {
        this(parent, modelSet, scleraColorFn, irisColorDualFn, irisColorDualFn);
    }

    @Deprecated
    public CustomEyesLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet, RenderColorFunction<T> scleraColorFn, RenderColorFunction<T> irisColorLeftFn, RenderColorFunction<T> irisColorRightFn) {
        this(parent, modelSet, scleraColorFn, irisColorLeftFn, irisColorRightFn, CustomEyesLayer::noRender);
    }

    @Deprecated
    public CustomEyesLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet, RenderColorFunction<T> scleraColorFn, RenderColorFunction<T> irisColorLeftFn, RenderColorFunction<T> irisColorRightFn, RenderColorFunction<T> eyeBrowsColorFn) {
        this(parent, modelSet, scleraColorFn, irisColorLeftFn, irisColorRightFn, eyeBrowsColorFn, CustomEyesLayer::noRender);
    }

    public CustomEyesLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet,
                           RenderColorFunction<T> scleraColorFn, RenderColorFunction<T> irisColorLeftFn, RenderColorFunction<T> irisColorRightFn, RenderColorFunction<T> eyeBrowsColorFn, RenderColorFunction<T> eyeLashesColorFn) {
        super(parent);
        var root = modelSet.bakeLayer(HEAD);
        this.shapedHeads = new EnumMap<>(HeadShape.class);
        Arrays.stream(HeadShape.values()).forEach(shape -> {
            this.shapedHeads.put(shape, root.getChild(shape.getSerializedName()));
        });
        this.scleraColorFn = scleraColorFn;
        this.irisColorLeftFn = irisColorLeftFn;
        this.irisColorRightFn = irisColorRightFn;
        this.eyeBrowsColorFn = eyeBrowsColorFn;
        this.eyeLashesColorFn = eyeLashesColorFn;
    }

    public static LayerDefinition createHead() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        Arrays.stream(HeadShape.values()).forEach(shape -> {
            root.addOrReplaceChild(shape.getSerializedName(), shape.create(), PartPose.ZERO);
        });

        return LayerDefinition.create(mesh, 32, 32);
    }

    private void renderHead(PoseStack pose, VertexConsumer buffer, int packedLight, int overlay, Color3 color, float alpha) {
        this.shapedHeads.get(headShape).render(pose, buffer, packedLight, overlay, color.red(), color.green(), color.blue(), alpha);
    }

    public static float getZFightingOffset(LivingEntity entity) {
        float distance = (float)Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(entity.getEyePosition());
        return Mth.clamp(Mth.map(distance, 8.0f, 50.0f, 0.0f, 0.05f), 0.0f, 0.05f);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource bufferSource, int packedLight, T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible())
            return;
        if (ChangedCompatibility.isFirstPersonRendering())
            return;
        if (!this.getParentModel().getHead().visible)
            return;

        BasicPlayerInfo info = new BasicPlayerInfo();
        info.copyFrom(entity.getBasicPlayerInfo());
        if (Changed.config.client.basicPlayerInfo.isOverrideOthersToMatchStyle())
            info.setEyeStyle(Changed.config.client.basicPlayerInfo.getEyeStyle());

        var style = info.getEyeStyle();

        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);

        this.shapedHeads.get(headShape).copyFrom(this.getParentModel().getHead());
        float zFightOffset = getZFightingOffset(entity);

        pose.pushPose();
        this.getParentModel().scaleForHead(pose);

        pose.scale(zFightOffset + 1.0f, zFightOffset + 1.0f, zFightOffset + 1.0f);

        if (Changed.config.client.useBlinkingEyes.get() && entity.isBlinking()) {
            renderHead(pose, bufferSource.getBuffer(BLINK_COLOR.getRenderType(EyeStyle.V2.getSclera())), packedLight, overlay, BLINK_COLOR.getColor(), BLINK_COLOR.getAlpha());
            renderHead(pose, bufferSource.getBuffer(BLINK_COLOR.getRenderType(EyeStyle.V2.getLeftIris())), packedLight, overlay, BLINK_COLOR.getColor(), BLINK_COLOR.getAlpha());
            renderHead(pose, bufferSource.getBuffer(BLINK_COLOR.getRenderType(EyeStyle.V2.getRightIris())), packedLight, overlay, BLINK_COLOR.getColor(), BLINK_COLOR.getAlpha());

            eyeBrowsColorFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getEyeBrows())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
        }

        else {
            scleraColorFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getSclera())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
            irisColorLeftFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getLeftIris())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
            irisColorRightFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getRightIris())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
            eyeBrowsColorFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getEyeBrows())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
            eyeLashesColorFn.getColorSafe(entity, info).ifPresent(data -> {
                renderHead(pose, bufferSource.getBuffer(data.getRenderType(style.getEyeLashes())), packedLight, overlay, data.getColor(), data.getAlpha());
            });
        }

        pose.popPose();
    }

    public static class Builder<M extends AdvancedHumanoidModel<T>, T extends ChangedEntity> {
        private final RenderLayerParent<T, M> parent;
        private final EntityModelSet modelSet;

        private RenderColorFunction<T> scleraColorFn;
        private RenderColorFunction<T> irisColorLeftFn;
        private RenderColorFunction<T> irisColorRightFn;
        private RenderColorFunction<T> eyeBrowsColorFn;
        private RenderColorFunction<T> eyeLashesColorFn;

        public Builder(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
            this.parent = parent;
            this.modelSet = modelSet;

            this.scleraColorFn = CustomEyesLayer::scleraColor;
            this.irisColorLeftFn = CustomEyesLayer::irisColorLeft;
            this.irisColorRightFn = CustomEyesLayer::irisColorRight;
            this.eyeBrowsColorFn = CustomEyesLayer::noRender;
            this.eyeLashesColorFn = CustomEyesLayer::noRender;
        }

        public Builder<M, T> withSclera(Color3 fixedColor) {
            this.scleraColorFn = fixedColor(fixedColor);
            return this;
        }

        public Builder<M, T> withSclera(RenderColorFunction<T> colorFn) {
            this.scleraColorFn = colorFn;
            return this;
        }

        public Builder<M, T> withIris(Color3 dualFixedColor) {
            this.irisColorLeftFn = fixedColor(dualFixedColor);
            this.irisColorRightFn = this.irisColorLeftFn;
            return this;
        }

        public Builder<M, T> withIris(RenderColorFunction<T> dualColorFn) {
            this.irisColorLeftFn = dualColorFn;
            this.irisColorRightFn = dualColorFn;
            return this;
        }

        public Builder<M, T> withIris(Color3 leftFixedColor, Color3 rightFixedColor) {
            this.irisColorLeftFn = fixedColor(leftFixedColor);
            this.irisColorRightFn = fixedColor(rightFixedColor);
            return this;
        }

        public Builder<M, T> withIris(RenderColorFunction<T> leftColorFn, RenderColorFunction<T> rightColorFn) {
            this.irisColorLeftFn = leftColorFn;
            this.irisColorRightFn = rightColorFn;
            return this;
        }

        public Builder<M, T> withLeftIris(Color3 fixedColor) {
            this.irisColorLeftFn = fixedColor(fixedColor);
            return this;
        }

        public Builder<M, T> withLeftIris(RenderColorFunction<T> colorFn) {
            this.irisColorLeftFn = colorFn;
            return this;
        }

        public Builder<M, T> withRightIris(Color3 fixedColor) {
            this.irisColorRightFn = fixedColor(fixedColor);
            return this;
        }

        public Builder<M, T> withRightIris(RenderColorFunction<T> colorFn) {
            this.irisColorRightFn = colorFn;
            return this;
        }

        public Builder<M, T> withEyebrows(Color3 fixedColor) {
            this.eyeBrowsColorFn = fixedColor(fixedColor);
            return this;
        }

        public Builder<M, T> withEyebrows(RenderColorFunction<T> colorFn) {
            this.eyeBrowsColorFn = colorFn;
            return this;
        }

        public Builder<M, T> withEyelashes(Color3 fixedColor) {
            this.eyeLashesColorFn = fixedColor(fixedColor);
            return this;
        }

        public Builder<M, T> withEyelashes(RenderColorFunction<T> colorFn) {
            this.eyeLashesColorFn = colorFn;
            return this;
        }

        public CustomEyesLayer<M, T> build() {
            return new CustomEyesLayer<>(parent, modelSet,
                    scleraColorFn,
                    irisColorLeftFn,
                    irisColorRightFn,
                    eyeBrowsColorFn,
                    eyeLashesColorFn);
        }
    }

    public static <M extends AdvancedHumanoidModel<T>, T extends ChangedEntity> Builder<M, T> builder(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
        return new Builder<>(parent, modelSet);
    }
}