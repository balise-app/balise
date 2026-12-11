// Pure Kotlin: run/lift/jump detection, piste matching, anti-cheat and the shared domain model. No Android types.
plugins { alias(libs.plugins.kotlin.jvm) }

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
