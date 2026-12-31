/**
 * Runs the real StreamCore Core together with this companion, on the demo data of both, and takes the screenshots.
 * Neither app build knows about this: Core stays neutral, and nothing here ends up in an APK. See README.md.
 */
import java.io.File

val here = File(System.getProperty("render.companion") ?: error("Pass -Drender.companion=<checkout of the companion>"))

gradle.beforeProject {
    if (path != ":app") return@beforeProject
    val project = this
    val copied = layout.buildDirectory.dir("render-companion")
    val copy = tasks.register("renderCompanion", Sync::class.java) {
        from("$here/app/src/main/java") {
            include("nl/streamcore/metadata/tmdb/*.kt")
            exclude("**/LookupActivity.kt", "**/CompanionExperience.kt", "**/HostPairing.kt", "**/CompanionApp.kt")
        }
        into(copied)
    }
    val sandbox = configurations.create("renderSandbox") { isTransitive = false }
    val sandboxFiles = tasks.register("renderSandboxFiles", Sync::class.java) { from(sandbox); into(layout.buildDirectory.dir("robolectric")) }
    afterEvaluate {
        tasks.matching { it.name.startsWith("compile") && it.name.endsWith("Kotlin") || it.name.startsWith("ksp") }.configureEach { dependsOn(copy) }
        tasks.withType(Test::class.java).configureEach {
            dependsOn(sandboxFiles); outputs.upToDateWhen { false }; maxHeapSize = "2g"; forkEvery = 1; maxParallelForks = 3
            systemProperty("render.out", rootProject.file("build/render").path)
            System.getProperty("render.language")?.let{systemProperty("render.language",it)}
            System.getProperty("render.plain")?.let{systemProperty("render.plain",it)}
            systemProperty("robolectric.offline", "true")
            systemProperty("robolectric.dependency.dir", project.layout.buildDirectory.dir("robolectric").get().asFile.path)
        }
    }
    // The init script does not see the Android plugin's classes, so the few settings go through Groovy's dynamic access.
    apply(mapOf("from" to "$here/tools/render/android.gradle"))
}
