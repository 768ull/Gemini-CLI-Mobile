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

rootProject.name = "GeminiCliMobile"

include(":app")
include(":proot-engine")
include(":session-core")
include(":termlib")

project(":proot-engine").projectDir = file("../third_party/pr/android/proot-engine")
project(":session-core").projectDir = file("../third_party/pr/android/session-core")
project(":termlib").projectDir = file("../third_party/pr/android/termlib")
