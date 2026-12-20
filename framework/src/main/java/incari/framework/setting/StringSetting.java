package incari.framework.setting;

/**
 * A line of text a module or HUD element uses as the player typed it. Added for the Meteor port
 * (docs/meteor/): the profile codec stores it, and a settings screen renders it through its
 * {@link SettingVisitor} once that visitor takes the kind.
 */
public final class StringSetting extends Setting<StringSetting> {

    private final String defaultValue;
    private String value;

    /**
     * @param id the config key: lowercase letters, digits, {@code _} and {@code -}
     * @param name what the settings screen shows
     * @param defaultValue the value a fresh profile starts with
     */
    public StringSetting(String id, String name, String defaultValue) {
        super(id, name);
        this.defaultValue = defaultValue == null ? "" : defaultValue;
        this.value = this.defaultValue;
    }

    /** The value, as the player typed it. */
    public String get() {
        return value;
    }

    /** Sets the value. */
    public void set(String value) {
        String next = value == null ? "" : value;
        if (!next.equals(this.value)) {
            this.value = next;
            changed();
        }
    }

    @Override
    public boolean isDefault() {
        return value.equals(defaultValue);
    }

    @Override
    public void reset() {
        set(defaultValue);
    }

    @Override
    public <R> R accept(SettingVisitor<R> visitor) {
        return visitor.visit(this);
    }

    @Override
    protected StringSetting self() {
        return this;
    }
}
