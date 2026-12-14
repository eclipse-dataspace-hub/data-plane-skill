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

plugins {
    java
    `java-library`
    id("com.gradleup.shadow") version "9.4.1"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.eclipse.dataplane-core:dataplane-sdk-core:1.3.0")
    implementation("org.eclipse.dataplane-core:dataplane-sdk-postgresql:1.3.0")
    implementation("org.eclipse.dataplane-core:dataplane-sdk-jakarta-ee:1.3.0")

    implementation("org.eclipse.jetty:jetty-server:12.1.15")
    implementation("org.eclipse.jetty.ee10:jetty-ee10-servlet:12.1.15")
    implementation("org.eclipse.jetty:jetty-http:12.1.15")
    implementation("org.glassfish.jersey.containers:jersey-container-servlet:4.0.3")
    implementation("org.glassfish.jersey.inject:jersey-hk2:4.0.3")
    implementation("org.glassfish.jersey.media:jersey-media-json-jackson:4.0.3")
    implementation("org.glassfish.jersey.media:jersey-media-multipart:4.0.3")

    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    // SDK 1.3.0 already supplies this version at runtime; expose it for signed-JWT fixtures.
    testCompileOnly("com.nimbusds:nimbus-jose-jwt:10.11")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Isolate action tests from HTTP and worker threads without changing the final backend.
    testImplementation("org.mockito:mockito-core:5.25.0")
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

tasks.shadowJar {
    manifest {
        attributes["Main-Class"] = "org.eclipse.dataspacehub.example.dataplane.DataplaneApplication"
    }
}

tasks.test {
    useJUnitPlatform()
}

tasks.register("syntheticTest") {
    description = "Compatibility alias for the JUnit test suite."
    group = "verification"
    dependsOn(tasks.test)
}
