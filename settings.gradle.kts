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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // yt-dlp 的 AAR 接近 200MB，走阿里云镜像避免 Maven Central 直连超时
        maven("https://maven.aliyun.com/repository/central") {
            content {
                includeGroup("io.github.junkfood02.youtubedl-android")
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "SatisfyRead"
include(":app")
