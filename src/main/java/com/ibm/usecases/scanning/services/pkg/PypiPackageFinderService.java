/*
 * CBOMkit
 * Copyright (C) 2025 PQCA
 *
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.ibm.usecases.scanning.services.pkg;

import jakarta.annotation.Nonnull;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PypiPackageFinderService extends PackageFinderService {

    public static final String PYPROJECT_TOML = "pyproject.toml";
    public static final String SETUP_CFG = "setup.cfg";
    public static final String SETUP_PY = "setup.py";

    public static final String PYPROJECT_TOML_SECTION = "project";
    public static final String SETUP_CFG_SECTION = "metadata";
    public static final String NAME_KEY = "name";

    public static final Pattern SETUP_PY_PATTERN =
            Pattern.compile("name\\s*=\\s*['\"]([^'\"]*)['\"]");

    public PypiPackageFinderService(@Nonnull File rootFile) throws IllegalArgumentException {
        super(rootFile);
    }

    @Override
    public boolean isBuildFile(@Nonnull Path file) {
        return file.endsWith(SETUP_CFG) || file.endsWith(SETUP_PY) || file.endsWith(PYPROJECT_TOML);
    }

    @Override
    public Optional<String> getPackageName(@Nonnull Path buildFile) throws Exception {
        if (buildFile.endsWith(SETUP_PY)) {
            return findPackageNameUsingRegex(buildFile);
        }

        if (buildFile.endsWith(SETUP_CFG)) {
            return findValueInSection(buildFile, SETUP_CFG_SECTION, NAME_KEY);
        } else if (buildFile.endsWith(PYPROJECT_TOML)) {
            return findValueInSection(buildFile, PYPROJECT_TOML_SECTION, NAME_KEY);
        }

        return Optional.empty();
    }

    /**
     * Reads {@code key} from {@code [section]} of an INI-style file (setup.cfg) or of the top-level
     * table of a TOML file (pyproject.toml). Only plain {@code key = value} lines are supported,
     * which is all the package name needs; quotes and trailing comments are stripped.
     */
    @Nonnull
    static Optional<String> findValueInSection(
            @Nonnull Path file, @Nonnull String section, @Nonnull String key) throws IOException {
        String currentSection = "";
        for (String rawLine : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            final String line = rawLine.strip();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) {
                continue;
            }
            if (line.startsWith("[")) {
                final int end = line.indexOf(']');
                currentSection = end > 0 ? line.substring(1, end).strip() : "";
                continue;
            }
            final int separator = line.indexOf('=');
            if (!currentSection.equals(section) || separator <= 0) {
                continue;
            }
            if (!line.substring(0, separator).strip().equals(key)) {
                continue;
            }
            final String value = unquote(line.substring(separator + 1).strip());
            return value.isEmpty() ? Optional.empty() : Optional.of(value);
        }
        return Optional.empty();
    }

    @Nonnull
    private static String unquote(@Nonnull String value) {
        if (!value.isEmpty() && (value.charAt(0) == '"' || value.charAt(0) == '\'')) {
            final int end = value.indexOf(value.charAt(0), 1);
            return end > 0 ? value.substring(1, end) : value.substring(1);
        }
        // unquoted: drop an inline comment
        final int comment = value.indexOf(" #");
        return (comment >= 0 ? value.substring(0, comment) : value).strip();
    }

    @Nonnull
    private Optional<String> findPackageNameUsingRegex(@Nonnull Path buildFile) throws Exception {
        try (BufferedReader reader = new BufferedReader(new FileReader(buildFile.toFile()))) {
            return reader.lines()
                    .map(line -> SETUP_PY_PATTERN.matcher(line))
                    .filter(Matcher::find)
                    .map(matcher -> matcher.group(1))
                    .findFirst();
        }
    }
}
