package teamcity.api.generators;

import com.github.curiousoddman.rgxgen.RgxGen;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public final class RandomModelGenerator {
    private static final long SEED = Long.getLong("teamcity.generator.seed", System.nanoTime());

    private static final Random RANDOM = new Random(SEED);
    private static final Map<Class<?>, List<Field>> FIELDS_CACHE = new ConcurrentHashMap<>();

    private RandomModelGenerator() {
    }

    public static long seed() {
        return SEED;
    }

    public static <T> T generate(Class<T> modelClass) {
        try {
            T instance = modelClass.getDeclaredConstructor().newInstance();

            for (Field field : fieldsOf(modelClass)) {
                if (Modifier.isStatic(field.getModifiers())
                        || Modifier.isFinal(field.getModifiers())
                        || field.isSynthetic()) {
                    continue;
                }

                GeneratingRule rule = field.getAnnotation(GeneratingRule.class);
                if (rule == null) {
                    throw new IllegalArgumentException(
                            "No @GeneratingRule for field "
                                    + modelClass.getSimpleName() + "." + field.getName());
                }
                Class<?> fieldType = field.getType();
                if (fieldType != String.class
                        && fieldType != boolean.class
                        && fieldType != Boolean.class) {
                    throw new IllegalArgumentException(
                            "Random model generator supports String and boolean fields only: " + field.getName());
                }

                field.setAccessible(true);
                String generatedValue = RgxGen.parse(rule.regex()).generate(RANDOM);
                if (fieldType == String.class) {
                    field.set(instance, generatedValue);
                } else if ("true".equalsIgnoreCase(generatedValue)
                        || "false".equalsIgnoreCase(generatedValue)) {
                    field.set(instance, Boolean.parseBoolean(generatedValue));
                } else {
                    throw new IllegalArgumentException(
                            "@GeneratingRule for boolean field " + modelClass.getSimpleName() + "."
                                    + field.getName() + " must generate 'true' or 'false'");
                }
            }

            return instance;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "Cannot generate " + modelClass.getName(),
                    exception);
        }
    }

    private static List<Field> fieldsOf(Class<?> modelClass) {
        return FIELDS_CACHE.computeIfAbsent(modelClass, type -> Arrays.asList(type.getDeclaredFields()));
    }
}
