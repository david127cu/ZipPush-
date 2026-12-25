plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}
android {
    namespace = "app.zippush"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.zippush"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2"
    }
    signingConfigs.getByName("debug") {
        storeFile = file("zippush.keystore")
        storePassword = "zippush"
        keyAlias = "zippush"
        keyPassword = "zippush"
    }
    sourceSets.getByName("main").res.srcDirs("res")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("org.eclipse.jgit:org.eclipse.jgit:5.13.3.202401111512-r")
}
