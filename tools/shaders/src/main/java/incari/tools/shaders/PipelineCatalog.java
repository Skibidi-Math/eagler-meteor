package incari.tools.shaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import incari.client.render.IncariPipelines;
import incari.render.webgl2.shaders.ShaderStageKey;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.RenderPipelineVariant;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Every pipeline the game can compile, as pairs of shader stages. Since 26.4 most of the game's
 * pipelines are made on demand: {@link RenderPipelines}' factories ({@code terrain(..)},
 * {@code entity(..)}...) take a record of variant enums, flags and an OIT stage, so every
 * combination of those is one more pipeline here, not only the ones the game precompiles for
 * the options it starts with. The rest are its static pipelines, and post effects, built from
 * their JSON files at run time on {@link RenderPipelines#GLOBALS_SNIPPET}: each pass of each
 * file in the jar is one more pipeline.
 */
final class PipelineCatalog {

    /**
     * One pipeline's two stages, and the defines both are compiled with.
     *
     * @param wireframe whether it draws outlines (a debug view; WebGL2 needs WEBGL_polygon_mode)
     */
    record Pipeline(
            String name, ShaderStageKey vertex, ShaderStageKey fragment, ShaderDefines defines, boolean wireframe) {}

    private PipelineCatalog() {}

    static List<Pipeline> collect(GameShaderFiles files) throws ShaderException {
        BuildPlatform.install();
        // Pipelines with the same location can differ (the item pipelines with and without glint
        // once did), so they're told apart by identity, and stages by their keys later.
        Set<RenderPipeline> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<RenderPipeline> all = new ArrayList<>();
        RenderPipelines.staticPipelinesToPrecompile()
                .map(PipelineCache.Key::pipeline)
                .forEach(all::add);
        all.addAll(declaredPipelines());
        all.addAll(dynamicPipelines());
        all.addAll(IncariPipelines.all());
        List<Pipeline> pipelines = new ArrayList<>();
        for (RenderPipeline pipeline : all) {
            if (seen.add(pipeline)) {
                pipelines.add(of(pipeline));
            }
        }
        for (Map.Entry<String, String> effect : files.postEffects().entrySet()) {
            pipelines.addAll(postEffect(effect.getKey(), effect.getValue()));
        }
        return pipelines;
    }

    /** Every pipeline {@link RenderPipelines} holds in a static field. */
    private static List<RenderPipeline> declaredPipelines() throws ShaderException {
        List<RenderPipeline> pipelines = new ArrayList<>();
        for (Field field : RenderPipelines.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != RenderPipeline.class) {
                continue;
            }
            try {
                field.setAccessible(true);
                if (field.get(null) instanceof RenderPipeline pipeline) {
                    pipelines.add(pipeline);
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                throw new ShaderException("Can't read RenderPipelines." + field.getName() + ": " + e);
            }
        }
        return pipelines;
    }

    /**
     * Every pipeline {@link RenderPipelines}' public factories make: each factory that takes an
     * OIT stage, or a record of enums, booleans and an OIT stage, called with every combination.
     * A combination the game refuses (an OIT stage for a pipeline without OIT) is skipped.
     */
    static List<RenderPipeline> dynamicPipelines() throws ShaderException {
        List<RenderPipeline> pipelines = new ArrayList<>();
        Method[] methods = RenderPipelines.class.getMethods();
        // The same order every build, so shaders.txt diffs cleanly.
        Arrays.sort(methods, (a, b) -> a.getName().compareTo(b.getName()));
        for (Method method : methods) {
            if (!Modifier.isStatic(method.getModifiers())
                    || method.getReturnType() != RenderPipeline.class
                    || method.getParameterCount() != 1) {
                continue;
            }
            List<Object> arguments = valuesOf(method.getParameterTypes()[0]);
            if (arguments == null) {
                continue;
            }
            for (Object argument : arguments) {
                try {
                    pipelines.add((RenderPipeline) method.invoke(null, argument));
                } catch (InvocationTargetException e) {
                    if (!(e.getCause() instanceof IllegalArgumentException)) {
                        throw new ShaderException(
                                "RenderPipelines." + method.getName() + "(" + argument + ") failed: " + e.getCause());
                    }
                } catch (ReflectiveOperationException e) {
                    throw new ShaderException("Can't call RenderPipelines." + method.getName() + ": " + e);
                }
            }
        }
        return pipelines;
    }

    /**
     * Every value of a factory's parameter type, or null if it isn't one this can list: a
     * boolean, an enum (an OIT stage also null, for no OIT), a pipeline variant, or a record of
     * those.
     */
    private static @Nullable List<Object> valuesOf(Class<?> type) throws ShaderException {
        if (type == boolean.class) {
            return List.of(false, true);
        }
        if (type == OitStage.class) {
            List<Object> stages = new ArrayList<>();
            stages.add(null);
            stages.addAll(List.of(OitStage.values()));
            return stages;
        }
        if (type.isEnum()) {
            return List.of(type.getEnumConstants());
        }
        if (RenderPipelineVariant.class.isAssignableFrom(type)) {
            // The game's variants are records listed by a static values(), not enums.
            try {
                return new ArrayList<>((List<?>) type.getMethod("values").invoke(null));
            } catch (ReflectiveOperationException e) {
                throw new ShaderException("Can't list the " + type.getSimpleName() + "s: " + e);
            }
        }
        if (!type.isRecord()) {
            return null;
        }
        RecordComponent[] components = type.getRecordComponents();
        List<List<Object>> choices = new ArrayList<>();
        for (RecordComponent component : components) {
            List<Object> values = valuesOf(component.getType());
            if (values == null) {
                return null;
            }
            choices.add(values);
        }
        Class<?>[] types =
                Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        List<Object> records = new ArrayList<>();
        try {
            var constructor = type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
            for (Object[] combination : combinations(choices)) {
                records.add(constructor.newInstance(combination));
            }
        } catch (ReflectiveOperationException e) {
            throw new ShaderException("Can't make a " + type.getSimpleName() + ": " + e);
        }
        return records;
    }

    private static List<Object[]> combinations(List<List<Object>> choices) {
        List<Object[]> result = new ArrayList<>();
        result.add(new Object[choices.size()]);
        for (int i = 0; i < choices.size(); i++) {
            List<Object[]> next = new ArrayList<>();
            for (Object[] partial : result) {
                for (Object value : choices.get(i)) {
                    Object[] copy = partial.clone();
                    copy[i] = value;
                    next.add(copy);
                }
            }
            result = next;
        }
        return result;
    }

    private static Pipeline of(RenderPipeline pipeline) {
        Map<ShaderType, Identifier> shaders = pipeline.getShaders();
        // RenderPipeline.Builder refuses to build a pipeline without both stages.
        Identifier vertex = Objects.requireNonNull(shaders.get(ShaderType.VERTEX));
        Identifier fragment = Objects.requireNonNull(shaders.get(ShaderType.FRAGMENT));
        return new Pipeline(
                pipeline.getLocation().toString(),
                ShaderStageKey.of(ShaderType.VERTEX, vertex, pipeline.getShaderDefines()),
                ShaderStageKey.of(ShaderType.FRAGMENT, fragment, pipeline.getShaderDefines()),
                pipeline.getShaderDefines(),
                pipeline.getPolygonMode() == PolygonMode.WIREFRAME);
    }

    /** The passes of one post effect, built the way the game builds them (only the shaders matter). */
    private static List<Pipeline> postEffect(String id, String json) throws ShaderException {
        List<Pipeline> passes = new ArrayList<>();
        JsonElement passList = JsonParser.parseString(json).getAsJsonObject().get("passes");
        if (passList == null) {
            return passes;
        }
        int index = 0;
        for (JsonElement element : passList.getAsJsonArray()) {
            JsonObject pass = element.getAsJsonObject();
            Identifier vertex = parse(id, pass, "vertex_shader");
            Identifier fragment = parse(id, pass, "fragment_shader");
            RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .withVertexShader(vertex)
                    .withFragmentShader(fragment)
                    .withLocation(Identifier.parse(id).withSuffix("/" + index))
                    .build();
            passes.add(of(pipeline));
            index++;
        }
        return passes;
    }

    private static Identifier parse(String effect, JsonObject pass, String field) throws ShaderException {
        JsonElement value = pass.get(field);
        if (value == null) {
            throw new ShaderException("Post effect " + effect + " has a pass without " + field);
        }
        return Identifier.parse(value.getAsString());
    }
}
