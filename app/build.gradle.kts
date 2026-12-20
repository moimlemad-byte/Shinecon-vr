plugins { id("com.android.application") }

android {
    namespace = "dev.kurucan.vision"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.shinecon.vr"
        minSdk = 33
        targetSdk = 35
        versionCode = 100
        versionName = "1.0.0-vision"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { aidl = true; buildConfig = true }
    androidResources { noCompress += "task" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.13.1")
    val camerax = "1.6.2"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("com.google.mediapipe:tasks-vision:1.5.0") {
        exclude(group = "androidx.work")
        exclude(group = "com.google.android.play")
    }
    implementation("com.google.ar:core:1.58.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
}
val downloadHandModel by tasks.registering {
    val model = layout.projectDirectory.file("src/main/assets/hand_landmarker.task")
    outputs.file(model)
    doLast {
        if (!model.asFile.exists()) {
            model.asFile.parentFile.mkdirs()
            val url = "https://raw.githubusercontent.com/yessGlory17/android-vision/3fb90eccd9990c2190d98c558481da67fbe78315/app/src/main/assets/hand_landmarker.task"
            ant.invokeMethod("get", mapOf("src" to url, "dest" to model.asFile, "verbose" to "false"))
        }
    }
}
tasks.named("preBuild").configure { dependsOn(downloadHandModel) }
