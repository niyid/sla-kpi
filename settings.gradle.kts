pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "sla-kpi"

// New modules. The legacy Eclipse/Struts projects (sla-kpi-*, sla-kpi) are intentionally NOT part of this build.
include(":core", ":contract", ":app", ":server")
