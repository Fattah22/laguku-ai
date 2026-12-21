plugins { id("com.android.application") }
android {
    namespace = "id.laguku.ai"
    compileSdk = 34
    defaultConfig {
        applicationId = "id.laguku.ai"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.1.1"
    }
    signingConfigs {
        create("release") {
            val ks = System.getenv("RELEASE_KEYSTORE_PATH")
            if (!ks.isNullOrEmpty() && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: "laguku"
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD") ?: storePassword
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            val ks = System.getenv("RELEASE_KEYSTORE_PATH")
            signingConfig = if (!ks.isNullOrEmpty() && file(ks).exists())
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
