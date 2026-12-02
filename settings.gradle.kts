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
        // 大体积/国内直连慢的依赖走阿里云镜像（yt-dlp AAR 近 200MB、haze）
        maven("https://maven.aliyun.com/repository/central") {
            content {
                includeGroup("io.github.junkfood02.youtubedl-android")
                includeGroup("dev.chrisbanes.haze")
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "SatisfyRead"
include(":app")
