plugins { id("com.android.application") }

android {
    namespace = "com.reelcounter"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.reelcounter"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
