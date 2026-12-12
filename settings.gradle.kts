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

rootProject.name = "DriveCore"

include(
    ":app",
    ":domain",
    ":core:common",
    ":core:designsystem",
    ":core:car",
    ":core:telemetry-native",
    ":core:database",
    ":core:datastore",
    ":data:telemetry",
    ":data:session",
    ":data:alerts",
    ":feature:dashboard",
    ":feature:vehicle",
    ":feature:alerts",
    ":feature:bus",
    ":feature:simulator",
    ":feature:sessions",
    ":feature:settings",
    ":service:telemetry",
    ":rro:sample-oem",
    ":baselineprofile",
)
