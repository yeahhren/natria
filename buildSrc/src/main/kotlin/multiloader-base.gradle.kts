plugins {
    id("java-library")
    id("idea")
}

group = "net.caffeinemc"
version = BuildConfig.createVersionString(project)

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.withType<GenerateModuleMetadata>().configureEach {
    enabled = false
}

repositories {
    mavenCentral()

    exclusiveContent {
        forRepository {
            maven {
                name = "Clover Client"
                url = uri("https://maven.cloverclient.com/releases")
            }
        }
        filter {
            includeGroup("pl.tomgirl")
        }
    }

    exclusiveContent {
        forRepository {
            maven {
                name = "Modrinth"
                url = uri("https://api.modrinth.com/maven")
            }
        }
        filter {
            includeGroup("maven.modrinth")
        }
    }

    exclusiveContent {
        forRepository {
            maven {
                name = "Parchment"
                url = uri("https://maven.parchmentmc.org")
            }
        }
        filter {
            includeGroup("org.parchmentmc.data")
        }
    }
}

configurations.configureEach {
    resolutionStrategy.force("com.google.guava:guava:17.0")
    exclude(group = "org.lwjgl.lwjgl")
}
