/*
 *  Copyright (c) 2026 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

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
        var envKey = key.toUpperCase().replace('.', '_').replace('-', '_');
        return System.getenv(envKey);
    }

}
