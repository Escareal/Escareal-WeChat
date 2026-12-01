enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")

pluginManagement {
    val offlineMavenDir = System.getenv("WEKITE_OFFLINE_MAVEN")
    repositories {
        if (!offlineMavenDir.isNullOrBlank()) {
            maven { url = uri(offlineMavenDir) }
        }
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

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    val offlineMavenDir = System.getenv("WEKITE_OFFLINE_MAVEN")
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (!offlineMavenDir.isNullOrBlank()) {
            maven { url = uri(offlineMavenDir) }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.topjohnwu.libsu")
            }
        }
        maven("https://api.xposed.info/") {
            content {
                includeGroup("de.robv.android.xposed")
            }
        }
        mavenCentral()
        val gprUser = providers.environmentVariable("ESCAREAL_WECHAT_BUILD_MAVEN_USER")
        val gprKey = providers.environmentVariable("ESCAREAL_WECHAT_BUILD_MAVEN_TOKEN")
        maven {
            name = "GitHubPackagesMiuix"
            url = uri("https://maven.pkg.github.com/compose-miuix-ui/miuix")
            if (gprUser.isPresent && gprKey.isPresent) {
                credentials {
                    username = gprUser.get()
                    password = gprKey.get()
                }
            }
        }
    }

    versionCatalogs {
        create("libs")
    }
}

plugins {
    // The private/offline build uses the locally supplied JDK 21. Gradle is
    // explicitly forbidden from auto-downloading a toolchain in gradle.properties.
}

rootProject.name = "escareal-wechat"

include(
    ":app",
    ":libs:common:annotation-scanner",
    ":libs:common:stubs",
    ":libs:common:bsh",
    ":libs:common:reflekt"
)
