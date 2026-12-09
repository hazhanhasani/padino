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
            url = uri("https://maven.tapsell.ir")
            content {
                includeGroup("ir.tapsell")
                includeGroup("ir.tapsell.mediation.adapter")
            }
        }
    }
}

rootProject.name = "Padino"
include(":app")
