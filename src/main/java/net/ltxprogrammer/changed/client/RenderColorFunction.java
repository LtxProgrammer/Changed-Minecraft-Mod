package net.ltxprogrammer.changed.client;

import net.ltxprogrammer.changed.entity.BasicPlayerInfo;
import net.ltxprogrammer.changed.entity.ChangedEntity;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.function.BiFunction;

public interface RenderColorFunction<T extends ChangedEntity> extends BiFunction<T, BasicPlayerInfo, RenderColorData> {
    @Nullable
    RenderColorData getColor(T entity, BasicPlayerInfo bpi);

    @Override
    default RenderColorData apply(T entity, BasicPlayerInfo bpi) {
        return getColor(entity, bpi);
    }

    default Optional<RenderColorData> getColorSafe(T entity, BasicPlayerInfo bpi) {
        var safe = Optional.ofNullable(this.getColor(entity, bpi));
        if (safe.isPresent() && safe.get().getAlpha() <= 0.0f)
            return Optional.empty();
        return safe;
    }
}
