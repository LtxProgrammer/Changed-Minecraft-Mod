package net.ltxprogrammer.changed;

import net.ltxprogrammer.changed.ability.tree.AbilityRegressConfig;
import net.ltxprogrammer.changed.client.gui.TransfurProgressOverlay;
import net.ltxprogrammer.changed.data.RegistryElementPredicate;
import net.ltxprogrammer.changed.entity.BasicPlayerInfo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

public class ChangedConfig {
    private interface AdditionalData {
        String getName();
        void load(CompoundTag tag);
        void save(CompoundTag tag);
    }

    public interface WrappedConfig<T> extends Supplier<T> {
        T getDefault();
        void save();
        void setValue(T value);
    }

    private static final Logger LOGGER = LogManager.getLogger();
    static final Marker CONFIG = MarkerManager.getMarker("CONFIG");

    public static class Common {
        public final ForgeConfigSpec.ConfigValue<Boolean> downloadPatreonContent;
        public final ForgeConfigSpec.ConfigValue<String> githubDomain;
        public final ForgeConfigSpec.ConfigValue<Boolean> displayPatronage;

        public Common(ForgeConfigSpec.Builder builder) {
            builder.comment("Choose whether this instance will download patreon content. If disabled: this instance will not recognize patrons' rank or special form.");
            downloadPatreonContent = builder.define("downloadPatreonContent", true);
            builder.comment("Choose your domain. Let's you specify a mirror domain if your ISP blocks github (for whatever reason).");
            githubDomain = builder.define("githubDomain", "raw.githubusercontent.com");
            builder.comment("Compatibility is weird, you can disable displaying player's patronage to Changed:MC here.");
            displayPatronage = builder.define("displayPatronage", true);
        }
    }

    public static class Client implements AdditionalData {
        public final ForgeConfigSpec.ConfigValue<Boolean> showContentWarning;
        public final ForgeConfigSpec.ConfigValue<Boolean> useGoopyInventory;
        public final ForgeConfigSpec.ConfigValue<Boolean> useGoopyHearts;
        public final ForgeConfigSpec.ConfigValue<Boolean> useBlinkingEyes;
        public final ForgeConfigSpec.ConfigValue<Boolean> cacheGeneratedTextures;
        public final ForgeConfigSpec.ConfigValue<Boolean> memCacheBaseImages;
        public final ForgeConfigSpec.ConfigValue<Boolean> generateUniqueTexturesForAllBlocks;
        public final ForgeConfigSpec.ConfigValue<Boolean> fastAndCheapLatexBlocks;
        public final ForgeConfigSpec.ConfigValue<TransfurProgressOverlay.Position> transfurMeterPosition;
        public final ForgeConfigSpec.ConfigValue<Boolean> renderDripParticlesWithNormal;
        public final ForgeConfigSpec.ConfigValue<Boolean> latexBlocksDrip;

        public final BasicPlayerInfo basicPlayerInfo = new BasicPlayerInfo();

        public Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Show content warning on launch (Disables automatically)");
            showContentWarning = builder.define("showContentWarning", true);
            builder.comment("Enable/disable the gooey inventory");
            useGoopyInventory = builder.define("useGooeyInventory", true);
            builder.comment("Enable/disable the gooey hearts");
            useGoopyHearts = builder.define("useGoopyHearts", true);
            builder.comment("Enable/disable compatible models to blink intermittently");
            useBlinkingEyes = builder.define("useBlinkingEyes", false);
            builder.comment("Caching generated latex covering textures will decrease load time, but will disable recreating the cache if you change resource packs. This cache is stored on your disk. It's recommended to enable this while loading large modpacks");
            cacheGeneratedTextures = builder.define("cacheGeneratedTextures", true);
            builder.comment("While generating textures, the generator will store all used block textures in memory until all textures are generated. It's recommended to disable this while loading large modpacks");
            memCacheBaseImages = builder.define("memCacheBaseImages", true);
            builder.comment("Large modpacks will eat up all your memory if unique textures are generated for every block, this will apply a generic texture for all cube like models");
            generateUniqueTexturesForAllBlocks = builder.define("generateUniqueTexturesForAllBlocks", true);
            builder.comment("Got a lot of mods? Unique model generation will be limited to minecraft and changed");
            fastAndCheapLatexBlocks = builder.define("fastAndCheapLatexBlocks", false);
            builder.comment("Specify the location of the transfur meter");
            transfurMeterPosition = builder.defineEnum("transfurMeterPosition", TransfurProgressOverlay.Position.BOTTOM_LEFT);
            builder.comment("Disable this to test fix for black drip particles (https://github.com/LtxProgrammer/Changed-Minecraft-Mod/issues/1291)");
            renderDripParticlesWithNormal = builder.define("renderDripParticlesWithNormal", true);
            builder.comment("Should latex blocks and latex covered blocks drip latex");
            latexBlocksDrip = builder.define("latexBlocksDrip", true);
        }

