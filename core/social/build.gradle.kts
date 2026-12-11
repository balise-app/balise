// Firebase: sign-in, profiles, friends, leaderboards, live location. Raw tracks never leave the phone.
plugins { alias(libs.plugins.android.library) }

android {
    namespace = "app.balise.core.social"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
}

dependencies {
    api(project(":core:detection"))
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.coroutines.play.services)
    implementation(libs.coroutines.android)
    implementation(libs.core.ktx) // FileProvider for the share image
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
