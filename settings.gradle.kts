pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Lume"

include(
    ":app",
    ":core:designsystem",
    ":core:database",
    ":core:media",
    ":core:map",
    ":core:player",
    ":feature:library",
    ":feature:viewer",
    ":feature:show",
    ":feature:collections",
    ":feature:memories",
    ":feature:search",
    ":feature:editor",
    ":benchmark",
)
