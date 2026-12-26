package incari.client.modules;

import incari.client.platform.ClientPlatform;
import incari.client.singleplayer.WorkerWorlds;
import incari.client.ui.SmoothFont;
import incari.client.ui.Theme;
import incari.framework.event.PacketEvent;
import incari.framework.game.EffectCategory;
import incari.framework.game.EffectView;
import incari.framework.game.EquipmentSlot;
import incari.framework.game.Game;
import incari.framework.game.GameKey;
import incari.framework.game.GameOption;
import incari.framework.game.Hitboxes;
import incari.framework.game.ItemView;
import incari.framework.game.NoRender;
import incari.framework.game.Perspective;
import incari.framework.game.PlayerView;
import incari.framework.game.ThemeColors;
import incari.framework.game.UiFont;
import incari.framework.game.Weather;
import incari.framework.waypoint.Waypoint;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import meteorport.MeteorGame;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * The game as modules see it ({@link Game}, ADR 0050): the local player's place, equipment and
 * effects through reused views, the world they're in, the options a module may hold, a made-up
 * player for the HUD editor, and the waypoint screens (ADR 0051).
 * Game and render thread; the HUD reads the player a few dozen times a second, so nothing here
 * allocates once an effect's name is known.
 */
final class ModuleGame implements Game, MeteorGame {

    /** Longest-lasting first, as the game's HUD orders them. */
    private static final Comparator<MobEffectInstance> ORDER = Collections.reverseOrder();

    /** Made once: {@code values()} copies its array each call. */
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    /** One toast for modules' messages: a new one replaces the last instead of queueing behind it. */
    private static final SystemToast.SystemToastId MESSAGE = new SystemToast.SystemToastId();

    private final Player real = new Player();

    private final ModuleBlocks blocks = new ModuleBlocks();
    private @Nullable Player sample;

    /** Effect names in the language they were made in. */
    private final Map<Holder<MobEffect>, String> names = new HashMap<>();

    private String namesLanguage = "";

    /** Biome names in the language they were made in. */
    private final Map<Holder<Biome>, String> biomes = new HashMap<>();

    private String biomesLanguage = "";

    /** One view per item id, for {@link #item(String)}. */
    private final Map<String, Item> icons = new HashMap<>();

    /** Each key's short name, by what it's bound to ({@code KeyMapping.saveString}). */
    private final Map<String, String> keyNames = new HashMap<>();

    /** The keyboard layout and language {@link #keyNames} were made in. */
    private int keyNamesLayout;

    private String keyNamesLanguage = "";

    /** Goes up whenever the keyboard layout's key names change ({@link #keymapChanged}). */
    private static int keymapRevision;

    /** Goes up every client tick ({@link #newTick}): a view refreshed since, at this frame's partial tick, is current. */
    private static int tick;

    /** The client-side blocks the ghost tools removed or replaced, and what was there (the ghost command). */
    private static final Map<BlockPos, BlockState> GHOSTS = new HashMap<>();

    /** The screen and container {@link #saveGui} closed without a packet, for {@link #restoreGui()}. */
    private static @Nullable AbstractContainerScreen<?> savedScreen;

    /** The container {@link #saveGui} kept live on the server, for {@link #restoreGui()}. */
    private static @Nullable AbstractContainerMenu savedMenu;

