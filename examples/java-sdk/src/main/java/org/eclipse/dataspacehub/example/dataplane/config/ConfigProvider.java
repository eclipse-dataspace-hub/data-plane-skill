package org.eclipse.dataspacehub.example.dataplane.config;

import java.util.HashMap;
import java.util.Map;

public class ConfigProvider {

    private final Map<String, String> properties = new HashMap<>();

    public ConfigProvider() {
        var config = new PropertiesReader().readConfigProperties();
        properties.putAll(config);
    }

    public String get(String key) {
        var property = properties.get(key);
        if (property != null) {
            return property;
        }

        return configValueFromEnv(key);
    }

    public String getOrDefault(String key, String defaultValue) {
        var property = get(key);
        return property != null ? property : defaultValue;
    }

    private String configValueFromEnv(String key) {
        var envKey = key.toUpperCase().replace(".", "_");
        return System.getenv(envKey);
    }

}
