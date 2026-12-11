import java.util.Properties

plugins {
    id("com.android.application")
}

// 친구 기능(Firebase)의 프로젝트 ID와 웹 API 키는 git 에 올라가지 않는 local.properties 에서 읽는다.
// 비어 있으면 앱은 친구 기능 없이 동작하고, 친구 화면에 설정 안내가 나온다.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(key: String): String = (localProps.getProperty(key) ?: "").trim()

android {
    namespace = "kr.co.company.habitpot"
    compileSdk = 35

    defaultConfig {
        applicationId = "kr.co.company.habitpot"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "3.0"
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${localProp("FIREBASE_PROJECT_ID")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${localProp("FIREBASE_API_KEY")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// 한글 문자열이 Windows(MS949) 환경에서도 깨지지 않도록
tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

dependencies {
    // kotlin-stdlib 1.8.22와 옛 kotlin-stdlib-jdk7/jdk8 1.6.21의 클래스 중복을 막기 위해 버전을 하나로 맞춤
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.22"))
    implementation("androidx.appcompat:appcompat:1.7.0")
}
