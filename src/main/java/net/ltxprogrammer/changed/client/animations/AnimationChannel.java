package net.ltxprogrammer.changed.client.animations;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraftforge.common.IExtensibleEnum;
import org.apache.commons.lang3.NotImplementedException;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

public class AnimationChannel {
    private final Target target;
    private final List<Keyframe> keyframes;

    public static Codec<AnimationChannel> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Target.CODEC.fieldOf("target").forGetter(channel -> channel.target),
            Codec.list(Keyframe.CODEC).fieldOf("keyframes").forGetter(channel -> channel.keyframes)
    ).apply(builder, AnimationChannel::new));

    public Target getTarget() {
        return target;
    }

    public AnimationChannel(Target target, Keyframe... keyframes) {
        this.target = target;
        this.keyframes = Arrays.asList(keyframes);
        this.keyframes.sort((k1, k2) -> Float.compare(k1.getTime(), k2.getTime()));
    }

    public AnimationChannel(Target target, List<Keyframe> keyframes) {
        this.target = target;
        this.keyframes = new ArrayList<>(keyframes);
        this.keyframes.sort((k1, k2) -> Float.compare(k1.getTime(), k2.getTime()));
    }

    private Quadruplet<Keyframe, Keyframe, Keyframe, Keyframe> getKeyframePair(float time) {
        Keyframe k1 = null, k2 = null, k3 = null, k4 = null;
        float dt1 = -9999.0f, dt2 = 9999.0f;
        for (var k : keyframes) {
            float dt = k.getTime() - time;
            if (dt <= 0.0f) {
                if (k2 == null || dt > dt1) {
                    k1 = k2;
                    k2 = k;
                    dt1 = dt;
                }
            } else {
                if (k3 == null || dt < dt2) {
                    k3 = k;
                    dt2 = dt;
                } else if (k4 == null) {
                    k4 = k;
                }
            }
        }

        return Quadruplet.of(k1, k2, k3, k4);
    }

    public boolean isDone(float time) {
        return keyframes.stream().map(Keyframe::getTime).allMatch(keyTime -> keyTime < time);
    }

    protected static float wrapRadians(float radians) {
        float d0 = radians % Mth.TWO_PI;
        if (d0 >= Mth.PI) {
            d0 -= Mth.TWO_PI;
        }

        if (d0 < -Mth.PI) {
            d0 += Mth.TWO_PI;
        }

        return d0;
    }

    protected static Vector3f findNearestWrappedAngle(Vector3f vec) {
        if (wrapRadians(vec.x()) == 0.0f && wrapRadians(vec.y()) == 0.0f && wrapRadians(vec.z()) == 0.0f) {
            return new Vector3f(vec);
        }

        return new Vector3f(
                vec.x() - wrapRadians(vec.x()),
                vec.y() - wrapRadians(vec.y()),
                vec.z() - wrapRadians(vec.z())
        );
    }

    protected Vector3f findDefaultValue(Vector3f basis) {
        return switch (target) {
            case ROTATION -> findNearestWrappedAngle(basis);
            default -> basis;
        };
    }

    public Vector3f getValue(AnimationDefinition definition, float time) {
        var p = getKeyframePair(time);
        final var p1 = p.first;
        final var p2 = p.second;
        // The point we are interpolating for is between p2 and p3
        final var p3 = p.third;
        final var p4 = p.fourth;

        final var v1 = (p1 != null ? new Vector3f(p1.getValue()) : new Vector3f(0.0f));
        final var v2 = (p2 != null ? new Vector3f(p2.getValue()) : new Vector3f(0.0f));
        final var v3 = (p3 != null ? new Vector3f(p3.getValue()) : findDefaultValue(v2));
        final var v4 = (p4 != null ? new Vector3f(p4.getValue()) : findDefaultValue(v3));

        final AtomicReference<Vector3f> atomic = new AtomicReference<>(new Vector3f(0.0f));
        final Float4Consumer float4Consumer = (b1, b2, b3, b4) -> {
            v1.mul(b1, b1, b1);
            v2.mul(b2, b2, b2);
            v3.mul(b3, b3, b3);
            v4.mul(b4, b4, b4);

            v1.add(v2);
            v1.add(v3);
            v1.add(v4);

            atomic.set(v1);
        };

        if (p2 != null && p3 != null) {
            p2.getInterpolation().accept(Mth.map(time, p2.getTime(), p3.getTime(), 0.0f, 1.0f), float4Consumer);
        } else if (p2 != null) {
            p2.getInterpolation().accept(Mth.map(time, p2.getTime(), definition.length, 0.0f, 1.0f), float4Consumer);
        } else if (p3 != null) {
            p3.getInterpolation().accept(Mth.map(time, 0.0f, p3.getTime(), 0.0f, 1.0f), float4Consumer);
        }

        return atomic.getAcquire();
    }

    public void animate(AnimationDefinition definition, ModelPart part, float time) {
        final var result = getValue(definition, time);

        switch (target) {
            case POSITION:
                part.x = (float) result.x();
                part.y = (float) -result.y();
                part.z = (float) result.z();
                break;
            case ROTATION:
                part.xRot = (float) result.x();
                part.yRot = (float) result.y();
                part.zRot = (float) result.z();
                break;
        }
    }

    public PartPose animate(AnimationDefinition definition, PartPose part, float time) {
        final var result = getValue(definition, time);

        return switch (target) {
            case POSITION ->
                    PartPose.offsetAndRotation(result.x(), -result.y(), result.z(), part.xRot, part.yRot, part.zRot);
            case ROTATION ->
                    PartPose.offsetAndRotation(part.x, part.y, part.z, result.x(), result.y(), result.z());
            default -> part;
        };
    }

    public enum Target implements StringRepresentable, IExtensibleEnum {
        POSITION("position"),
        ROTATION("rotation"),
        TRANSFUR("transfur");

        public static final Codec<Target> CODEC = Codec.STRING.comapFlatMap(Target::fromSerial, Target::getSerializedName);

        private final String serialName;

        Target(String serialName) {
            this.serialName = serialName;
        }

        @Override
        public String getSerializedName() {
            return serialName;
        }

        public static DataResult<Target> fromSerial(String name) {
            return Arrays.stream(values()).filter(type -> type.serialName.equals(name))
                    .findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> name + " is not a valid target"));
        }

        public static Target create(String name, String serialName) {
            throw new NotImplementedException("Enum not extended");
        }
    }

    public enum Interpolation implements BiConsumer<Float, Float4Consumer>, StringRepresentable {
        LINEAR("linear", (u, consumer) -> consumer.accept(0.0f, 1.0f - u, u, 0.0f)),
        CATMULLROM("catmullrom", (u, consumer) -> {
            final float T = 0.5f;
            final float u2 = u * u;
            final float u3 = u2 * u;

            consumer.accept(
                    -T * u + 2f * T * u2 - T * u3,
                    1f + (T - 3f) * u2 + (2f - T) * u3,
                    T * u + (3f - 2f * T) * u2 + (T - 2f) * u3,
                    -T * u2 + T * u3
            );
        });

        public static final Codec<Interpolation> CODEC = Codec.STRING.comapFlatMap(Interpolation::fromSerial, Interpolation::getSerializedName);

        private final String serialName;
        private final BiConsumer<Float, Float4Consumer> fn;

        Interpolation(String serialName, BiConsumer<Float, Float4Consumer> fn) {
            this.serialName = serialName;
            this.fn = fn;
        }

        @Override
        public String getSerializedName() {
            return serialName;
        }

        public static DataResult<Interpolation> fromSerial(String name) {
            return Arrays.stream(values()).filter(type -> type.serialName.equals(name))
                    .findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> name + " is not a known interpolation"));
        }

        @Override
        public void accept(Float aFloat, Float4Consumer float4Consumer) {
            fn.accept(aFloat, float4Consumer);
        }
    }

    public interface Float4Consumer {
        void accept(float f1, float f2, float f3, float f4);
    }

    public record Quadruplet<T0, T1, T2, T3>(T0 first, T1 second, T2 third, T3 fourth) {
        public static <T0, T1, T2, T3> Quadruplet<T0, T1, T2, T3> of(T0 first, T1 second, T2 third, T3 fourth) {
            return new Quadruplet<>(first, second, third, fourth);
        }
    }
}
