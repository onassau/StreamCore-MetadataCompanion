plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
}
android {
    namespace = "nl.streamcore.metadata.tmdb"
    compileSdk = 35
    defaultConfig {
        applicationId = "nl.streamcore.metadata.tmdb"
        minSdk = 29
        targetSdk = 35
        versionCode = 27
        versionName = "0.8.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        // Installs next to the signed release, like StreamCore Test: trying a build must not cost the token, logo and pairing.
        debug { applicationIdSuffix = ".uat" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
/** The demo: everything in Demo-data that the app reads. The documentation and the drawing tools stay out of the APK. */
abstract class DemoAssets : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val source: ConfigurableFileCollection
    @get:Internal abstract val root: DirectoryProperty
    @get:OutputDirectory abstract val output: DirectoryProperty
    @get:javax.inject.Inject abstract val files: FileSystemOperations
    @TaskAction fun copy() { files.sync { from(root) { include("metadata.json", "posters/*.jpg", "backdrops/*.jpg", "people/*.jpg", "video/*"); }; into(output) } }
}
val demoAssets = tasks.register<DemoAssets>("demoAssets") {
    root = rootProject.layout.projectDirectory.dir("Demo-data")
    source.from(rootProject.fileTree("Demo-data") { include("metadata.json", "posters/*.jpg", "backdrops/*.jpg", "people/*.jpg", "video/*") })
}
androidComponents { onVariants { it.sources.assets?.addGeneratedSourceDirectory(demoAssets, DemoAssets::output) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
