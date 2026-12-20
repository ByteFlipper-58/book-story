@file:Suppress("UnstableApiUsage")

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
        maven {
            url = uri("https://jitpack.io")
            content { excludeGroup("ru.rustore.sdk") }
        }
        // RuStore SDKs (In-App Update & Review) for the ruStore flavor.
        maven { url = uri("https://nexus-external.rustore.ru/repository/maven-rustore-exposed") }
    }
}

rootProject.name = "Book's Story"
include(":app")