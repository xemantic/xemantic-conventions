/*
 * Copyright 2026 Kazimierz Pogoda / Xemantic
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xemantic.gradle.conventions.functional

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Verifies that nothing is published, or announced, before every module has been built.
 *
 * The assertions are on task *dependencies*, by requesting a single task and looking at what
 * comes with it. Requesting `build` together with the release tasks, the way a release workflow
 * does, proves nothing in a dry run, which lists the tasks in one valid order whether or not
 * anything enforces it.
 */
class ReleaseOrderingFunctionalTest {

    @TempDir
    lateinit var projectDir: File

    private lateinit var project: GradleProjectFixture

    @BeforeEach
    fun setup() {
        project = GradleProjectFixture(projectDir)
        project.file("settings.gradle.kts", """
            rootProject.name = "release-project"
            include(":library", ":library-test")
        """)
        project.file("build.gradle.kts", """
            plugins {
                base
                id("org.jreleaser")
                id("com.xemantic.gradle.xemantic-conventions")
            }

            xemantic {
                description = "A test project"
                inceptionYear = "2025"
                applyAllConventions()
            }
        """)
        // stands for a module with com.vanniktech.maven.publish applied
        project.file("library/build.gradle.kts", """
            plugins {
                base
            }

            val upload = tasks.register("publishMavenPublicationToMavenCentralRepository")
            tasks.register("publishToMavenCentral") {
                dependsOn(upload)
            }
        """)
        // publishes nothing, so no publishing task has a reason of its own to wait for it
        project.file("library-test/build.gradle.kts", """
            plugins {
                base
            }
        """)
    }

    @Test
    fun `should build every module before publishing any`() {
        // when
        val result = project.build(":library:publishToMavenCentral", "--dry-run")

        // then
        val tasks = result.output.lines()
        assert(":library:build SKIPPED" in tasks)
        assert(":library-test:build SKIPPED" in tasks)
    }

    @Test
    fun `should build every module before the task uploading a publication`() {
        // when
        val result = project.build(
            ":library:publishMavenPublicationToMavenCentralRepository", "--dry-run"
        )

        // then
        val tasks = result.output.lines()
        assert(":library:build SKIPPED" in tasks)
        assert(":library-test:build SKIPPED" in tasks)
    }

    @Test
    fun `should build and publish every module before announcing the release`() {
        // when
        val result = project.build("jreleaserAnnounce", "--dry-run")

        // then
        val tasks = result.output.lines()
        assert(":library-test:build SKIPPED" in tasks)
        assert(":library:publishToMavenCentral SKIPPED" in tasks)
        assert(tasks.last { it.startsWith(":") } == ":jreleaserAnnounce SKIPPED")
    }

}
