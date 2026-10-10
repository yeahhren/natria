rootProject.name = "natria"

pluginManagement {
    repositories {
        mavenLocal()
        maven { url = uri("https://maven.fabricmc.net/") }
        maven { url = uri("https://maven.ornithemc.net/releases") }
        maven { url = uri("https://maven.ornithemc.net/snapshots") }
        gradlePluginPortal()
    }
}

include("common")
include("frapi")
include("metal")
include("rso")
include("fabric")
