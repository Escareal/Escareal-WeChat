pluginManagement {
    val offlineMavenDir = System.getenv("WEKITE_OFFLINE_MAVEN")
    repositories {
        if (!offlineMavenDir.isNullOrBlank()) {
            maven { url = uri(offlineMavenDir) }
        }
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    val offlineMavenDir = System.getenv("WEKITE_OFFLINE_MAVEN")
    repositories {
        if (!offlineMavenDir.isNullOrBlank()) {
            maven { url = uri(offlineMavenDir) }
        }
        mavenCentral()
        google()
    }
}
