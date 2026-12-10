package net.onixary.shapeShifterCurseFabric;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.Toml4jConfigSerializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.additional_power.*;
import net.onixary.shapeShifterCurseFabric.advancement.*;
import net.onixary.shapeShifterCurseFabric.advancement.misc.CriterionAdditions;
import net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock;
import net.onixary.shapeShifterCurseFabric.command.FormArgumentType;
import net.onixary.shapeShifterCurseFabric.command.MiscArgumentType;
import net.onixary.shapeShifterCurseFabric.command.ShapeShifterCurseCommand;
import net.onixary.shapeShifterCurseFabric.config.ClientConfig;
import net.onixary.shapeShifterCurseFabric.config.CommonConfig;
import net.onixary.shapeShifterCurseFabric.config.PlayerCustomConfig;
import net.onixary.shapeShifterCurseFabric.cursed_moon.CursedMoon;
import net.onixary.shapeShifterCurseFabric.custom_ui.RegMenuType;
import net.onixary.shapeShifterCurseFabric.entity.RegCustomEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.RegTransformativeEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.RegTransformativeEntitySpawnEgg;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.TransformativeEntitySpawning;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.axolotl.TransformativeAxolotlEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.bat.TransformativeBatEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer.TransformativeDeerEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.ocelot.TransformativeOcelotEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.spider.TransformativeSpiderEntity;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.wolf.TransformativeWolfEntity;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.items.RegCustomPotions;
import net.onixary.shapeShifterCurseFabric.mana.ManaRegistries;
import net.onixary.shapeShifterCurseFabric.mana.ManaUtils;
import net.onixary.shapeShifterCurseFabric.minion.MinionRegister;
import net.onixary.shapeShifterCurseFabric.networking.ModPacketsC2S;
import net.onixary.shapeShifterCurseFabric.networking.ModPacketsS2CServer;
import net.onixary.shapeShifterCurseFabric.networking.NetworkRegistrationSelfCheck;
import net.onixary.shapeShifterCurseFabric.player_animation.form_animation.AnimationTransform;
import net.onixary.shapeShifterCurseFabric.player_form.FormDataPackReloadListener;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.InstinctUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import net.onixary.shapeShifterCurseFabric.player_form.utils.TransformManager;
import net.onixary.shapeShifterCurseFabric.recipes.BrewingRecipeReloadListener;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeSerializerRegister;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.altar.RegBuiltinAlterRecipe;
import net.onixary.shapeShifterCurseFabric.screen_effect.TransformOverlay;
import net.onixary.shapeShifterCurseFabric.sound.RegCustomSound;
import net.onixary.shapeShifterCurseFabric.status_effects.RegOtherStatusEffects;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusEffect;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusPotionEffect;
import net.onixary.shapeShifterCurseFabric.status_effects.attachment.EffectManager;
import net.onixary.shapeShifterCurseFabric.util.Accessory.AccessoryUtils;
import net.onixary.shapeShifterCurseFabric.util.Accessory.DefaultAccessory;
import net.onixary.shapeShifterCurseFabric.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


public class ShapeShifterCurseFabric implements ModInitializer {

    public static final String MOD_ID = "shape-shifter-curse";
    public static final Boolean IS_CONNECTOR_VERSION = false;  // 互联版本为true 用于区分版本

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Path MOD_LOCAL_DATA_STORAGE = Path.of("ssc_data");

    public static PlayerCustomConfig playerCustomConfig;
    public static ClientConfig clientConfig;
    public static CommonConfig commonConfig;

    // 用于在游戏内测试调参用的临时变量
    public static Vec3 feralItemCenter = new Vec3(0.0F, 0.0F, 0.0F);
    public static Vec3 feralItemPosOffset = new Vec3(0.0F, 0.0F, 0.0F);
    public static float feralItemEulerX = 0.0F;

