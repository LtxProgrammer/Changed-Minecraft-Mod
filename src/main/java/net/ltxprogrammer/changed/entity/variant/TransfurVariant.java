package net.ltxprogrammer.changed.entity.variant;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.Object2DoubleArrayMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.ltxprogrammer.changed.Changed;
import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.ltxprogrammer.changed.ability.ILatexAssimilatedEntity;
import net.ltxprogrammer.changed.entity.*;
import net.ltxprogrammer.changed.init.*;
import net.ltxprogrammer.changed.item.ExtendedItemProperties;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.ltxprogrammer.changed.process.TransfurEvents;
import net.ltxprogrammer.changed.util.Color3;
import net.ltxprogrammer.changed.util.EntityUtil;
import net.ltxprogrammer.changed.util.ReversibleKeyedMap;
import net.ltxprogrammer.changed.world.enchantments.FormFittingEnchantment;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.event.IModBusEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;
import java.util.stream.Stream;

public class TransfurVariant<T extends ChangedEntity> {
    public static final String NBT_PLAYER_ID = "changed:player_id";
    public static final ResourceLocation SPECIAL_LATEX = Changed.modResource("form_special");
    private static final List<ResourceLocation> SPECIAL_LATEX_FORMS = new ArrayList<>();

    public static Stream<TransfurVariant<?>> getPublicTransfurVariants() {
        return ChangedRegistry.TRANSFUR_VARIANT.get().getValues().stream().filter(variant -> !SPECIAL_LATEX_FORMS.contains(ChangedRegistry.TRANSFUR_VARIANT.get().getKey(variant)));
    }

    public static boolean shouldScareVillager(ChangedEntity entity, AbstractVillager villager) {
        return entity.hasFeature(ChangedVariantFeatures.SCARE_VILLAGERS.get());
    }

    public ResourceLocation getFormId() {
        return ChangedRegistry.TRANSFUR_VARIANT.get().getKey(this);
    }

    public TransfurMode transfurMode() {
        return transfurMode;
    }

    public boolean isGendered() {
        return ChangedTransfurVariants.Gendered.hasOpposite(this);
    }

    public int getTicksRequiredToFreeze(Level level) {
        return ChangedEntities.getCachedEntity(level, ctor.get()).getTicksRequiredToFreeze();
    }

    @Deprecated
    public boolean isFusionOf(TransfurVariant<?> variantA, TransfurVariant<?> variantB) {
        if (variantA == null || variantB == null)
            return false;

        return ChangedFusions.INSTANCE.getFusionsFor(variantA, variantB).anyMatch(fusion -> fusion == this);
    }

    @Deprecated
    public boolean isFusionOf(TransfurVariant<?> variantA, Class<? extends LivingEntity> clazz) {
        if (variantA == null || clazz == null)
            return false;

        return ChangedFusions.INSTANCE.getFusionsFor(variantA, clazz).anyMatch(fusion -> fusion == this);
    }

    @Deprecated(forRemoval = true)
    public float swimMultiplier() {
        return 1.0F;
    }

    @Deprecated(forRemoval = true)
    public float landMultiplier() {
        return 1.0F;
    }

    public boolean is(@Nullable TransfurVariant<?> variant) {
        if (variant == null)
            return false;
        return getEntityType() == variant.getEntityType();
    }

    public boolean is(@Nullable Supplier<? extends TransfurVariant<?>> variant) {
        if (variant == null)
            return false;
        return getEntityType() == variant.get().getEntityType();
    }

    public boolean is(TagKey<TransfurVariant<?>> tagKey) {
        return ChangedRegistry.TRANSFUR_VARIANT.get().tags().getTag(tagKey).contains(this);
    }

    public enum BreatheMode {
        NORMAL,
        WATER,
        ANY,
        NOT_REQUIRED,
        CANNOT /* Uh oh */;

        public boolean canBreatheWater() {
            return this == WATER || this == ANY;
        }

        public boolean canBreatheAir() {
            return this == NORMAL || this == ANY;
        }
    }

    private static final AtomicInteger NEXT_ENTITY_ID = new AtomicInteger(-70000000);

    public static int getNextEntId() {
        return NEXT_ENTITY_ID.getAndDecrement();
    }

