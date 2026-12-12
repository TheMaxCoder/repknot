plugins { alias(libs.plugins.kotlin.jvm) }
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(libs.coroutines.core)
    testImplementation(libs.junit)
}

// Emits only invented examples. No model calls in the build or test suite.
tasks.register<JavaExec>("coachCases") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.repknot.domain.CoachCasesKt")
}