        @Override
        public String getName() {
            return "client";
        }

        @Override
        public void load(CompoundTag tag) {
            basicPlayerInfo.load(tag.getCompound("basicPlayerInfo"));
        }

        @Override
        public void save(CompoundTag tag) {
            var bpi = new CompoundTag();
            basicPlayerInfo.save(bpi);
            tag.put("basicPlayerInfo", bpi);
        }
    }

    public static class Server {
        public final ForgeConfigSpec.ConfigValue<Boolean> showTFNametags;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> blacklistCoverBlocks;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> whitelistCoverBlocks;
        public final ForgeConfigSpec.ConfigValue<Boolean> playerControllingAbilities;
        public final ForgeConfigSpec.ConfigValue<Boolean> isGrabEnabled;
        public final ForgeConfigSpec.ConfigValue<Double> bpiSizeMinimum;
        public final ForgeConfigSpec.ConfigValue<Double> bpiSizeMaximum;
        public final ForgeConfigSpec.ConfigValue<Double> bpiSizeMinimumNPC;
        public final ForgeConfigSpec.ConfigValue<Double> bpiSizeMaximumNPC;
        public final ForgeConfigSpec.ConfigValue<Boolean> debugFacilitiesEnabled;
        public final ForgeConfigSpec.ConfigValue<Boolean> unlimitedLatexSpread;
        public final ForgeConfigSpec.ConfigValue<Boolean> doMobAssimilation;
        public final ForgeConfigSpec.ConfigValue<Boolean> requireRecipeToInfuseVariants;

        public final ForgeConfigSpec.ConfigValue<Integer> facilityGenerateDepth;
        public final ForgeConfigSpec.ConfigValue<Integer> facilityRollForSizeAttempts;
        public final ForgeConfigSpec.ConfigValue<Integer> facilityPlacementAttemptsPerPieceType;

        public final WrappedConfig<AbilityRegressConfig> regressOnDeath;
        public final WrappedConfig<AbilityRegressConfig> regressOnUntf;

        public final ForgeConfigSpec.ConfigValue<Boolean> changedEntitySpawnEnabled;

        public Server(ForgeConfigSpec.Builder builder) {
            builder.comment("Should transfurred players have a nametag");
            showTFNametags = builder.define("showTFNametags", true);
            builder.comment("Blacklist any blocks from being covered. Acceptable formats: \"@modid\", \"#tag\", \"modid:block_id\"");
            blacklistCoverBlocks = builder.defineList("blacklistCoverBlocks", List::of, RegistryElementPredicate::isValidSyntax);
            builder.comment("Overrides any matches found in blacklistCoverBlocks. If the blacklist is empty, any blocks not in this list will not cover");
            whitelistCoverBlocks = builder.defineList("whitelistCoverBlocks", List::of, RegistryElementPredicate::isValidSyntax);
            builder.comment("Can latex abilities (hypno, siren) affect players.");
            playerControllingAbilities = builder.define("playerControllingAbilities", true);
            builder.comment("Can latexes use the grab ability on players.");
            isGrabEnabled = builder.define("isGrabEnabled", true);
            builder.comment("Acceptable model scaling through BPI, minimum value (Default: -5%)");
            bpiSizeMinimum = builder.defineInRange("bpiSizeMinimum", 0.95, 0.05, 1024.0);
            builder.comment("Acceptable model scaling through BPI, maximum value (Default: +5%)");
            bpiSizeMaximum = builder.defineInRange("bpiSizeMaximum", 1.05, 0.05, 1024.0);
            builder.comment("Acceptable model scaling through BPI when an NPC is spawned, minimum value (Default: -5%)");
            bpiSizeMinimumNPC = builder.defineInRange("bpiSizeMinimumNPC", 0.95, 0.05, 1024.0);
            builder.comment("Acceptable model scaling through BPI when an NPC is spawned, maximum value (Default: +5%)");
            bpiSizeMaximumNPC = builder.defineInRange("bpiSizeMaximumNPC", 1.05, 0.05, 1024.0);
            builder.comment("Should the server broadcast facility debug info.");
            debugFacilitiesEnabled = builder.define("debugFacilitiesEnabled", false);
            builder.comment("Should latex spread not be limited around a source.");
            unlimitedLatexSpread = builder.define("unlimitedLatexSpread", false);
            builder.comment("Should latexes be able to assimilate certain mobs to become a transfur source.");
            doMobAssimilation = builder.define("doMobAssimilation", true);
            builder.comment("Should a player be required to have a recipe to infuse transfur variants.");
            requireRecipeToInfuseVariants = builder.define("requireRecipeToInfuseVariants", false);

            builder.comment("How many pieces deep should the facility generator generate for (Higher = larger, takes way longer to generate).");
            facilityGenerateDepth = builder.defineInRange("facility.generateDepth", 20, 1, 64);
            builder.comment("How many times should the facility generator generate the same facility to maximize size (Lower = faster).");
            facilityRollForSizeAttempts = builder.defineInRange("facility.rollForSizeAttempts", 1, 1, 256);
            builder.comment("How many attempts should the facility generator try to place pieces before giving up (Lower = faster).");
            facilityPlacementAttemptsPerPieceType = builder.defineInRange("facility.placementAttemptsPerPieceType", 8, 1, 256);

            regressOnDeath = AbilityRegressConfig.createConfig(builder, "abilityRegressOnDeath", AbilityRegressConfig.DEFAULT);
            regressOnUntf = AbilityRegressConfig.createConfig(builder, "abilityRegressOnUntf", AbilityRegressConfig.DEFAULT);

            builder.comment("Master switch for disabling latex spawns");
            builder.comment("Note: Might not work for entities from addon mods, if the author overrides spawn checking method");
            builder.comment("Default: true");
            changedEntitySpawnEnabled = builder.define("changedEntitySpawnEnabled", true);
        }

        public Stream<RegistryElementPredicate<Block>> getBlacklistedCoverBlocks() {
            return blacklistCoverBlocks.get().stream().map(s -> RegistryElementPredicate.parseString(ForgeRegistries.BLOCKS, s));
        }

        public Stream<RegistryElementPredicate<Block>> getWhitelistedCoverBlocks() {
            return whitelistCoverBlocks.get().stream().map(s -> RegistryElementPredicate.parseString(ForgeRegistries.BLOCKS, s));
        }

        public boolean canBlockBeCovered(Block block) {
            if (!whitelistCoverBlocks.get().isEmpty() && getWhitelistedCoverBlocks().anyMatch(pred -> pred.test(block)))
                return true;
            if (!blacklistCoverBlocks.get().isEmpty() && getBlacklistedCoverBlocks().anyMatch(pred -> pred.test(block)))
                return false;
            return !blacklistCoverBlocks.get().isEmpty() || whitelistCoverBlocks.get().isEmpty();
        }
    }

    private final Pair<Common, ForgeConfigSpec> commonPair;
    private final Pair<Client, ForgeConfigSpec> clientPair;
    private final Pair<Server, ForgeConfigSpec> serverPair;
    private final List<AdditionalData> additionalDataList = new ArrayList<>();
    public final Common common;
    public final Client client;
    public final Server server;

    public void saveAdditionalData() {
        additionalDataList.forEach(data -> {
            var path = FMLPaths.CONFIGDIR.get().resolve(Changed.MODID).resolve(data.getName() + ".nbt");
            try {
                var tag = new CompoundTag();
                data.save(tag);
                path.getParent().toFile().mkdirs();
                NbtIo.writeCompressed(tag, path.toFile());
            } catch (IOException ex) {
                Changed.LOGGER.error("Failed to write data for \"{}\"", data.getName());
                ex.printStackTrace();
            }
        });
    }

    public void updateAdditionalData() {
        additionalDataList.forEach(data -> {
            var path = FMLPaths.CONFIGDIR.get().resolve(Changed.MODID).resolve(data.getName() + ".nbt");
            try {
                var tag = NbtIo.readCompressed(path.toFile());
                data.load(tag);
            } catch (IOException e) {
                Changed.LOGGER.warn("Data file missing or corrupted for \"{}\", initializing on defaults", data.getName());

                try {
                    var tag = new CompoundTag();
                    data.save(tag);
                    path.getParent().toFile().mkdirs();
                    NbtIo.writeCompressed(tag, path.toFile());
                } catch (IOException ex) {
                    Changed.LOGGER.error("Failed to write defaults for \"{}\"", data.getName());
                    ex.printStackTrace();
                }
            }
        });
    }

    public ChangedConfig(ModLoadingContext context) {
        commonPair = new ForgeConfigSpec.Builder()
                .configure(Common::new);
        clientPair = new ForgeConfigSpec.Builder()
                .configure(Client::new);
        serverPair = new ForgeConfigSpec.Builder()
                .configure(Server::new);

        additionalDataList.add(clientPair.getLeft());

        context.registerConfig(ModConfig.Type.COMMON, commonPair.getRight());
        context.registerConfig(ModConfig.Type.CLIENT, clientPair.getRight());
        context.registerConfig(ModConfig.Type.SERVER, serverPair.getRight());
        common = commonPair.getLeft();
        client = clientPair.getLeft();
        server = serverPair.getLeft();

        updateAdditionalData();
    }
}