    public String toString() {
        return getFormId().toString();
    }

    // Variant properties
    public final Supplier<EntityType<T>> ctor;
    public final BreatheMode breatheMode;
    public final VisionType visionType;
    public final UseItemMode itemUseMode;
    public final @Nullable BiPredicate<T, PathfinderMob> scares;
    public final TransfurMode transfurMode;
    public final float cameraZOffset;
    public final ResourceLocation sound;
    @Deprecated
    public final List<Supplier<? extends AbstractAbility<?>>> defaultAbilities;
    @Deprecated
    public final Map<Supplier<VariantFeature>, Double> defaultVariantFeatures;

    public TransfurVariant(Supplier<EntityType<T>> ctor,
                           BreatheMode breatheMode,
                           VisionType visionType, UseItemMode itemUseMode, @Nullable BiPredicate<T, PathfinderMob> scares, TransfurMode transfurMode,
                           float cameraZOffset, ResourceLocation sound) {
        this(ctor, List.of(), new HashMap<>(), breatheMode, visionType, itemUseMode, scares, transfurMode, cameraZOffset, sound);
    }

    public TransfurVariant(Supplier<EntityType<T>> ctor,
                           List<Supplier<? extends AbstractAbility<?>>> defaultAbilities,
                           Map<Supplier<VariantFeature>, Double> defaultVariantFeatures,
                           BreatheMode breatheMode,
                           VisionType visionType, UseItemMode itemUseMode, @Nullable BiPredicate<T, PathfinderMob> scares, TransfurMode transfurMode,
                           float cameraZOffset, ResourceLocation sound) {
        this.ctor = ctor;
        this.defaultVariantFeatures = defaultVariantFeatures;
        this.defaultAbilities = defaultAbilities;
        this.breatheMode = breatheMode;
        this.visionType = visionType;
        this.itemUseMode = itemUseMode;
        this.scares = scares;
        this.transfurMode = transfurMode;
        this.cameraZOffset = cameraZOffset;
        this.sound = sound;
    }

    @Deprecated
    public List<Supplier<? extends AbstractAbility<?>>> getDefaultAbilities() {
        return defaultAbilities;
    }

    @Deprecated
    public Map<Supplier<VariantFeature>, Double> getDefaultVariantFeatures() {
        return defaultVariantFeatures;
    }

    @Deprecated
    public LatexTypeOld getLatexType() {
        return LatexTypeOld.NEUTRAL;
    }

    private T createChangedEntity(Level level) {
        T entity = ctor.get().create(level);
        entity.setId(getNextEntId()); //to prevent ID collision
        entity.setSilent(true);
        entity.goalSelector.removeAllGoals(goal -> true);
        return entity;
    }

    public EntityType<T> getEntityType() {
        return ctor.get();
    }