    // Reg custom advancement criterion
    public static final OnEnableMod ON_ENABLE_MOD = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnEnableMod.ID, new OnEnableMod());
    public static final OnOpenBookOfShapeShifter ON_OPEN_BOOK_OF_SHAPE_SHIFTER = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnOpenBookOfShapeShifter.ID, new OnOpenBookOfShapeShifter());
    public static final OnEndCursedMoon ON_END_CURSED_MOON = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnEndCursedMoon.ID, new OnEndCursedMoon());
    public static final OnEndCursedMoonCured ON_END_CURSED_MOON_CURED = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnEndCursedMoonCured.ID, new OnEndCursedMoonCured());
    public static final OnEndCursedMoonCuredForm2 ON_END_CURSED_MOON_CURED_FORM_2 = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnEndCursedMoonCuredForm2.ID, new OnEndCursedMoonCuredForm2());
    public static final OnGetTransformEffect ON_GET_TRANSFORM_EFFECT = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnGetTransformEffect.ID, new OnGetTransformEffect());
    public static final OnSleepWhenHaveTransformEffect ON_SLEEP_WHEN_HAVE_TRANSFORM_EFFECT = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnSleepWhenHaveTransformEffect.ID, new OnSleepWhenHaveTransformEffect());
    public static final OnTransformByCatalyst ON_TRANSFORM_BY_CATALYST = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTransformByCatalyst.ID, new OnTransformByCatalyst());
    public static final OnTransformByCure ON_TRANSFORM_BY_CURE = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTransformByCure.ID, new OnTransformByCure());
    public static final OnUseGoldenApple ON_USE_GOLDEN_APPLE = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnUseGoldenApple.ID, new OnUseGoldenApple());
    public static final OnTransformByCureFinal ON_TRANSFORM_BY_CURE_FINAL = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTransformByCureFinal.ID, new OnTransformByCureFinal());
    public static final OnTransformEffectFade ON_TRANSFORM_EFFECT_FADE = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTransformEffectFade.ID, new OnTransformEffectFade());
    public static final OnTriggerCursedMoon ON_TRIGGER_CURSED_MOON = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTriggerCursedMoon.ID, new OnTriggerCursedMoon());
    public static final OnTriggerCursedMoonForm2 ON_TRIGGER_CURSED_MOON_FORM_2 = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnTriggerCursedMoonForm2.ID, new OnTriggerCursedMoonForm2());
    public static final OnFirstJoinWithMod ON_FIRST_JOIN_WITH_MOD = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnFirstJoinWithMod.ID, new OnFirstJoinWithMod());
    public static final OnFirstTransformEnableFormList ON_FIRST_TRANSFORM_ENABLE_FORM_LIST = Registry.register(BuiltInRegistries.TRIGGER_TYPES, OnFirstTransformEnableFormList.ID, new OnFirstTransformEnableFormList());

    public static final CriterionAdditions.OnTransformForm ON_TRANSFORM_FORM = Registry.register(BuiltInRegistries.TRIGGER_TYPES, CriterionAdditions.OnTransformForm.ID, CriterionAdditions.createOnTransformForm());
    public static final CriterionAdditions.OnWebEntity ON_WEB_ENTITY = Registry.register(BuiltInRegistries.TRIGGER_TYPES, CriterionAdditions.OnWebEntity.ID, CriterionAdditions.createOnWebEntity());

    // Reg custom entities
    private static ResourceKey<EntityType<?>> entityKey(String path) {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, path));
    }

    public static ResourceKey<Block> blockKey(String path) {
        return ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, path));
    }

    // Bat
    public static final EntityType<TransformativeBatEntity> T_BAT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_bat"),
            EntityType.Builder.of(TransformativeBatEntity::new, MobCategory.AMBIENT)
                    .sized(0.5F, 0.9F)
                    .build(entityKey("t_bat"))
    );
    // Axolotl
    public static final EntityType<TransformativeAxolotlEntity> T_AXOLOTL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_axolotl"),
            EntityType.Builder.of(TransformativeAxolotlEntity::new, MobCategory.AXOLOTLS)
                    .sized(0.75F, 0.42F)
                    .build(entityKey("t_axolotl"))
    );
    // Ocelot
    public static final EntityType<TransformativeOcelotEntity> T_OCELOT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_ocelot"),
            EntityType.Builder.of(TransformativeOcelotEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.7F)
                    .build(entityKey("t_ocelot"))
    );

    public static final EntityType<TransformativeWolfEntity> T_WOLF = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_wolf"),
            EntityType.Builder.of(TransformativeWolfEntity::new, MobCategory.CREATURE)
                .sized(0.6F, 0.85F)
                .build(entityKey("t_wolf"))
    );

    public static final EntityType<TransformativeSpiderEntity> T_SPIDER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_spider"),
            EntityType.Builder.of(TransformativeSpiderEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 0.9F)
                    .build(entityKey("t_spider"))
    );

    public static final EntityType<TransformativeDeerEntity> T_DEER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "t_deer"),
            EntityType.Builder.of(TransformativeDeerEntity::new, MobCategory.CREATURE)
                    .sized(0.7F, 1.4F)
                    .build(entityKey("t_deer"))
    );


    private int save_timer = 0;


    public static Identifier identifier(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }


    /**
     * 注册动画系统
     * 这个方法需要在服务端也执行，以确保变换动画能够正确同步
     */
    private static void registerAnimations() {
        try {
            // 注册变换动画
            AnimationTransform.registerAnims();
            LOGGER.info("Transform animations registered successfully");
        } catch (Exception e) {
            LOGGER.warn("Failed to register transform animations: " + e.getMessage());
        }
    }

    @Override
    public void onInitialize() {
        // PlayerDataStorage.initialize(); // 移除这行，因为这里还没有服务器实例
        RegCustomItem.initialize();
        RegCustomBlock.initialize();
        RegTransformativeEntitySpawnEgg.initialize();
        RegTStatusEffect.initialize();
        RegTStatusPotionEffect.initialize();
        PlayerEventHandler.register();
        RegTransformativeEntity.register();
        RegOtherStatusEffects.initialize();
        TransformativeEntitySpawning.addEntitySpawns();
        BatAttachEventHandler.register();
        RegCustomEntity.init();
        RegCustomSound.init();
        // 注册动画（需要在服务端也执行以支持变换动画的同步）
        registerAnimations();

        AdditionalEntityConditions.register();
        AdditionalItemCondition.register();
        AdditionalPowers.register();
        AdditionalEntityActions.register();

        // 注册召唤物属性
        MinionRegister.register();

        AttackEntityDataTracker.init();
        ModGameRules.register();

        // 注册配置文件
        AutoConfig.register(PlayerCustomConfig.class, Toml4jConfigSerializer::new);  // 客户端配置
        playerCustomConfig = AutoConfig.getConfigHolder(PlayerCustomConfig.class).getConfig();
        AutoConfig.register(ClientConfig.class, Toml4jConfigSerializer::new);  // 客户端配置
        clientConfig = AutoConfig.getConfigHolder(ClientConfig.class).getConfig();
        AutoConfig.register(CommonConfig.class, Toml4jConfigSerializer::new);  // 双端配置
        commonConfig = AutoConfig.getConfigHolder(CommonConfig.class).getConfig();

        // network package
        ModPacketsC2S.register();
        ModPacketsS2CServer.registerServerS2C();
        NetworkRegistrationSelfCheck.registerServer();

        //TransformFX.INSTANCE.registerCallbacks();
        TransformOverlay.INSTANCE.init();
        save_timer = 0;

        // Reg potions
        RegCustomPotions.registerPotions();
        RegCustomPotions.registerPotionsRecipes();

        RecipeSerializerRegister.register();
        RecipeUtils.register();
        RegMenuType.AltarCraftUI.hashCode();

        ManaRegistries.register();
        DefaultAccessory.init();
        RegMenuType.init();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // 获取主世界作为默认世界
            ServerLevel overworld = server.overworld();
            // 更新Patron状态
            PatronUtils.OnServerLoad(server);
            TransformManager.onServerInit();
            InstinctUtils.onServerInit();
            AccessoryUtils.onStartServer();
        });
        // 获取动态Form(DataPack)
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FormDataPackReloadListener());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new TrinketDataPackReloadListener());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new BrewingRecipeReloadListener());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> server.getPlayerList().getPlayers().forEach((player) -> {
            ModPacketsS2CServer.updateDynamicForm(player);
            PlayerFormComponent component = PlayerFormComponent.COMPONENT.get(player);
            IForm newForm = RegPlayerForms.getPlayerForm(component.nowFormID);
            if (newForm == null) {
                FormUtils._loadForm(player, component.getFallbackForm(), true);
            } else if (newForm != component.nowForm) {
                FormUtils._loadForm(player, newForm, true);
            }
        }));
        initLocalDataStorage();

        // Reg origins content

        // do not reset effect when player respawn or enter hell

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ShapeShifterCurseCommand.register(dispatcher));
        ArgumentTypeRegistry.registerArgumentType(
                Identifier.fromNamespaceAndPath(MOD_ID, "form_argument_type"),
                FormArgumentType.class,
                new FormArgumentType.Form_ArgumentType_Serializer()
        );
        ArgumentTypeRegistry.registerArgumentType(
                Identifier.fromNamespaceAndPath(MOD_ID, "string_enum_argument_type"),
                MiscArgumentType.Enum_ArgumentType.class,
                new MiscArgumentType.Enum_ArgumentType_Serializer()
        );
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Player player = handler.player;
            // 清空玩家召唤物
            MinionRegister.DisSpawnAllMinion(player);
            // 由CCA+原版存储代替
            // LOGGER.info("Player disconnect, save attachment");
            // saveCurrentAttachment(server.getOverworld(), player);
            //saveForm(player);
            // saveInstinctComp(player);
        });

        // Reg listeners
        ServerTickEvents.END_SERVER_TICK.register(this::onPlayerServerTick);
        EntitySleepEvents.STOP_SLEEPING.register((entity, world) -> {
            if (entity instanceof Player) {
                onPlayerEndSleeping(entity);
            }
        });


        /// Debug instinct: unregister this to see instinct debug info
        //InstinctDebugHUD.register();

        /*HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            PlayerEntity player = MinecraftClient.getInstance().player;
            if (player != null) {
                for (StatusEffectInstance effect : player.getStatusEffects()) {
                    if (effect.getEffectType() instanceof BaseTransformativeStatusEffect) {
                        Text description = Text.translatable(effect.getEffectType().getTranslationKey() + ".description");
                        drawContext.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, description, 0, 0, 0xFFFFFF);
                    }
                }
            }
        });*/
        //TStatusHUDHandler.register();

        /*EntityModelLayerRegistry.registerModelLayer(T_BAT_LAYER, BatEntityModel::getTexturedModelData);

        // entity spawn replacer
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof BatEntity) {
                // 50% 概率替换为自定义蝙蝠
                if (world.getRandom().nextFloat() < 0.5f) {
                    TransformativeBatEntity customBat = new TransformativeBatEntity(
                            T_BAT, world
                    );
                    customBat.refreshPositionAndAngles(
                            entity.getX(), entity.getY(), entity.getZ(),
                            entity.getYaw(), entity.getPitch()
                    );
                    world.spawnEntity(customBat);
                    entity.discard(); // 移除原版蝙蝠
                }
            }
        });*/


        //LOGGER.info(CONFIG.keepOriginalSkin() ? "Original skin will be kept." : "Override skin");

        LOGGER.info("Shape Shifter Curse loaded, Channel: {}, Channel Version: {}, IsConnectorVersion: {}", SSCCustomDataReader.Channel, SSCCustomDataReader.ChannelVersion, IS_CONNECTOR_VERSION);
    }

    private void initLocalDataStorage() {
        if (!PatronUtils.EnablePatronFeature) {
            return;
        }
        File dataFolder = MOD_LOCAL_DATA_STORAGE.toFile();
        if (!dataFolder.isDirectory()) {
            try {
                Files.createDirectories(dataFolder.toPath());
            } catch (IOException e) {
                LOGGER.error("Failed to create local data storage folder", e);
            }
        }
    }

    private void onPlayerEndSleeping(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            // handle transformative effects
            //LOGGER.info(EffectManager.EFFECT_ATTACHMENT.toString());
            //PlayerEffectAttachment attachment = player.getAttached(EffectManager.EFFECT_ATTACHMENT);
            //LOGGER.info(attachment == null? "attachment is null" : attachment.currentEffect.toString());
            // 不用检测诅咒之月状态--作为一个特性还挺有意思的
            if (EffectManager.hasTransformativeEffect(player)) {
                EffectManager.ActiveTransformativeEffect(player);
                // 触发自定义成就
                ON_SLEEP_WHEN_HAVE_TRANSFORM_EFFECT.trigger(player);
                player.sendSystemMessage(Component.translatable("info.shape-shifter-curse.origin_form_sleep_when_attached").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    private void onPlayerServerTick(MinecraftServer minecraftServer) {
        List<ServerPlayer> players = minecraftServer.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        TransformManager.serverTick(minecraftServer);
        CursedMoon.serverTick(minecraftServer);
        InstinctUtils.serverTick(minecraftServer);

        for(ServerPlayer player : players) {
            // handle instinct tick
            TickManager.tickServerAll();

            // CustomEdiblePower Tick
            CustomEdiblePower.OnServerTick(player);

            // Mana System
            ManaUtils.manaTick(player);

            /* 重构后不需要了 仅用于参考旧实现逻辑
            // handle transformative effects tick
            PlayerEffectAttachment attachment = player.getAttached(EffectManager.EFFECT_ATTACHMENT);
            if (attachment != null && attachment.currentEffect != null) {
                //LOGGER.info("Effect tick");
                attachment.remainingTicks--;
                if (attachment.remainingTicks <= 0) {
                    // 取消效果
                    cancelEffect(player);
                    // 触发自定义成就
                    ShapeShifterCurseFabric.ON_TRANSFORM_EFFECT_FADE.trigger(player);
                }
            }

            // save every 5 sec
            save_timer += 1;
            if(save_timer >= 100) {
                //LOGGER.info("Player paused, save attachment");
                // 重新给与玩家视觉效果，以防其被奶桶等消除
                if(attachment != null && attachment.currentToForm != null){
                    if(!player.hasStatusEffect(attachment.currentRegEffect)){
                        loadEffect(player, attachment);
                    }
                }
                saveCurrentAttachment(minecraftServer.getOverworld(), player);
                saveForm(player);
                save_timer = 0;
            }
             */
        }
    }

    // 用于实现一些日志功能 仅用于特定日志 禁止用于其他用途 防止造成开发环境混乱
    public static boolean IsDevelopmentEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }
}