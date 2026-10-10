plugins {
    id("multiloader-platform")

    id("fabric-loom") version ("1.18-SNAPSHOT")
    id("ploceus") version ("1.18-SNAPSHOT")
}

base {
    archivesName = "natria"
}

val configurationApiModJava: Configuration = configurations.create("apiJava") {
    isCanBeResolved = true
}

val configurationCommonModJava: Configuration = configurations.create("commonJava") {
    isCanBeResolved = true
}

val configurationFrapiModJava: Configuration = configurations.create("frapiJava") {
    isCanBeResolved = true
}

val configurationMetalModJava: Configuration = configurations.create("metalJava") {
    isCanBeResolved = true
}

val configurationMetalModResources: Configuration = configurations.create("metalResources") {
    isCanBeResolved = true
}

val configurationRsoModJava: Configuration = configurations.create("rsoJava") {
    isCanBeResolved = true
}

val configurationRsoModResources: Configuration = configurations.create("rsoResources") {
    isCanBeResolved = true
}

val configurationApiModSources: Configuration = configurations.create("apiSources") {
    isCanBeResolved = true
}

val configurationCommonModResources: Configuration = configurations.create("commonResources") {
    isCanBeResolved = true
}

val configurationFrapiModResources: Configuration = configurations.create("frapiResources") {
    isCanBeResolved = true
}

dependencies {
    configurationCommonModJava(project(path = ":common", configuration = "commonMainJava"))
    configurationApiModJava(project(path = ":common", configuration = "commonApiJava"))
    configurationCommonModJava(project(path = ":common", configuration = "commonBootJava"))
    if (BuildConfig.SUPPORT_FRAPI) configurationFrapiModJava(project(path = ":frapi", configuration = "frapiMainJava"))
    configurationMetalModJava(project(path = ":metal", configuration = "metalMainJava"))
    configurationRsoModJava(project(path = ":rso", configuration = "rsoMainJava"))

    configurationApiModSources(project(path = ":common", configuration = "commonApiSources"))

    configurationCommonModResources(project(path = ":common", configuration = "commonMainResources"))
    configurationCommonModResources(project(path = ":common", configuration = "commonApiResources"))
    configurationCommonModResources(project(path = ":common", configuration = "commonBootResources"))
    if (BuildConfig.SUPPORT_FRAPI) configurationFrapiModResources(project(path = ":frapi", configuration = "frapiMainResources"))
    configurationMetalModResources(project(path = ":metal", configuration = "metalMainResources"))
    configurationRsoModResources(project(path = ":rso", configuration = "rsoMainResources"))
}

sourceSets.apply {
    main {
        compileClasspath += configurationCommonModJava
        compileClasspath += configurationApiModJava
        compileClasspath += configurationMetalModJava
        compileClasspath += configurationRsoModJava
        runtimeClasspath += configurationCommonModJava
        runtimeClasspath += configurationMetalModJava
        runtimeClasspath += configurationRsoModJava
        runtimeClasspath += configurationApiModJava
        if (BuildConfig.SUPPORT_FRAPI) {
            compileClasspath += configurationFrapiModJava
            runtimeClasspath += configurationFrapiModJava
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${BuildConfig.MINECRAFT_VERSION}")
    mappings(ploceus.featherMappings(BuildConfig.FEATHER_BUILD))

    modImplementation("net.fabricmc:fabric-loader:${BuildConfig.FABRIC_LOADER_VERSION}")

    modImplementation("pl.tomgirl:pylon:${BuildConfig.PYLON_VERSION}")

    fun addOslModule(name: String, version: String) {
        modImplementation("net.ornithemc.osl-gen2:$name:$version")
    }

    addOslModule("resource-loader", BuildConfig.OSL_RESOURCE_LOADER_VERSION)
    addOslModule("core", BuildConfig.OSL_CORE_VERSION)
    addOslModule("entrypoints", BuildConfig.OSL_ENTRYPOINTS_VERSION)
    addOslModule("lifecycle-events", BuildConfig.OSL_LIFECYCLE_EVENTS_VERSION)
    addOslModule("executors", BuildConfig.OSL_EXECUTORS_VERSION)
    addOslModule("text-components", BuildConfig.OSL_TEXT_COMPONENTS_VERSION)

    compileOnly("org.lwjgl:lwjgl:3.4.3")
    compileOnly("org.lwjgl:lwjgl-opengl:3.4.3")
    compileOnly("org.lwjgl:lwjgl-sdl:3.4.3")
    compileOnly("org.jspecify:jspecify:1.0.0")
    implementation("it.unimi.dsi:fastutil:8.5.9")
    implementation("org.slf4j:slf4j-api:2.0.17")

    compileOnly("io.github.llamalad7:mixinextras-common:0.5.0")
    compileOnly("net.fabricmc:sponge-mixin:0.13.2+mixin.0.8.5")

    fun addEmbeddedLibrary(notation: String) {
        implementation(notation)
        include(notation)
    }

    addEmbeddedLibrary("org.joml:joml:1.10.8")
}

loom {
    accessWidenerPath.set(file("src/main/resources/sodium-fabric.accesswidener"))

    mixin {
        useLegacyMixinAp = false
    }

    runs {
        named("client") {
            client()
            configName = "Fabric/Client"
            ideConfigGenerated(true)
            runDir("run")
            vmArg("--enable-native-access=ALL-UNNAMED")
        }
    }
}

tasks {
    jar {
        from(configurationCommonModJava)
        from(configurationApiModJava)
        from(configurationMetalModJava)
        from(configurationRsoModJava)
        if (BuildConfig.SUPPORT_FRAPI) {
            from(configurationFrapiModJava)
        }
    }

    val apiJar = register<org.gradle.jvm.tasks.Jar>("apiJar") {
        archiveClassifier.set("api")
        from(configurationApiModJava)
        from(sourceSets.main.get().resources)
        destinationDirectory.set(file(rootProject.layout.buildDirectory).resolve("api"))
    }

    val apiSourcesJar = register<org.gradle.jvm.tasks.Jar>("apiSourcesJar") {
        archiveClassifier.set("api-sources")
        from(configurationApiModSources)
        from(sourceSets.main.get().resources)
        destinationDirectory.set(file(rootProject.layout.buildDirectory).resolve("api-sources"))
    }

    jar {
        destinationDirectory.set(file(rootProject.layout.buildDirectory).resolve("mods"))
    }

    processResources {
        from(configurationCommonModResources)
        from(configurationMetalModResources)
        from(configurationRsoModResources)
        if (BuildConfig.SUPPORT_FRAPI) {
            from(configurationFrapiModResources)
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = project.group as String
            artifactId = rootProject.name + "-" + project.name
            version = version

            from(components["java"])
        }

        create<MavenPublication>("mavenApi") {
            groupId = project.group as String
            artifactId = rootProject.name + "-" + project.name + "-api"
            version = version

            artifact(tasks.named("apiJar")) {
                classifier = null
            }

            artifact(tasks.named("apiSourcesJar")) {
                classifier = "sources"
            }

            pom.packaging = "jar"
        }
    }
}
