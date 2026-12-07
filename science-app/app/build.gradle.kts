plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "kr.noonscience.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "kr.noonscience.app"
        minSdk = 26
        targetSdk = 34
        // GitHub에서 빌드할 때마다 번호가 올라가서 새 APK를 덮어 설치할 수 있다
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    // 오늘의 연산과 같은 방식: 저장소에 둔 디버그용 키(비밀 아님, android/debug.keystore)로 늘 같은 서명을 해요.
    // 그래야 새 APK를 덮어 설치할 수 있고 로그인과 기록이 남아요. 앱 ID가 달라서 연산·사회 앱과 섞이지 않아요.
    signingConfigs {
        create("stable") {
            storeFile = file("../../android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("stable")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stable")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // 개인용 앱이라 스토어용 검사(대상 SDK 기한 등)로 빌드가 멈추지 않게 한다
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}
