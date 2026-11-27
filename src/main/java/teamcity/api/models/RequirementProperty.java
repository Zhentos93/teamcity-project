package teamcity.api.models;

/**
 * Ключи свойств внутри требования к агенту.
 */
public enum RequirementProperty {
    PROPERTY_NAME("property-name"),
    PROPERTY_VALUE("property-value");

    private final String key;

    RequirementProperty(String key) {
        this.key = key;
    }

    public Property with(String value) {
        return new Property(key, value);
    }
}
