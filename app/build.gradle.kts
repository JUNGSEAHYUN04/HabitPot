plugins {
    id("com.android.application")
}

android {
    namespace = "kr.co.company.habitpot"
    compileSdk = 35

    defaultConfig {
        applicationId = "kr.co.company.habitpot"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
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
