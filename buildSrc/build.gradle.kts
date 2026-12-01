plugins {
    `kotlin-dsl`
}

repositories {
    val offlineMavenDir = System.getenv("WEKITE_OFFLINE_MAVEN")
    if (!offlineMavenDir.isNullOrBlank()) {
        maven { url = uri(offlineMavenDir) }
    }
    mavenCentral()
    google()
}
