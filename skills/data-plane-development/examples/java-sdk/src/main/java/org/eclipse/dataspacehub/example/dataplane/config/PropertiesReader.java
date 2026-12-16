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

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static java.util.Collections.emptyMap;

public class PropertiesReader {

    public static final String CONFIG_FILE_KEY = "workshop.dataplane.config";

    private final System.Logger logger = System.getLogger(getClass().getName());

    public Map<String, String> readConfigProperties() {
        var fileLocation = System.getProperty(CONFIG_FILE_KEY);
        if (fileLocation == null || fileLocation.isBlank()) {
            var envValue = CONFIG_FILE_KEY.toUpperCase().replace(".", "_");
            fileLocation = System.getenv(envValue);
        }

        if (fileLocation == null || fileLocation.isBlank()) {
            logger.log(System.Logger.Level.WARNING, "No configuration file specified, using default values or ENV...");
            return emptyMap();
        }

        if (!Files.exists(Paths.get(fileLocation))) {
            logger.log(System.Logger.Level.WARNING, "Configuration file {0} not found, using default values or ENV...", fileLocation);
            return emptyMap();
        }

        var config = new HashMap<String, String>();

        try (InputStream in = new FileInputStream(fileLocation)) {
            var properties = new Properties();
            properties.load(in);
            properties.forEach((k, v) -> config.put(k.toString(), v.toString()));
            return config;
        } catch (IOException e) {
            logger.log(System.Logger.Level.WARNING, "Error reading configuration file {0}, using default values or ENV...", fileLocation);
            return emptyMap();
        }
    }

}
