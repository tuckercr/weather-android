pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Sunny and Misty"
include(":app")
include(":weather-api")

// The rules shared with the iOS app (tuckercr/sunny-misty-shared). Built from a checkout next to
// this one when there is one, so a rule can change in both apps before it's published; set
// sunnyMisty.rulesFromMaven=true to use the published library instead.
val sharedRules = file("../sunny-misty-shared")
if (sharedRules.isDirectory && providers.gradleProperty("sunnyMisty.rulesFromMaven").orNull != "true") {
    includeBuild(sharedRules) {
        dependencySubstitution {
            substitute(module("com.fangjet.sunnymisty:rules")).using(project(":rules"))
        }
    }
}
 