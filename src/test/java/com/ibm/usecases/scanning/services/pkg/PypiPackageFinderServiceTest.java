/*
 * CBOMkit
 * Copyright (C) 2026 Quant-X Security & Coding GmbH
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

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PypiPackageFinderServiceTest {

    @TempDir Path dir;

    private Optional<String> name(String fileName, String content) throws Exception {
        final Path file = Files.writeString(dir.resolve(fileName), content);
        return new PypiPackageFinderService(dir.toFile()).getPackageName(file);
    }

    @Test
    void readsQuotedNameFromPyprojectProjectTable() throws Exception {
        assertThat(
                        name(
                                "pyproject.toml",
                                """
                                [build-system]
                                requires = ["setuptools"]
                                name = "not-this-one"

                                [project]
                                # the distribution name
                                name = "my-package"  # trailing comment
                                version = "1.0"
                                """))
                .contains("my-package");
    }

    @Test
    void readsSingleQuotedName() throws Exception {
        assertThat(name("pyproject.toml", "[project]\nname='single'\n")).contains("single");
    }

    @Test
    void readsUnquotedNameFromSetupCfgMetadata() throws Exception {
        assertThat(name("setup.cfg", "[options]\nname = wrong\n\n[metadata]\nname = my_pkg\n"))
                .contains("my_pkg");
    }

    @Test
    void ignoresSubTablesAndMissingNames() throws Exception {
        assertThat(name("pyproject.toml", "[project.urls]\nname = \"x\"\n")).isEmpty();
        assertThat(name("setup.cfg", "[metadata]\nversion = 1\n")).isEmpty();
    }

    @Test
    void readsFileWithKeyWithoutSpaces() throws IOException {
        final Path file = Files.writeString(dir.resolve("pyproject.toml"), "[project]\nname=\"a\"");
        assertThat(PypiPackageFinderService.findValueInSection(file, "project", "name"))
                .contains("a");
    }
}