    public T generateForm(@NotNull Player player, Level level) {
        T latexForm = createChangedEntity(level);
        latexForm.setUnderlyingPlayer(player);
        latexForm.moveTo((player.getX()), (player.getY()), (player.getZ()), player.getYRot(), 0);
        latexForm.setCustomName(player.getDisplayName());
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (player == Minecraft.getInstance().player)
                latexForm.setCustomNameVisible(false);
        });

        return latexForm;
    }


    public ChangedEntity spawnAtEntity(@NotNull LivingEntity entity) {
        ChangedEntity newEntity = ctor.get().create(entity.level());
        newEntity.finalizeSpawn((ServerLevelAccessor) entity.level(), entity.level().getCurrentDifficultyAt(newEntity.blockPosition()), MobSpawnType.MOB_SUMMONED, null,
                null);
        newEntity.moveTo(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot());
        entity.level().addFreshEntity(newEntity);
        return newEntity;
    }

    public IAbstractChangedEntity replaceEntity(@NotNull LivingEntity entity) {
        return replaceEntity(entity, (LivingEntity) null);
    }

    public IAbstractChangedEntity replaceEntity(@NotNull LivingEntity entity, @Nullable IAbstractChangedEntity cause) {
        return replaceEntity(entity, cause == null ? null : cause.getEntity());
    }

    public IAbstractChangedEntity replaceEntity(@NotNull LivingEntity entity, @Nullable ILatexAssimilatedEntity cause) {
        return replaceEntity(entity, cause == null ? null : cause.getEntity());
    }

    public IAbstractChangedEntity replaceEntity(@NotNull LivingEntity entity, @Nullable Either<IAbstractChangedEntity, ILatexAssimilatedEntity> cause) {
        return replaceEntity(entity, cause == null ? null : cause.map(IAbstractChangedEntity::getEntity, ILatexAssimilatedEntity::getEntity));
    }

    protected static boolean canEntityWearItem(ChangedEntity entity, ItemStack itemStack, EquipmentSlot slot) {
        if (slot == EquipmentSlot.MAINHAND)
            return true;
        if (itemStack.isEmpty())
            return true;
        itemStack = FormFittingEnchantment.getFormFitted(entity, itemStack, slot);
        if (itemStack.getItem() instanceof ExtendedItemProperties wearableItem) {
            if (!wearableItem.allowedInSlot(itemStack, entity, slot))
                return false;
        } else { // Default expected entity shapes
            boolean shapeFits = switch (slot) {
                case HEAD -> entity.getEntityShape().getHeadShape() == ClothingShape.Head.ANTHRO;
                case CHEST -> entity.getEntityShape().getTorsoShape() == ClothingShape.Torso.ANTHRO;
                case LEGS -> entity.getEntityShape().getLegsShape() == ClothingShape.Legs.BIPEDAL;
                case FEET -> entity.getEntityShape().getFeetShape() == ClothingShape.Feet.BIPEDAL;
                default -> true;
            };

            if (!shapeFits)
                return false;
        }

        if (!entity.isItemAllowedInSlot(itemStack, slot))
            return false;

        return true;
    }

    public static void takeOldEntityItems(@NotNull IAbstractChangedEntity mapTo, @NotNull LivingEntity mapFrom) {
        LivingEntity newEntity = mapTo.getEntity();

        if (mapFrom instanceof Player player) {
            if (mapFrom.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))
                return;

            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack itemstack = mapFrom.getItemBySlot(slot);

                if (slot.isArmor() && newEntity.getItemBySlot(slot).isEmpty() && canEntityWearItem(mapTo.getChangedEntity(), itemstack, slot)) { // Take armor
                    newEntity.setItemSlot(slot, itemstack);
                    mapTo.getChangedEntity().setGuaranteedDrop(slot);
                    mapTo.getChangedEntity().setPersistenceRequired();
                    mapFrom.setItemSlot(slot, ItemStack.EMPTY);
                }

                // Let items not taken to drop normally
            }
        } else if (mapFrom instanceof MobDataExtension mob) { // Inherit equipment and drop chance
            boolean hurtByPlayerAtAll = ((LivingEntityDataExtension) mapFrom).changed$getLastHurtByPlayerTime() > 0;
            boolean recipientIsPlayer = mapTo.isPlayer();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack itemstack = mapFrom.getItemBySlot(slot);
                float f = mob.changed$getEquipmentDropChance(slot);

                if (slot.isArmor() && newEntity.getItemBySlot(slot).isEmpty() && canEntityWearItem(mapTo.getChangedEntity(), itemstack, slot)) { // Take armor
                    if (recipientIsPlayer) { // Simulate drop chance when player is getting items
                        boolean guaranteedDrop = f > 1.0F;
                        if (!itemstack.isEmpty() && !EnchantmentHelper.hasVanishingCurse(itemstack) && Math.max(mapFrom.getRandom().nextFloat() - (float) 0 * 0.01F, 0.0F) < f) {
                            if (!guaranteedDrop && itemstack.isDamageableItem()) {
                                itemstack.setDamageValue(itemstack.getMaxDamage() - mapFrom.getRandom().nextInt(1 + mapFrom.getRandom().nextInt(Math.max(itemstack.getMaxDamage() - 3, 1))));
                            }

                            newEntity.setItemSlot(slot, itemstack);
                        }
                    } else {
                        newEntity.setItemSlot(slot, itemstack);
                        mapTo.getChangedEntity().setEquipmentDropChance(slot, f);
                        if (f > 1.0F)
                            mapTo.getChangedEntity().setPersistenceRequired();
                    }

                    mapFrom.setItemSlot(slot, ItemStack.EMPTY);
                } else { // Drop items based on drop chance
                    boolean guaranteedDrop = f > 1.0F;
                    if (!itemstack.isEmpty() && !EnchantmentHelper.hasVanishingCurse(itemstack) && (hurtByPlayerAtAll || guaranteedDrop) && Math.max(mapFrom.getRandom().nextFloat() - (float) 0 * 0.01F, 0.0F) < f) {
                        if (!guaranteedDrop && itemstack.isDamageableItem()) {
                            itemstack.setDamageValue(itemstack.getMaxDamage() - mapFrom.getRandom().nextInt(1 + mapFrom.getRandom().nextInt(Math.max(itemstack.getMaxDamage() - 3, 1))));
                        }

                        if (!mapTo.addItem(itemstack))
                            Block.popResource(mapFrom.level(), mapFrom.blockPosition(), itemstack.copy());
                        mapFrom.setItemSlot(slot, ItemStack.EMPTY);
                    }
                }
            }
        } else { // Replacing non-mob or non-player, do our best
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack itemstack = mapFrom.getItemBySlot(slot);
                if (slot.isArmor() && newEntity.getItemBySlot(slot).isEmpty() && canEntityWearItem(mapTo.getChangedEntity(), itemstack, slot)) { // Take armor
                    newEntity.setItemSlot(slot, itemstack.copy());
                } else { // Drop held items
                    if (mapFrom.getRandom().nextFloat() < 0.05f) { // 5% Drop rate
                        if (!mapTo.addItem(itemstack))
                            Block.popResource(mapFrom.level(), mapFrom.blockPosition(), itemstack.copy());
                    }
                }
            }
        }
    }

    private static int repairPlayerItems(Player player, int totalValue, int remainingValue) {
        Map.Entry<EquipmentSlot, ItemStack> entry = EnchantmentHelper.getRandomItemWith(Enchantments.MENDING, player, ItemStack::isDamaged);
        if (entry != null) {
            ItemStack itemstack = entry.getValue();
            int i = Math.min((int) (totalValue * itemstack.getXpRepairRatio()), itemstack.getDamageValue());
            itemstack.setDamageValue(itemstack.getDamageValue() - i);
            int j = remainingValue - durabilityToXp(i);
            return j > 0 ? repairPlayerItems(player, totalValue, j) : 0;
        } else {
            return remainingValue;
        }
    }

    private static int durabilityToXp(int durability) {
        return durability / 2;
    }

    public static void takeOldEntityExperience(@NotNull IAbstractChangedEntity mapTo, @NotNull LivingEntity mapFrom) {
        var ext = (LivingEntityDataExtension) mapFrom;

        if (mapFrom.level() instanceof ServerLevel && !mapFrom.wasExperienceConsumed() && (ext.changed$isAlwaysExperienceDropper() || ext.changed$getLastHurtByPlayerTime() > 0 && mapFrom.shouldDropExperience() && mapFrom.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))) {
            int preReward = mapFrom.getExperienceReward();
            int reward = net.minecraftforge.event.ForgeEventFactory.getExperienceDrop(mapFrom, ext.changed$getLastHurtByPlayer(), preReward);

            if (mapTo.getEntity() instanceof Player player) { // Give experience directly to player: simulate XP pickup
                int remainingReward = repairPlayerItems(player, reward, reward);
                if (remainingReward > 0)
                    player.giveExperiencePoints(remainingReward);
            } else {
                ExperienceOrb.award((ServerLevel) mapFrom.level(), mapFrom.position(), reward);
            }

            if (mapFrom instanceof Player player && preReward > 0) { // Clear victims XP to prevent duplicate; preReward already considers KEEPINVENTORY
                player.experienceLevel = 0;
                player.experienceProgress = 0.0F;
                player.totalExperience = 0;
            }
        }
    }

    public IAbstractChangedEntity replaceEntity(@NotNull LivingEntity entity, @Nullable LivingEntity cause) {
        var newEntity = spawnAtEntity(entity);
        var event = new TransfurEvents.ReplaceEntityEvent(entity, this, cause, newEntity);
        Changed.postModEvent(event);

        cause = event.getCauseOfReplacement();

        if (entity.hasCustomName()) {
            newEntity.setCustomName(entity.getCustomName());
            newEntity.setCustomNameVisible(entity.isCustomNameVisible());
            newEntity.setPersistenceRequired();
        }

        if (entity instanceof Mob mob) {
            newEntity.setNoAi(mob.isNoAi());
            newEntity.setLeftHanded(mob.isLeftHanded());
        }

        if (entity instanceof ChangedEntity changedEntity) {
            newEntity.copyTraitsFrom(IAbstractChangedEntity.forEntity(changedEntity));
        }

        IAbstractChangedEntity abstraction = IAbstractChangedEntity.forEntity(newEntity);
        if (entity instanceof Player player) {
            newEntity.getBasicPlayerInfo().copyFrom(((PlayerDataExtension) player).getBasicPlayerInfo());
            if (ProcessTransfur.isPlayerTransfurred(player))
                newEntity.copyTraitsFrom(IAbstractChangedEntity.forPlayer(player));

            // Cache experience incase killPlayerByTransfur fails
            int experienceLevel = player.experienceLevel;
            float experienceProgress = player.experienceProgress;
            int totalExperience = player.totalExperience;
            takeOldEntityItems(abstraction, entity);
            takeOldEntityExperience(abstraction, entity);
            if (!ProcessTransfur.killPlayerByTransfur(player, cause != null ? cause : newEntity)) {
                var instance = ProcessTransfur.setPlayerTransfurVariant(player, this, TransfurContext.hazard(TransfurCause.GRAB_REPLICATE), 1.0f);
                instance.willSurviveTransfur = true;

                ProcessTransfur.onNewlyTransfurred(IAbstractChangedEntity.forPlayer(player));
                abstraction = IAbstractChangedEntity.forPlayer(player);

                // Take items and XP back
                takeOldEntityItems(abstraction, newEntity);
                player.experienceLevel = experienceLevel;
                player.experienceProgress = experienceProgress;
                player.totalExperience = totalExperience;
                newEntity.discard();
            }
        } else {
            takeOldEntityItems(abstraction, entity);
            takeOldEntityExperience(abstraction, entity);
            entity.discard();
        }

        entity.invulnerableTime = 30;

        return abstraction;
    }

    @Deprecated
    public BreatheMode getBreatheMode() {
        return breatheMode;
    }

    @Deprecated
    public boolean rideable() {
        return AccessoryEntities.INSTANCE.canEntityTypeUseSlot(this.getEntityType()).test(ChangedAccessorySlots.LOWER_BODY.get());
    }

    public static class UniversalAbilitiesEvent extends Event implements IModBusEvent {
        private final List<Function<EntityType<?>, ? extends AbstractAbility<?>>> abilities;

        public UniversalAbilitiesEvent(List<Function<EntityType<?>, ? extends AbstractAbility<?>>> abilities) {
            this.abilities = abilities;
        }

        public void addAbility(Supplier<? extends AbstractAbility<?>> ability) {
            abilities.add(type -> ability.get());
        }

        public void addAbility(Predicate<EntityType<?>> predicate, Supplier<? extends AbstractAbility<?>> ability) {
            abilities.add(type -> predicate.test(type) ? ability.get() : null);
        }

        public void addAbility(Function<EntityType<?>, ? extends AbstractAbility<?>> ability) {
            abilities.add(ability);
        }

        public Predicate<EntityType<?>> isOfTag(TagKey<EntityType<?>> tag) {
            return type -> type.is(tag);
        }

        public Predicate<EntityType<?>> isNotOfTag(TagKey<EntityType<?>> tag) {
            return type -> !type.is(tag);
        }
    }

    public static class Builder<T extends ChangedEntity> {
        final Supplier<EntityType<T>> entityType;
        BreatheMode breatheMode = BreatheMode.NORMAL;
        boolean reducedFall = false;
        VisionType visionType = VisionType.NORMAL;
        UseItemMode itemUseMode = UseItemMode.NORMAL;
        @Nullable
        BiPredicate<T, PathfinderMob> scares = null;
        TransfurMode transfurMode = TransfurMode.REPLICATION;
        float cameraZOffset = 0.0F;
        ResourceLocation sound = ChangedSounds.TRANSFUR_BY_LATEX.getId();

        List<Supplier<? extends AbstractAbility<?>>> abilities = new ObjectArrayList<>();
        Map<Supplier<VariantFeature>, Double> variantFeatures = new Object2DoubleArrayMap<>();

        public Builder(Supplier<EntityType<T>> entityType) {
            this.entityType = entityType;
            this.scares(AbstractVillager.class, TransfurVariant::shouldScareVillager);
        }

        public void ignored() {
        }

        public static <T extends ChangedEntity> Builder<T> of(Supplier<EntityType<T>> entityType) {
            return new Builder<T>(entityType);
        }

        @Deprecated(forRemoval = true)
        public Builder<T> gills() {
            return gills(false);
        }

        @Deprecated(forRemoval = true)
        public Builder<T> gills(boolean suffocate_on_land) {
            this.breatheMode = suffocate_on_land ? BreatheMode.WATER : BreatheMode.ANY;
            return this;
        }

        public Builder<T> breatheMode(BreatheMode mode) {
            this.breatheMode = mode;
            return this;
        }

        public Builder<T> noVision() {
            this.visionType = VisionType.BLIND;
            return this;
        }

        public Builder<T> noVision(boolean v) {
            this.visionType = v ? VisionType.BLIND : visionType;
            return this;
        }

        public Builder<T> reducedFall(boolean v) {
            this.reducedFall = v;
            return this;
        }

        @Deprecated(forRemoval = true)
        public Builder<T> canClimb() {
            return this;
        }

        @Deprecated(forRemoval = true)
        public Builder<T> canClimb(boolean v) {
            return this;
        }

        public <E extends PathfinderMob> Builder<T> scares(Class<E> type) {
            final BiPredicate<T, PathfinderMob> predicate = (aggressor, target) -> {
                return type.isInstance(target);
            };
            scares = scares == null ? predicate : scares.or(predicate);
            return this;
        }

        public <E extends PathfinderMob> Builder<T> scares(Class<E> type, BiPredicate<T, E> predicate) {
            final BiPredicate<T, PathfinderMob> wrappingPredicate = (aggressor, target) -> {
                return type.isInstance(target) && predicate.test(aggressor, (E) target);
            };
            scares = scares == null ? wrappingPredicate : scares.or(wrappingPredicate);
            return this;
        }

        public Builder<T> scares(List<Class<? extends PathfinderMob>> v) {
            scares = scares.or((aggressor, target) -> {
                for (var clazz : v) {
                    if (clazz.isInstance(target))
                        return true;
                }
                return false;
            });
            return this;
        }

        @Deprecated
        public Builder<T> glide() {
            return glide(true);
        }

        @Deprecated
        public Builder<T> glide(boolean enable) {
            addVariantFeature(ChangedVariantFeatures.FLIGHT_PASSIVE_GLIDE, enable ? 1 : 0);
            return this;
        }

        @Deprecated
        public Builder<T> doubleJump() {
            return extraJumps(1);
        }

        @Deprecated
        public Builder<T> extraJumps(int count) {
            addVariantFeature(ChangedVariantFeatures.MIDAIR_JUMPS, count);
            return this;
        }

        @Deprecated
        public Builder<T> addAbility(Function<EntityType<?>, ? extends AbstractAbility<?>> ability) {
            if (ability != null)
                this.abilities.add(() -> ability.apply(this.entityType.get()));
            return this;
        }

        @Deprecated
        public Builder<T> addAbility(Supplier<? extends AbstractAbility<?>> ability) {
            if (ability != null)
                this.abilities.add(ability);
            return this;
        }

        @Deprecated
        public Builder<T> abilities(List<Supplier<? extends AbstractAbility<?>>> abilities) {
            this.abilities = new ArrayList<>(abilities);
            return this;
        }

        @Deprecated
        public Builder<T> addVariantFeature(Supplier<VariantFeature> variantFeature, double value) {
            if (variantFeature != null) {
                this.variantFeatures.put(variantFeature, value);
            }
            return this;
        }

        @Deprecated
        public Builder<T> variantFeatures(Map<Supplier<VariantFeature>, Double> variantFeatures) {
            this.variantFeatures = variantFeatures;
            return this;
        }

        @Deprecated(forRemoval = true)
        public Builder<T> extraHands() {
            return addAbility(ChangedAbilities.SWITCH_HANDS);
        }

        @Deprecated(forRemoval = true)
        public Builder<T> rideable() {
            return addAbility(ChangedAbilities.ACCESS_CHEST);
        }

        @Deprecated(forRemoval = true)
        public Builder<T> absorbing() {
            return transfurMode(TransfurMode.ABSORPTION);
        }

        @Deprecated(forRemoval = true)
        public Builder<T> replicating() {
            return transfurMode(TransfurMode.REPLICATION);
        }

        public Builder<T> nightVision() {
            this.visionType = VisionType.NIGHT_VISION;
            return this;
        }

        public Builder<T> nightVision(boolean v) {
            this.visionType = v ? VisionType.NIGHT_VISION : visionType;
            return this;
        }

        public Builder<T> visionType(VisionType type) {
            this.visionType = type;
            return this;
        }

        @Deprecated(forRemoval = true)
        public Builder<T> weakMining() {
            return this;
        }

        @Deprecated(forRemoval = true)
        public Builder<T> weakMining(boolean v) {
            return this;
        }

        /**Use ChangedAttributes.MINING_SPEED to define the transfur mining strength*/
        @Deprecated(forRemoval = true)
        public Builder<T> miningStrength(MiningStrength strength) {
            return this;
        }

        public Builder<T> transfurMode(TransfurMode mode) {
            this.transfurMode = mode;
            return this;
        }

        /**Use EntityShape to define the transfur "legs state"*/
        @Deprecated(forRemoval = true)
        public Builder<T> noLegs() {
            return this;
        }

        /**Use EntityShape to define the transfur "legs state"*/
        @Deprecated(forRemoval = true)
        public Builder<T> hasLegs(boolean v) {
            return this;
        }

        /**Use EntityShape to define the transfur "legs state"*/
        @Deprecated(forRemoval = true)
        public Builder<T> quadrupedal() {
            return this;
        }

        public Builder<T> disableItems() {
            this.itemUseMode = UseItemMode.NONE;
            return this;
        }

        public Builder<T> holdItemsInMouth() {
            this.itemUseMode = UseItemMode.MOUTH;
            return this;
        }

        public Builder<T> itemUseMode(UseItemMode v) {
            this.itemUseMode = v;
            return this;
        }

        public Builder<T> cameraZOffset(float v) {
            this.cameraZOffset = v; return this;
        }

        public Builder<T> sound(ResourceLocation event) {
            this.sound = event; return this;
        }

        public TransfurVariant<T> build() {
            return new TransfurVariant<>(entityType, abilities, variantFeatures, breatheMode,
                    visionType, itemUseMode, scares, transfurMode, cameraZOffset, sound);
        }
    }

    public static <T extends ChangedEntity> TransfurVariant<T> registerSpecial(TransfurVariant<T> variant) {
        SPECIAL_LATEX_FORMS.add(variant.getFormId());
        return variant;
    }

    public static TransfurVariant<?> findEntityTransfurVariant(ChangedEntity entity) {
        for (TransfurVariant<?> variant : ChangedRegistry.TRANSFUR_VARIANT.get().getValues())
            if (variant.ctor != null && variant.ctor.get().equals(entity.getType()))
                return variant;
        return null;
    }

    public static TransfurVariant<?> getEntityVariant(LivingEntity entity) {
        return ProcessTransfur.ifPlayerTransfurred(EntityUtil.playerOrNull(entity),
                TransfurVariantInstance::getParent,
                () -> {
                    if (entity instanceof ChangedEntity changedEntity)
                        return changedEntity.getSelfVariant();
                    return null;
                });
    }

    @Deprecated
    public Pair<Color3, Color3> getColors() {
        var ints = ChangedEntities.getEntityColor(ForgeRegistries.ENTITY_TYPES.getKey(getEntityType()));
        return new Pair<>(
                Color3.fromInt(ints.getFirst()),
                Color3.fromInt(ints.getSecond()));
    }
}
