import org.gradle.api.Project

object BuildConfig {
    val MINECRAFT_VERSION: String = "1.8.9"
    val FEATHER_BUILD: String = "2"
    val FABRIC_LOADER_VERSION: String = "0.19.5"
    val OSL_RESOURCE_LOADER_VERSION: String = "0.8.1+mc1.8.2-pre5-mc1.12.2"
    val OSL_CORE_VERSION: String = "0.11.0+mc14w27a-mc1.14.4"
    val OSL_ENTRYPOINTS_VERSION: String = "0.6.1+mc13w16a-mc1.14.4"
    val OSL_LIFECYCLE_EVENTS_VERSION: String = "0.6.1+mc13w36a-mc19w07a"
    val OSL_EXECUTORS_VERSION: String = "0.1.0+mc14w21a-mc1.13.2"
    val OSL_TEXT_COMPONENTS_VERSION: String = "0.1.0-alpha.6+mc13w36a-mc1.14.4"
    val PYLON_VERSION: String = "0.2.1"
    val SUPPORT_FRAPI : Boolean = true

    // https://semver.org/
    val MOD_VERSION: String = "0.9.3-alpha.1"

    val MINECRAFT_VERSION_SHORT: String = MINECRAFT_VERSION
            .replace("-snapshot-", "s")
            .replace("-pre-", "p")
            .replace("-rc-", "r")

    val RELEASE_TAG: String = "mc$MINECRAFT_VERSION_SHORT-$MOD_VERSION"

    val CURSEFORGE_PROJECT_ID = "394468"
    val MODRINTH_PROJECT_ID = "AANobbMI"

    fun createVersionString(project: Project): String {
        val builder = StringBuilder()

        val isReleaseBuild = project.hasProperty("build.release")
        val buildId = System.getenv("GITHUB_RUN_NUMBER")

        if (isReleaseBuild) {
            builder.append(MOD_VERSION)
        } else {
            builder.append(MOD_VERSION.substringBefore('-'))
            builder.append("-SNAPSHOT")
        }

        builder.append("+mc").append(MINECRAFT_VERSION_SHORT)

        if (!isReleaseBuild) {
            if (buildId != null) {
                builder.append("-build.${buildId}")
            } else {
                builder.append("-local")
            }
        }

        return builder.toString()
    }

    fun calculateGitHash(project: Project): String = try {
        val output = project.providers.exec {
            workingDir(project.projectDir)
            commandLine("git", "rev-parse", "HEAD")
        }
        output.standardOutput.asText.get().trim()
    } catch (_: Throwable) {
        "unknown"
    }

    fun getChangelog(project: Project): String = project.rootProject.file("CHANGELOG.md").readText()
            .split("----------")[1]
            .trim()
            .replace("[ReleaseTag]()", RELEASE_TAG)
            .replace("[MCVersion]()", MINECRAFT_VERSION)
            .replace("[SodiumVersion]()", MOD_VERSION)
}
