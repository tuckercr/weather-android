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
        // The shared rules (com.fangjet.sunnymisty:rules). GitHub Packages needs a token that can
        // read packages even for a public repo: gpr.user and gpr.key in ~/.gradle/gradle.properties,
        // or GITHUB_ACTOR and GITHUB_TOKEN in CI.
        maven {
            url = uri("https://maven.pkg.github.com/tuckercr/sunny-misty-shared")
            content { includeGroup("com.fangjet.sunnymisty") }
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
        }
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
 