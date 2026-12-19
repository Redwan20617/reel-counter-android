plugins { id("com.android.application") }

android {
    namespace = "com.reelcounter"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.reelcounter"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
