plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "kr.noonsocial.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "kr.noonsocial.app"
        minSdk = 26
        targetSdk = 34
        // GitHub에서 빌드할 때마다 번호가 올라가서 새 APK를 덮어 설치할 수 있다
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    // 서명 키를 고정해야 새 APK를 덮어 설치할 수 있다(키가 바뀌면 앱을 지워야 하고 기록도 지워진다).
    // 키 비밀번호는 저장소에 두지 않고 GitHub 비밀 값 SOCIAL_KEY_PASSWORD에서 읽는다.
    // 키 파일(social.jks)은 처음 빌드할 때 그 비밀번호로 만들어 저장소에 넣는다(비밀번호 없이는 쓸 수 없음).
    val keyPw = System.getenv("SOCIAL_KEY_PASSWORD") ?: ""
    val keyFile = file("social.jks")
    signingConfigs {
        create("fixed") {
            storeFile = keyFile
            storePassword = keyPw
            keyAlias = "social"
            keyPassword = keyPw
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = if (keyPw.isNotEmpty() && keyFile.exists()) signingConfigs.getByName("fixed")
                            else signingConfigs.getByName("debug")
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
