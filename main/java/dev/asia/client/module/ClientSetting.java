package dev.asia.client.module;

import java.util.List;

public final class ClientSetting {
    public enum Type {
        BOOLEAN,
        NUMBER,
        ENUM,
        STRING,
        COLOR,
        GROUP,
        ACTION
    }

    private final Type type;
    private final String name;
    private final String description;
    private final List<ClientSetting> children;
    private final double min;
    private final double max;
    private final double step;
    private final List<String> options;
    private final String defaultValue;
    private final Runnable action;
    private boolean enabled;
    private double number;
    private String option;
    private int color;

    private ClientSetting(
        Type type,
        String name,
        String description,
        boolean enabled,
        double number,
        double min,
        double max,
        double step,
        String option,
        int color,
        List<String> options,
        List<ClientSetting> children,
        Runnable action
    ) {
        this.type = type;
        this.name = name;
        this.description = description;
        this.enabled = enabled;
        this.number = number;
        this.min = min;
        this.max = max;
        this.step = step;
        this.option = option;
        this.color = color;
        this.options = options;
        this.children = children;
        this.action = action;
        this.defaultValue = valueString();
    }

    public ClientSetting(String name, String description, boolean enabled) {
        this(Type.BOOLEAN, name, description, enabled, 0.0D, 0.0D, 0.0D, 0.0D, "", 0, List.of(), List.of(), null);
    }

    public static ClientSetting group(String name, String description, ClientSetting... children) {
        return new ClientSetting(Type.GROUP, name, description, false, 0.0D, 0.0D, 0.0D, 0.0D, "", 0, List.of(), List.of(children), null);
    }

    public static ClientSetting number(String name, String description, double value, double min, double max, double step) {
        return new ClientSetting(Type.NUMBER, name, description, false, value, min, max, step, "", 0, List.of(), List.of(), null);
    }

    public static ClientSetting enumValue(String name, String description, String value, String... options) {
        return new ClientSetting(Type.ENUM, name, description, false, 0.0D, 0.0D, 0.0D, 0.0D, value, 0, List.of(options), List.of(), null);
    }

    public static ClientSetting string(String name, String description, String value) {
        return new ClientSetting(Type.STRING, name, description, false, 0.0D, 0.0D, 0.0D, 0.0D, value, 0, List.of(), List.of(), null);
    }

    public static ClientSetting color(String name, String description, int argb) {
        return new ClientSetting(Type.COLOR, name, description, false, 0.0D, 0.0D,
            0.0D, 0.0D, "", argb, List.of(), List.of(), null);
    }

    public static ClientSetting action(String name, String description, Runnable action) {
        return new ClientSetting(Type.ACTION, name, description, false, 0.0D, 0.0D, 0.0D, 0.0D,
            "", 0, List.of(), List.of(), action);
    }

    public void runAction() {
        action.run();
    }

    public Type type() {
        return type;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public List<ClientSetting> children() {
        return children;
    }

    public List<String> options() {
        return options;
    }

    public boolean enabled() {
        return enabled;
    }

    public void toggle() {
        enabled = !enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public double number() {
        return number;
    }

    public void setNumber(double value) {
        double clamped = Math.max(min, Math.min(max, value));
        if (step > 0.0D) {
            clamped = Math.round(clamped / step) * step;
        }
        number = clamped;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    public String option() {
        return option;
    }

    public int color() {
        return color;
    }

    public void setColor(int argb) {
        color = argb;
    }

    public String stringValue() {
        return option;
    }

    public void setStringValue(String value) {
        if (type == Type.STRING) option = value;
    }

    public void cycleOption() {
        if (options.isEmpty()) {
            return;
        }
        int index = options.indexOf(option);
        option = options.get((index + 1) % options.size());
    }

    public void setOption(String value) {
        if (options.contains(value)) {
            option = value;
        }
    }

    public String valueString() {
        return switch (type) {
            case BOOLEAN -> Boolean.toString(enabled);
            case NUMBER -> Double.toString(number);
            case ENUM, STRING -> option;
            case COLOR -> Integer.toString(color);
            case GROUP, ACTION -> "";
        };
    }

    void resetValue() {
        switch (type) {
            case BOOLEAN -> enabled = Boolean.parseBoolean(defaultValue);
            case NUMBER -> number = Double.parseDouble(defaultValue);
            case ENUM, STRING -> option = defaultValue;
            case COLOR -> color = Integer.parseInt(defaultValue);
            case GROUP -> children.forEach(ClientSetting::resetValue);
        }
    }

    public void setValueString(String value) {
        switch (type) {
            case BOOLEAN -> enabled = Boolean.parseBoolean(value);
            case NUMBER -> setNumber(Double.parseDouble(value));
            case ENUM -> setOption(value);
            case STRING -> option = value;
            case COLOR -> color = Integer.parseInt(value);
            case GROUP, ACTION -> {
            }
        }
    }
}