    @Override
    public @Nullable PlayerView player() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        real.refreshIfStale(player);
        return real;
    }

    /**
     * From {@code IncariModules}, at the start of each client tick: the player's view is refreshed the
     * next time it's asked for. Within a frame it's refreshed once, however many modules ask.
     */
    static void newTick() {
        tick++;
    }

    @Override
    public PlayerView samplePlayer() {
        Player current = sample;
        if (current == null) {
            current = new Player();
            current.sample();
            sample = current;
        }
        return current;
    }

    @Override
    public @Nullable String world() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        IntegratedServer integrated = minecraft.getSingleplayerServer();
        if (integrated != null) {
            Path folder = integrated
                    .getWorldPath(LevelResource.ROOT)
                    .toAbsolutePath()
                    .normalize()
                    .getFileName();
            return localWorld(folder == null ? "" : folder.toString());
        }
        String worker = WorkerWorlds.worldFolder();
        if (worker != null) {
            return localWorld(worker);
        }
        ServerData server = minecraft.getCurrentServer();
        return server == null ? null : "server/" + server.ip.toLowerCase(Locale.ROOT);
    }

    /** {@link #world()}'s name for the singleplayer world in {@code folder} (the save's folder name). */
    static String localWorld(String folder) {
        return "world/" + folder;
    }

    @Override
    public void openWaypoints() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new WaypointListScreen(minecraft.gui.screen(), IncariModules.system()));
    }

    @Override
    public void editWaypoint(Waypoint waypoint, boolean adding) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(
                new WaypointEditScreen(minecraft.gui.screen(), IncariModules.system(), waypoint, adding));
    }

    @Override
    public void openWorldMap() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.player != null) {
            minecraft.gui.setScreen(new WorldMapScreen(minecraft.gui.screen(), IncariModules.system()));
        }
    }

    @Override
    public void rememberMap(boolean remember) {
        MapMemory.setRemember(remember);
    }

    @Override
    public double option(GameOption option) {
        if (option == GameOption.ATTACK_INDICATOR) {
            return switch (Minecraft.getInstance().options.attackIndicator().get()) {
                case OFF -> 0;
                case CROSSHAIR -> 1;
                case HOTBAR -> 2;
            };
        }
        return instance(option).get();
    }

    @Override
    public void setOption(GameOption option, double value) {
        if (option == GameOption.ATTACK_INDICATOR) {
            long index = Math.round(value);
            Minecraft.getInstance()
                    .options
                    .attackIndicator()
                    .set(
                            index == 0
                                    ? AttackIndicatorStatus.OFF
                                    : index == 2 ? AttackIndicatorStatus.HOTBAR : AttackIndicatorStatus.CROSSHAIR);
        } else {
            instance(option).set(value);
        }
        Minecraft.getInstance().options.save();
    }

    @Override
    public boolean packSelected(String packId) {
        // What the Resource Packs screen last saved: a field read and a short list's lookup a tick.
        return Minecraft.getInstance().options.resourcePacks.contains(packId);
    }

    @Override
    public boolean selectPack(String packId, boolean on) {
        // As the Resource Packs screen does it: the pack put at its default place, under packs
        // fixed on top (Incari's), which the repository's addPack would put it over; then the
        // options saved and the resources reloaded.
        Minecraft minecraft = Minecraft.getInstance();
        PackRepository packs = minecraft.getResourcePackRepository();
        Pack pack = packs.getPack(packId);
        if (pack == null) {
            return !on;
        }
        List<Pack> selected = new ArrayList<>(packs.getSelectedPacks());
        boolean changed = selected.contains(pack) != on;
        if (changed) {
            if (on) {
                pack.getDefaultPosition().insert(selected, pack, Pack::selectionConfig, false);
            } else {
                selected.remove(pack);
            }
            List<String> ids = new ArrayList<>(selected.size());
            for (Pack each : selected) {
                ids.add(each.getId());
            }
            packs.setSelected(ids);
            minecraft.options.updateResourcePacks(packs);
        }
        return packSelected(packId) == on;
    }

    @Override
    public float attackStrength() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 1;
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return player.getAttackStrengthScale(partial);
    }

    @Override
    public boolean onTarget() {
        Entity target = Minecraft.getInstance().crosshairPickEntity;
        return target instanceof LivingEntity && target.isAlive();
    }

    @Override
    public Perspective perspective() {
        return switch (Minecraft.getInstance().options.getCameraType()) {
            case FIRST_PERSON -> Perspective.FIRST_PERSON;
            case THIRD_PERSON_BACK -> Perspective.THIRD_PERSON_BACK;
            case THIRD_PERSON_FRONT -> Perspective.THIRD_PERSON_FRONT;
        };
    }

    @Override
    public void setPerspective(Perspective perspective) {
        Minecraft.getInstance()
                .options
                .setCameraType(
                        switch (perspective) {
                            case FIRST_PERSON -> CameraType.FIRST_PERSON;
                            case THIRD_PERSON_BACK -> CameraType.THIRD_PERSON_BACK;
                            case THIRD_PERSON_FRONT -> CameraType.THIRD_PERSON_FRONT;
                        });
    }

    @Override
    public void overrideSky(@Nullable Weather weather, int timeOfDay) {
        ModuleSky.override(weather, timeOfDay);
    }

    @Override
    public void overrideBrightness(float level) {
        ModuleEffects.brightness(level);
    }

    @Override
    public incari.framework.game.Replay replay() {
        return incari.client.replay.Replays.INSTANCE;
    }

    @Override
    public void noFog(boolean on) {
        ModuleEffects.noFog(on);
    }

    @Override
    public void motionBlur(float strength) {
        incari.client.render.MotionBlur.strength(strength);
    }

    @Override
    public void showPackSkies(float brightness) {
        ModuleSkyLayers.show(brightness);
    }

    @Override
    public void overrideBlockOutline(int argb, float width, int fillArgb) {
        ModuleEffects.outline(argb, width, fillArgb);
    }

    @Override
    public void overrideHitboxes(@Nullable Hitboxes hitboxes) {
        ModuleHitboxes.hold(hitboxes);
    }

    @Override
    public void overrideNoRender(@Nullable NoRender noRender) {
        ModuleNoRender.hold(noRender);
    }

    @Override
    public void predictBreaks(boolean crystals, boolean anchors) {
        ModuleBreaks.hold(crystals, anchors);
    }

    @Override
    public void overrideHitColor(int rgb, int strength) {
        ModuleEffects.hitColor(rgb, strength);
    }

    @Override
    public void overrideGlintColor(int rgb) {
        ModuleEffects.glintColor(rgb);
    }

    @Override
    public void overrideFov(float scale) {
        ModuleCamera.fovScale(scale);
    }

    @Override
    public void overrideSmoothCamera(boolean on) {
        ModuleCamera.smooth(on);
    }

    @Override
    public void overrideSaturation(int rgb) {
        ModuleHunger.saturation(rgb);
    }

    @Override
    public void effectOnTarget(incari.framework.game.Effect effect, int count, boolean sound) {
        ModuleEffects.effect(effect, count, sound);
    }

    @Override
    public void applyFont(UiFont font) {
        // Each font's size against Red Hat Display's, so lowercase letters stand about as tall and
        // a line about as wide: the game's layouts were made for its width.
        switch (font) {
            case RED_HAT_DISPLAY -> SmoothFont.useFont("red_hat_display.ttf", 1.0F);
            case MINECRAFT -> SmoothFont.useFont(null, 1.0F);
            case INTER -> SmoothFont.useFont("inter.ttf", 0.92F);
            case NUNITO -> SmoothFont.useFont("nunito.ttf", 1.0F);
            case POPPINS -> SmoothFont.useFont("poppins.ttf", 0.91F);
            case JETBRAINS_MONO -> SmoothFont.useFont("jetbrains_mono.ttf", 0.85F);
            case MICHROMA -> SmoothFont.useFont("michroma.ttf", 0.78F);
        }
    }

    @Override
    public void applyTheme(@Nullable ThemeColors theme) {
        if (theme == null) {
            Theme.restore();
        } else {
            Theme.apply(
                    theme.accent(),
                    theme.text(),
                    theme.muted(),
                    theme.panel(),
                    theme.panelOpacity(),
                    theme.hudOpacity(),
                    theme.radius());
        }
    }

    @Override
    public String clipboard() {
        String text = ClientPlatform.get().shell().clipboardText();
        return text == null ? "" : text;
    }

    @Override
    public void copy(String text) {
        ClientPlatform.get().shell().setClipboardText(text);
    }

    @Override
    public void showMessage(String title, String message) {
        Minecraft minecraft = Minecraft.getInstance();
        // Queued: a module's failure may be reported mid-frame, from the HUD's drawing.
        minecraft.execute(() -> SystemToast.addOrUpdate(
                minecraft.gui.toastManager(), MESSAGE, Component.literal(title), Component.literal(message)));
    }

    @Override
    public void askText(String title, String prompt, String initial, Consumer<String> entered) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new TextEntryScreen(minecraft.gui.screen(), title, prompt, initial, entered));
    }

    @Override
    public incari.framework.game.Blocks blocks() {
        return blocks;
    }

    @Override
    public void chooseFile(
            String title,
            String folder,
            List<String> extensions,
            java.util.function.BiConsumer<String, byte[]> chosen) {
        Minecraft minecraft = Minecraft.getInstance();
        Path directory = minecraft.gameDirectory.toPath().resolve(folder);
        minecraft.gui.setScreen(new FileChooserScreen(minecraft.gui.screen(), title, directory, extensions, chosen));
    }

    @Override
    public void openScreenshots() {
        ModuleScreenshots.openGallery(Minecraft.getInstance().gui.screen());
    }

    @Override
    public boolean copyScreenshot(String fileName) {
        return ModuleScreenshots.copy(ModuleScreenshots.folder().resolve(fileName));
    }

    private static OptionInstance<Double> instance(GameOption option) {
        var options = Minecraft.getInstance().options;
        return switch (option) {
            case TEXT_BACKGROUND_OPACITY -> options.textBackgroundOpacity();
            case DAMAGE_TILT -> options.damageTiltStrength();
            case ATTACK_INDICATOR -> throw new IllegalArgumentException("Attack Indicator is a choice");
        };
    }

    @Override
    public boolean isDown(GameKey key) {
        return mapping(key).isDown();
    }

    @Override
    public boolean shiftDown() {
        // The physical shifts, as the game's screens read them: true with a screen open too.
        return Minecraft.getInstance().hasShiftDown();
    }

    @Override
    @SuppressWarnings("ReferenceEquality") // The language manager keeps one string per language.
    public String keyName(GameKey key) {
        KeyMapping mapping = mapping(key);
        // Made once per binding, layout and language: the HUD asks a few dozen times a second.
        // The page learns the layout's names after start (the Keyboard Map API answers late).
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (keyNamesLayout != keymapRevision || language != keyNamesLanguage) {
            keyNames.clear();
            keyNamesLayout = keymapRevision;
            keyNamesLanguage = language;
        }
        String bound = mapping.saveString();
        String name = keyNames.get(bound);
        if (name == null) {
            name = shortName(mapping.getTranslatedKeyMessage().getString());
            keyNames.put(bound, name);
        }
        return name;
    }

    /** The keyboard layout's key names changed: the names made so far are made again. Game thread. */
    static void keymapChanged() {
        keymapRevision++;
    }

    /** "LMB" for "Left Button": the mouse's names are too long for a key's box. */
    private static String shortName(String name) {
        return switch (name) {
            case "Left Button" -> "LMB";
            case "Right Button" -> "RMB";
            case "Middle Button" -> "MMB";
            case "Left Shift" -> "Shift";
            case "Left Control" -> "Ctrl";
            case "Left Alt" -> "Alt";
            default -> name;
        };
    }

    private static KeyMapping mapping(GameKey key) {
        Options options = Minecraft.getInstance().options;
        return switch (key) {
            case FORWARD -> options.keyUp;
            case LEFT -> options.keyLeft;
            case BACK -> options.keyDown;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case SNEAK -> options.keyShift;
            case SPRINT -> options.keySprint;
            case ATTACK -> options.keyAttack;
            case USE -> options.keyUse;
        };
    }

    @Override
    public int fps() {
        return Minecraft.getInstance().getFps();
    }

    @Override
    public ItemView item(String itemId) {
        Item icon = icons.get(itemId);
        if (icon == null) {
            icon = new Item();
            Identifier id = Identifier.tryParse(itemId);
            if (id != null) {
                icon.stack = BuiltInRegistries.ITEM
                        .getOptional(id)
                        .map(ItemStack::new)
                        .orElse(ItemStack.EMPTY);
            }
            icons.put(itemId, icon);
        }
        return icon;
    }

    /** {@code biome}'s name in the current language, made once per biome and language. */
    @SuppressWarnings("ReferenceEquality") // The language manager keeps one string per language.
    private String biomeName(Holder<Biome> biome) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (language != biomesLanguage) {
            biomes.clear();
            biomesLanguage = language;
        }
        String name = biomes.get(biome);
        if (name == null) {
            name = biome.unwrapKey()
                    .map(key -> Component.translatable(Util.makeDescriptionId("biome", key.identifier()))
                            .getString())
                    .orElse("");
            biomes.put(biome, name);
        }
        return name;
    }

    /** {@code effect}'s name in the current language, made once per effect and language. */
    @SuppressWarnings("ReferenceEquality") // The language manager keeps one string per language.
    private String name(Holder<MobEffect> effect) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (language != namesLanguage) {
            names.clear();
            namesLanguage = language;
        }
        String name = names.get(effect);
        if (name == null) {
            name = effect.value().getDisplayName().getString();
            names.put(effect, name);
        }
        return name;
    }

    /** A player's view, refilled from the game each time it's handed out. */
    private final class Player implements PlayerView {

        private final Map<EquipmentSlot, Item> items = new EnumMap<>(EquipmentSlot.class);
        private final List<MobEffectInstance> shown = new ArrayList<>();
        private final List<Effect> effects = new ArrayList<>();
        private double x;
        private double y;
        private double z;
        private float heading;
        private @Nullable ResourceKey<Level> dimensionKey;
        private String dimension = PlayerView.OVERWORLD;
        private boolean dead;
        private @Nullable LocalPlayer source;

        /** The tick and partial tick of the last refresh. */
        private int refreshedTick = -1;

        private float refreshedPartial = Float.NaN;

        /** Goes up with each refresh, for what's kept per refresh. */
        private int refreshes;

        /** The biome's name, and where it was looked up: the player's block and level. */
        private String biomeName = "";

        private long biomeAt = Long.MIN_VALUE;
        private @Nullable Level biomeLevel;

        /** The last {@link #count}: of which item, its answer, and the refresh it's of. */
        private @Nullable String countOf;

        private int countValue;
        private int countRefresh = -1;

        Player() {
            for (EquipmentSlot slot : SLOTS) {
                items.put(slot, new Item());
            }
        }

        /** Refreshes the view unless it already is of this player, tick and frame. */
        @SuppressWarnings("ReferenceEquality") // The same player object, not an equal one.
        void refreshIfStale(LocalPlayer player) {
            float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
            if (player == source && refreshedTick == tick && partial == refreshedPartial) {
                return;
            }
            refreshedTick = tick;
            refreshedPartial = partial;
            refreshes++;
            refresh(player, partial);
        }

        @SuppressWarnings("ReferenceEquality") // A dimension's key is one object: its id string is made once.
        private void refresh(LocalPlayer player, float partial) {
            // Where the player is drawn this frame, between ticks: what follows them moves smoothly.
            x = Mth.lerp(partial, player.xo, player.getX());
            y = Mth.lerp(partial, player.yo, player.getY());
            z = Mth.lerp(partial, player.zo, player.getZ());
            // The game's yaw is 0 facing south (+z), growing toward the west; a bearing is from north, toward the east.
            heading = Mth.positiveModulo(player.getViewYRot(partial) + 180.0F, 360.0F);
            ResourceKey<Level> key = player.level().dimension();
            if (key != dimensionKey) {
                dimensionKey = key;
                dimension = key.identifier().toString();
            }
            dead = player.isDeadOrDying();
            source = player;
            for (EquipmentSlot slot : SLOTS) {
                slot(slot).stack = player.getItemBySlot(gameSlot(slot));
            }
            fillEffects(player.getActiveEffects());
        }

        /** Diamond armor at a few levels of wear, a sword, and three effects. */
        void sample() {
            slot(EquipmentSlot.HEAD).stack = worn(Items.DIAMOND_HELMET, 0.1F);
            slot(EquipmentSlot.CHEST).stack = worn(Items.DIAMOND_CHESTPLATE, 0.35F);
            slot(EquipmentSlot.LEGS).stack = worn(Items.DIAMOND_LEGGINGS, 0.6F);
            slot(EquipmentSlot.FEET).stack = worn(Items.DIAMOND_BOOTS, 0.85F);
            slot(EquipmentSlot.MAINHAND).stack = worn(Items.DIAMOND_SWORD, 0.2F);
            List<MobEffectInstance> sampleEffects = List.of(
                    new MobEffectInstance(MobEffects.SPEED, 1660, 1),
                    new MobEffectInstance(MobEffects.STRENGTH, 3600, 0),
                    new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 160, 0));
            fillEffects(sampleEffects);
        }

        private static ItemStack worn(net.minecraft.world.item.Item item, float wear) {
            ItemStack stack = new ItemStack(item);
            stack.setDamageValue(Math.round(stack.getMaxDamage() * wear));
            return stack;
        }

        private void fillEffects(Collection<MobEffectInstance> active) {
            shown.clear();
            for (MobEffectInstance instance : active) {
                if (instance.showIcon()) {
                    shown.add(instance);
                }
            }
            // Under 32 elements the sort is an insertion sort in place: nothing allocated.
            shown.sort(ORDER);
            while (effects.size() < shown.size()) {
                effects.add(new Effect());
            }
            for (int i = 0; i < shown.size(); i++) {
                effects.get(i).instance = shown.get(i);
            }
        }

        private Item slot(EquipmentSlot slot) {
            Item item = items.get(slot);
            if (item == null) {
                throw new IllegalStateException("No view for " + slot);
            }
            return item;
        }

        @Override
        public ItemView item(EquipmentSlot slot) {
            return slot(slot);
        }

        @Override
        public int effectCount() {
            return shown.size();
        }

        @Override
        public EffectView effect(int index) {
            if (index >= shown.size()) {
                throw new IndexOutOfBoundsException(index);
            }
            return effects.get(index);
        }

        @Override
        public double x() {
            return x;
        }

        @Override
        public double y() {
            return y;
        }

        @Override
        public double z() {
            return z;
        }

        @Override
        public float heading() {
            return heading;
        }

        @Override
        public String dimension() {
            return dimension;
        }

        @Override
        public boolean isDead() {
            return dead;
        }

        @Override
        @SuppressWarnings("ReferenceEquality") // Another level object is another world or dimension.
        public String biome() {
            LocalPlayer player = source;
            if (player == null) {
                return "";
            }
            // Looked up again only on another block: the biome lookup blends the noise's cells.
            long at = player.blockPosition().asLong();
            Level level = player.level();
            if (at != biomeAt || level != biomeLevel) {
                biomeAt = at;
                biomeLevel = level;
                biomeName = biomeName(level.getBiome(player.blockPosition()));
            }
            return biomeName;
        }

        @Override
        @SuppressWarnings("ReferenceEquality") // A module asks with the same constant each time.
        public int count(String itemId) {
            LocalPlayer player = source;
            if (player == null) {
                return 0;
            }
            // Counted once a refresh: an element asks while sizing and again while drawing.
            if (itemId == countOf && countRefresh == refreshes) {
                return countValue;
            }
            countOf = itemId;
            countRefresh = refreshes;
            countValue = countNow(player, itemId);
            return countValue;
        }

        private int countNow(LocalPlayer player, String itemId) {
            Item kind = (Item) ModuleGame.this.item(itemId);
            if (kind.stack.isEmpty()) {
                return 0;
            }
            Inventory inventory = player.getInventory();
            int count = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.is(kind.stack.getItem())) {
                    count += stack.getCount();
                }
            }
            return count;
        }
    }

    private static net.minecraft.world.entity.EquipmentSlot gameSlot(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> net.minecraft.world.entity.EquipmentSlot.HEAD;
            case CHEST -> net.minecraft.world.entity.EquipmentSlot.CHEST;
            case LEGS -> net.minecraft.world.entity.EquipmentSlot.LEGS;
            case FEET -> net.minecraft.world.entity.EquipmentSlot.FEET;
            case MAINHAND -> net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            case OFFHAND -> net.minecraft.world.entity.EquipmentSlot.OFFHAND;
        };
    }

    /** One slot's stack; {@link ModuleHud} draws {@link #stack}. */
    static final class Item implements ItemView {

        ItemStack stack = ItemStack.EMPTY;

        /** The item {@link #id} was made for, so it's made again only when the item changes. */
        private net.minecraft.world.item.@Nullable Item idOf;

        private String id = "";

        /** The stack and language {@link #name} was made for. */
        private ItemStack nameOf = ItemStack.EMPTY;

        private String nameLanguage = "";
        private String name = "";

        @Override
        @SuppressWarnings("ReferenceEquality") // Stacks and the language manager's strings are compared as objects.
        public String name() {
            String language = Minecraft.getInstance().getLanguageManager().getSelected();
            if (stack != nameOf || language != nameLanguage) {
                nameOf = stack;
                nameLanguage = language;
                name = stack.isEmpty() ? "" : stack.getHoverName().getString();
            }
            return name;
        }

        @Override
        @SuppressWarnings("ReferenceEquality") // Items are one object each.
        public String id() {
            if (stack.isEmpty()) {
                return "";
            }
            net.minecraft.world.item.Item item = stack.getItem();
            if (item != idOf) {
                idOf = item;
                id = BuiltInRegistries.ITEM.getKey(item).toString();
            }
            return id;
        }

        @Override
        public float cooldown() {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || stack.isEmpty()) {
                return 0;
            }
            float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
            return player.getCooldowns().getCooldownPercent(stack, partial);
        }

        @Override
        public boolean isEmpty() {
            return stack.isEmpty();
        }

        @Override
        public int count() {
            return stack.getCount();
        }

        @Override
        public boolean isDamageable() {
            return stack.isDamageableItem();
        }

        @Override
        public int damage() {
            return stack.getDamageValue();
        }

        @Override
        public int maxDamage() {
            return stack.getMaxDamage();
        }
    }

    /** One effect; {@link ModuleHud} draws {@link #effect()}'s sprite. */
    final class Effect implements EffectView {

        @Nullable
        MobEffectInstance instance;

        MobEffectInstance instance() {
            MobEffectInstance current = instance;
            if (current == null) {
                throw new IllegalStateException("No effect");
            }
            return current;
        }

        Holder<MobEffect> effect() {
            return instance().getEffect();
        }

        @Override
        public String name() {
            return ModuleGame.this.name(effect());
        }

        @Override
        public int amplifier() {
            return instance().getAmplifier();
        }

        @Override
        public int duration() {
            return instance().getDuration();
        }

        @Override
        public boolean isInfinite() {
            return instance().isInfiniteDuration();
        }

        @Override
        public EffectCategory category() {
            MobEffectCategory category = effect().value().getCategory();
            return switch (category) {
                case BENEFICIAL -> EffectCategory.BENEFICIAL;
                case HARMFUL -> EffectCategory.HARMFUL;
                case NEUTRAL -> EffectCategory.NEUTRAL;
            };
        }
    }

    // The Meteor port's facade (docs/meteor/PATCHES.md): the game as the port's modules see it,
    // over the same client types this class already reads. Game thread.
    @Override
    public @Nullable SelfView self() {
        return MeteorGameViews.self();
    }

    @Override
    public @Nullable WorldView worldView() {
        return MeteorGameViews.worldView();
    }

    @Override
    public List<EntityView> entities() {
        return MeteorGameViews.entities();
    }

    @Override
    public @Nullable EntityView entity(int id) {
        return MeteorGameViews.entity(id);
    }

    @Override
    public void sendPacket(PacketEvent packet) {
        MeteorGameViews.sendPacket(packet);
    }

    @Override
    public void sendPacketSilently(PacketEvent packet) {
        MeteorGameViews.sendPacketSilently(packet);
    }

    @Override
    public void chatLine(String source, String message) {
        MeteorGameViews.chatLine(source, message);
    }

    @Override
    public void chatLine(String source, String message, boolean error) {
        MeteorGameViews.chatLine(source, message, error);
    }

    @Override
    public void sendChat(String message) {
        MeteorGameViews.sendChat(message);
    }

    @Override
    public void sendChatSilently(String message) {
        MeteorGameViews.sendChatSilently(message);
    }

    @Override
    public void sendPlayerAction(String action, int x, int y, int z, String face) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        ServerboundPlayerActionPacket.Action act =
                switch (action) {
                    case "start" -> ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK;
                    case "abort" -> ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK;
                    case "stop" -> ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK;
                    default -> null;
                };
        Direction direction =
                switch (face) {
                    case "down" -> Direction.DOWN;
                    case "up" -> Direction.UP;
                    case "north" -> Direction.NORTH;
                    case "south" -> Direction.SOUTH;
                    case "west" -> Direction.WEST;
                    case "east" -> Direction.EAST;
                    default -> null;
                };
        if (act == null || direction == null) {
            return;
        }
        // Meteor sends the destroy pair through the game's prediction (the server's echo
        // sequence); the 26.4 vendor keeps startPrediction private, so the raw pair stands in
        // and P-41's mining control will carry the sequence.
        player.connection.send(new ServerboundPlayerActionPacket(act, new BlockPos(x, y, z), direction));
    }

    @Override
    public void sendCarriedItem(int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || slot < 0 || slot > 8) {
            return;
        }
        player.connection.send(new ServerboundSetCarriedItemPacket(slot));
    }

    @Override
    public boolean setFov(int fov) {
        Options options = Minecraft.getInstance().options;
        if (options == null || fov < 1 || fov > 180) {
            return false;
        }
        options.fov().set(fov);
        return true;
    }

    @Override
    public boolean setGamemode(String name) {
        var mode = Minecraft.getInstance().gameMode;
        if (mode == null) {
            return false;
        }
        GameType type =
                switch (name.toLowerCase(java.util.Locale.ROOT)) {
                    case "survival", "s" -> GameType.SURVIVAL;
                    case "creative", "c" -> GameType.CREATIVE;
                    case "adventure", "a" -> GameType.ADVENTURE;
                    case "spectator", "sp" -> GameType.SPECTATOR;
                    default -> null;
                };
        if (type == null) {
            return false;
        }
        mode.setLocalMode(type);
        return true;
    }

    @Override
    public void disconnect(String reason) {
        MeteorGameViews.disconnect(reason);
    }

    @Override
    public float tickDelta() {
        return MeteorGameViews.tickDelta();
    }

    @Override
    public void dismount() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // The shift path: the game's own input packet carries the sneak flag the server
        // dismounts on, the same path as pressing shift while riding.
        player.setShiftKeyDown(true);
        Minecraft.getInstance().execute(() -> {
            LocalPlayer self = Minecraft.getInstance().player;
            if (self != null) {
                self.setShiftKeyDown(false);
            }
        });
    }

    @Override
    public boolean giveCreative(String itemId, int count) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || count < 1) {
            return false;
        }
        String id = itemId.contains(":") ? itemId : "minecraft:" + itemId;
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id));
        if (item.isEmpty()) {
            return false;
        }
        // The creative-mode give packet, the game's own path for picking an item into the hand;
        // the server only honours it in creative.
        player.connection.send(new ServerboundSetCreativeModeSlotPacket(
                player.getInventory().getSelectedSlot(), new ItemStack(item.get(), count)));
        return true;
    }

    @Override
    public String serverInfo() {
        ServerData data = Minecraft.getInstance().getCurrentServer();
        return data == null ? "" : data.ip;
    }

    @Override
    public boolean openModuleSettings(String moduleId) {
        var system = IncariModules.current();
        if (system == null) {
            return false;
        }
        incari.framework.Module module = system.module(moduleId);
        if (module == null) {
            return false;
        }
        // Over whatever's showing: from a module toggle in a menu that menu stays under it, so
        // Done comes back there (the ported modules open their settings as their toggle's act,
        // the way DupersUnited's DelayPackets opens its screen over the click GUI).
        IncariModules.openSettings(Minecraft.getInstance().gui.screen(), module);
        return true;
    }

    // ---------------------------------------------------------------------------------------------
    // The packet tools' fabrications (docs/meteor/PATCHES.md, the packet tools round): one packet
    // each, the way the named tool sends it, straight on the connection.
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean sendCommandSuggestion(int id, String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || text == null) {
            return false;
        }
        player.connection.send(new ServerboundCommandSuggestionPacket(id, text));
        return true;
    }

    @Override
    public boolean sendClickSlot(int syncId, int revision, int slot, int button, String action) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.gameMode == null || player == null) {
            return false;
        }
        var menu = player.containerMenu;
        if (menu == null) {
            return false;
        }
        // A named syncId must be the menu the game has open: a fabricated id against another
        // container only desyncs the client's own bookkeeping, so the tools ask for the current
        // menu with a negative one.
        if (syncId >= 0 && syncId != menu.containerId) {
            return false;
        }
        if (slot < 0 || slot >= menu.slots.size()) {
            return false;
        }
        ContainerInput input =
                switch (action == null ? "" : action.toLowerCase(Locale.ROOT)) {
                    case "pickup" -> ContainerInput.PICKUP;
                    case "quick_move" -> ContainerInput.QUICK_MOVE;
                    case "swap" -> ContainerInput.SWAP;
                    case "clone" -> ContainerInput.CLONE;
                    case "throw" -> ContainerInput.THROW;
                    case "quick_craft" -> ContainerInput.QUICK_CRAFT;
                    case "pickup_all" -> ContainerInput.PICKUP_ALL;
                    default -> null;
                };
        if (input == null) {
            return false;
        }
        // The game's own click path: it sends the packet with the menu's live state id and the
        // changed-slot map the server expects, exactly what a player's click produces. The
        // revision argument rides along in the menu's state; a fabricated one would only be
        // trusted by a server that never checked it anyway.
        minecraft.gameMode.handleContainerInput(menu.containerId, slot, button, input, player);
        return true;
    }

    @Override
    public boolean sendButtonClick(int buttonId) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu == null) {
            return false;
        }
        player.connection.send(new ServerboundContainerButtonClickPacket(player.containerMenu.containerId, buttonId));
        return true;
    }

    @Override
    public boolean desyncScreen() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu == null || player.containerMenu == player.inventoryMenu) {
            return false;
        }
        player.connection.send(new ServerboundContainerClosePacket(player.containerMenu.containerId));
        return true;
    }

    @Override
    public boolean saveGui() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !(minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return false;
        }
        savedScreen = screen;
        savedMenu = player.containerMenu;
        // Closing without the packet: the game's close path sends the close for the menu it
        // currently points at, so point it at the inventory first - the saved container stays
        // live on the server while the screen goes away client-side.
        player.containerMenu = player.inventoryMenu;
        minecraft.gui.setScreen(null);
        return true;
    }

    @Override
    public boolean restoreGui() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || savedScreen == null || savedMenu == null) {
            return false;
        }
        player.containerMenu = savedMenu;
        minecraft.gui.setScreen(savedScreen);
        savedScreen = null;
        savedMenu = null;
        return true;
    }

    @Override
    public boolean ghostDelete() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS) {
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = minecraft.level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        GHOSTS.put(pos.immutable(), state);
        minecraft.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
        return true;
    }

    @Override
    public boolean ghostReplace(String blockId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS) {
            return false;
        }
        BlockState state = blockState(blockId);
        if (state == null) {
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        GHOSTS.put(pos.immutable(), minecraft.level.getBlockState(pos));
        minecraft.level.setBlock(pos, state, 11);
        return true;
    }

    @Override
    public int ghostRestore() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || GHOSTS.isEmpty()) {
            GHOSTS.clear();
            return 0;
        }
        int restored = 0;
        for (Map.Entry<BlockPos, BlockState> ghost : GHOSTS.entrySet()) {
            // The mod restores unconditionally: whatever stands there now, the ghost goes back.
            if (minecraft.level.getBlockState(ghost.getKey()) != ghost.getValue()) {
                minecraft.level.setBlock(ghost.getKey(), ghost.getValue(), 11);
                restored++;
            }
        }
        GHOSTS.clear();
        return restored;
    }

    @Override
    public boolean sendInvalidPosition() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        player.connection.send(new ServerboundMovePlayerPacket.PosRot(
                Double.NaN,
                Double.NEGATIVE_INFINITY,
                Double.POSITIVE_INFINITY,
                player.getYRot(),
                player.getXRot(),
                !player.onGround(),
                player.horizontalCollision));
        return true;
    }

    @Override
    public boolean setHandItem(String itemId, int count) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || count < 1) {
            return false;
        }
        String id = itemId.contains(":") ? itemId : "minecraft:" + itemId;
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id));
        if (item.isEmpty()) {
            return false;
        }
        // Client-side only, the mod's SetHand: the slot changes here, nothing is sent, and the
        // next server action that touches the slot writes it back.
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item.get(), count));
        return true;
    }

    @Override
    public String heldItemData() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return "";
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return "";
        }
        // The id, the count, and the component map, the data the mod's NBT editor edits, as one
        // line (the map's debug form, honest about not being SNBT).
        return BuiltInRegistries.ITEM.getKey(stack.getItem())
                + " x" + stack.getCount()
                + (stack.getComponents().isEmpty() ? "" : " " + stack.getComponents());
    }

    @Override
    public void refreshTerrain() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level == null || player == null) {
            return;
        }
        // The mod's invalidateCompiledGeometry, on the tree's own section path: the sections
        // around the player rebuild, so position-based texture rotations re-evaluate.
        int baseX = SectionPos.blockToSectionCoord(player.getBlockX());
        int baseY = SectionPos.blockToSectionCoord(player.getBlockY());
        int baseZ = SectionPos.blockToSectionCoord(player.getBlockZ());
        for (int sx = baseX - 8; sx <= baseX + 8; sx++) {
            for (int sy = baseY - 4; sy <= baseY + 4; sy++) {
                for (int sz = baseZ - 8; sz <= baseZ + 8; sz++) {
                    minecraft.levelExtractor.setSectionDirty(sx, sy, sz);
                }
            }
        }
    }

    @Override
    public void setUniformBlockSeeds(boolean on) {
        // The mesher's workers read the policy as they mesh; the module refreshes the terrain
        // after this so the change shows.
        incari.mesher.SeedPolicy.uniform(on);
    }

    @Override
    public boolean sendEditBook(int slot, List<String> pages, @Nullable String title) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || pages == null) {
            return false;
        }
        List<String> written = List.copyOf(pages);
        player.connection.send(new ServerboundEditBookPacket(slot, written, Optional.ofNullable(title)));
        if (title == null) {
            return true;
        }
        // The mod's preview: the held book turns into the written book client-side too, its
        // WrittenBookContent set the way the server's copy will read.
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return true;
        }
        List<Filterable<Component>> bookPages = new ArrayList<>(written.size());
        for (String page : written) {
            bookPages.add(Filterable.passThrough(Component.literal(page)));
        }
        stack.set(
                DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(
                        Filterable.passThrough(title), player.getGameProfile().name(), 0, bookPages, true));
        return true;
    }

    /** The block a registry id names, with or without its {@code minecraft:} prefix, or null. */
    private static @Nullable BlockState blockState(String itemId) {
        String id = itemId.contains(":") ? itemId : "minecraft:" + itemId;
        return BuiltInRegistries.BLOCK
                .getOptional(Identifier.parse(id))
                .map(block -> block.defaultBlockState())
                .orElse(null);
    }
}
