package incari.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A texture Incari paints from a {@link NativeImage} and may paint again: a cape's frames, a skin,
 * a screenshot's thumbnail. The game's {@code DynamicTexture} did this until 26.4, whose textures
 * come from providers the texture manager loads; this one is made at once and handed to the
 * manager as an external texture under an id, so the game's code draws it by that id.
 *
 * <p>The texture manager never frees an external texture, so the one registered under an id is
 * closed here when another takes its id or it's {@linkplain #release released}. Render thread only.
 */
public final class ImageTexture implements TextureHandle, AutoCloseable {

    /** What each id was registered with, to close when it's replaced. */
    private static final Map<Identifier, ImageTexture> REGISTERED = new HashMap<>();

    private @Nullable NativeImage pixels;
    private final TextureResources resources;

    /** Uploads {@code pixels}, which this now owns, sampled sharp and repeating, as the game's were. */
    public ImageTexture(Supplier<String> label, NativeImage pixels) {
        this(label, pixels, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
    }

    /** Uploads {@code pixels}, which this now owns, sampled with {@code sampler}. */
    public ImageTexture(Supplier<String> label, NativeImage pixels, GpuSampler sampler) {
        this.pixels = pixels;
        this.resources = TextureResources.from2dImage(label, pixels, sampler);
    }

    /** The pixels, to change before {@link #upload}; null once {@linkplain #dropPixels dropped}. */
    public @Nullable NativeImage getPixels() {
        return pixels;
    }

    /** Uploads the pixels again after they changed. */
    public void upload() {
        if (pixels != null) {
            pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
            incari.client.render.entity.OpaqueSkins.uploaded(resources.texture(), pixels);
        }
    }

    /** Frees the pixels' memory for a texture that never changes again. */
    public ImageTexture dropPixels() {
        if (pixels != null) {
            pixels.close();
            pixels = null;
        }
        return this;
    }

    public GpuTexture texture() {
        return resources.texture();
    }

    @Override
    public GpuTextureView textureView() {
        return resources.textureView();
    }

    @Override
    public GpuSampler sampler() {
        return resources.sampler();
    }

    /** Makes the game draw this texture by {@code id}, closing what had the id before. */
    public ImageTexture register(Identifier id) {
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
        ImageTexture old = REGISTERED.put(id, this);
        if (old != null && old != this) {
            old.close();
        }
        return this;
    }

    /** What was registered under {@code id} here, or null. */
    public static @Nullable ImageTexture registered(Identifier id) {
        return REGISTERED.get(id);
    }

    /** Forgets {@code id} and closes the texture it had. */
    public static void release(Identifier id) {
        Minecraft.getInstance().getTextureManager().release(id);
        ImageTexture old = REGISTERED.remove(id);
        if (old != null) {
            old.close();
        }
    }

    /** Writes {@code image} into {@code texture} at x y (the game's {@code writeToTexture(texture, image, ...)} before 26.4). */
    public static void write(GpuTexture texture, NativeImage image, int x, int y) {
        image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture, 0, 0, x, y);
    }

    @Override
    public void close() {
        resources.close();
        dropPixels();
    }
}
