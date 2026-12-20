plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Only the project URL and publishable key reach the app. They come from the repo's untracked
// .env, else the machine file ~/.config/repknot/local.env (so a clone or worktree builds the same
// dev app); never put DB URLs, passwords, or secret keys into BuildConfig.
fun envFile(file: File): Map<String, String> = file.takeIf { it.exists() }?.readLines()
    ?.mapNotNull { line -> Regex("^([A-Za-z0-9_]+)=(.*)$").find(line)?.destructured?.let { (k, v) -> k to v.trim() } }
    ?.toMap().orEmpty()
val machineEnv = File(System.getenv("XDG_CONFIG_HOME") ?: "${System.getProperty("user.home")}/.config", "repknot/local.env")
val dotenv: Map<String, String> = envFile(machineEnv).filterKeys { it == "SUPABASE_URL" || it == "SUPABASE_PUBLISHABLE_KEY" } +
    envFile(rootProject.file("../.env"))
android {
    namespace = "com.repknot.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.repknot.app"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "SUPABASE_URL", "\"${dotenv["SUPABASE_URL"].orEmpty()}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${dotenv["SUPABASE_PUBLISHABLE_KEY"].orEmpty()}\"")
    }
    // Only the isolated emulator build contains the prepared-result UI and local HTTP policy.
    buildTypes {
        create("coachLab") {
            initWith(getByName("debug"))
            matchingFallbacks += "debug"
            applicationIdSuffix = ".coachlab"
            val port = providers.gradleProperty("coachLabPort").orNull?.toInt()?.also { require(it in 1024..65535) }
            val endpoint = port?.let { "http://10.0.2.2:$it" }.orEmpty()
            buildConfigField("String", "SUPABASE_URL", "\"$endpoint\"")
            buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"local-demo\"")
        }
    }
    for (variant in listOf("debug", "release")) {
        sourceSets.getByName(variant).kotlin.directories.add("src/standard/java")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
dependencies {
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.core)
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.reorderable)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.junit)
}
