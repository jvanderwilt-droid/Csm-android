import java.io.File
import java.security.KeyStore
import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.cantussanctimeinradi.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cantussanctimeinradi.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "5.0"
    }

    val keystoreFile = rootProject.file("debug.keystore")

    // Collect candidate release signing properties from properties files, Gradle -P properties, and environment variables
    val signingLookup = linkedMapOf<String, String>()
    listOf(
        rootProject.file("keystore.properties"),
        rootProject.file("key.properties"),
        rootProject.file("signing.properties"),
        rootProject.file("release.properties"),
        rootProject.file("upload.properties"),
        project.file("keystore.properties"),
        project.file("key.properties"),
        project.file("signing.properties"),
        project.file("release.properties")
    ).filter { it.isFile }.forEach { propsFile ->
        runCatching {
            Properties().apply { propsFile.inputStream().use { load(it) } }
                .forEach { (k, v) ->
                    val key = k?.toString()?.trim().orEmpty()
                    val value = v?.toString()?.trim().orEmpty()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        signingLookup[key] = value
                    }
                }
        }
    }
    project.properties.forEach { (k, v) ->
        val value = v?.toString()?.trim().orEmpty()
        if (k.isNotBlank() && value.isNotEmpty()) {
            signingLookup[k] = value
        }
    }
    System.getenv().forEach { (k, v) ->
        val value = v?.trim().orEmpty()
        if (k.isNotBlank() && value.isNotEmpty()) {
            signingLookup.putIfAbsent(k, value)
        }
    }

    fun resolveExistingFile(rawPath: String?): File? {
        val cleaned = rawPath?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val direct = File(cleaned)
        if (direct.isAbsolute && direct.isFile) return direct
        val fromRoot = rootProject.file(cleaned)
        if (fromRoot.isFile) return fromRoot
        val fromProject = project.file(cleaned)
        if (fromProject.isFile) return fromProject
        return null
    }

    fun findValue(
        explicitKeys: List<String>,
        fallbackPredicate: (String) -> Boolean
    ): String? {
        for (key in explicitKeys) {
            signingLookup[key]?.takeIf { it.isNotBlank() }?.let { return it }
            signingLookup.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?.value?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return signingLookup.entries.firstOrNull { (rawKey, value) ->
            val k = rawKey.lowercase()
            value.isNotBlank() &&
                "debug" !in k &&
                "java" !in k &&
                "trust" !in k &&
                "cacert" !in k &&
                "ssl" !in k &&
                "proxy" !in k &&
                "http" !in k &&
                "firebase" !in k &&
                "gemini" !in k &&
                "oauth" !in k &&
                fallbackPredicate(k)
        }?.value
    }

    var releaseKeystoreFile: File? = run {
        val explicitPathKeys = listOf(
            "android.injected.signing.store.file",
            "RELEASE_STORE_FILE",
            "RELEASE_KEYSTORE_PATH",
            "RELEASE_KEYSTORE_FILE",
            "KEYSTORE_PATH",
            "KEYSTORE_FILE",
            "KEY_STORE_FILE",
            "KEY_STORE_PATH",
            "STORE_FILE",
            "STORE_PATH",
            "UPLOAD_KEYSTORE_PATH",
            "UPLOAD_KEYSTORE_FILE",
            "UPLOAD_STORE_FILE",
            "SIGNING_KEYSTORE_PATH",
            "SIGNING_KEYSTORE_FILE",
            "SIGNING_STORE_FILE",
            "ANDROID_KEYSTORE_PATH",
            "ANDROID_KEYSTORE_FILE",
            "ANDROID_RELEASE_KEYSTORE_PATH",
            "ANDROID_SIGNING_KEYSTORE_PATH",
            "PLAY_KEYSTORE_PATH",
            "releaseStoreFile",
            "releaseKeystorePath",
            "releaseKeystoreFile",
            "keystorePath",
            "keystoreFile",
            "storeFile",
            "storePath"
        )
        for (key in explicitPathKeys) {
            val candidate = signingLookup[key]
                ?: signingLookup.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
            resolveExistingFile(candidate)?.let { return@run it }
        }
        signingLookup.entries.firstNotNullOfOrNull { (rawKey, value) ->
            val k = rawKey.lowercase()
            if (
                "debug" !in k &&
                "password" !in k &&
                "pass" !in k &&
                "alias" !in k &&
                "base64" !in k &&
                ("keystore" in k || "store_file" in k || "storefile" in k || "signing_file" in k)
            ) {
                resolveExistingFile(value)
            } else null
        } ?: listOf(
            rootProject.file("release.keystore"),
            rootProject.file("release.jks"),
            rootProject.file("upload.keystore"),
            rootProject.file("upload-keystore.jks"),
            rootProject.file("upload_keystore.jks"),
            rootProject.file("keystore.jks"),
            rootProject.file("keystore.keystore"),
            rootProject.file("signing.keystore"),
            project.file("release.keystore"),
            project.file("release.jks"),
            project.file("upload.keystore")
        ).firstOrNull { it.isFile }
            ?: listOf(rootDir, projectDir)
                .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
                .firstOrNull { f ->
                    f.isFile &&
                        !f.name.contains("debug", ignoreCase = true) &&
                        (f.name.endsWith(".keystore", ignoreCase = true) ||
                            f.name.endsWith(".jks", ignoreCase = true) ||
                            f.name.endsWith(".p12", ignoreCase = true))
                }
    }

    // Support base64-encoded release keystore (file or env var) if no raw keystore file was found
    if (releaseKeystoreFile == null) {
        val base64Content = findValue(
            explicitKeys = listOf(
                "RELEASE_KEYSTORE_BASE64",
                "KEYSTORE_BASE64",
                "UPLOAD_KEYSTORE_BASE64",
                "ANDROID_KEYSTORE_BASE64",
                "SIGNING_KEYSTORE_BASE64",
                "releaseKeystoreBase64",
                "keystoreBase64"
            ),
            fallbackPredicate = { k -> "keystore" in k && "base64" in k }
        ) ?: listOf(
            rootProject.file("release.keystore.base64"),
            rootProject.file("upload.keystore.base64"),
            project.file("release.keystore.base64")
        ).firstOrNull { it.isFile }?.readText()?.trim()

        if (!base64Content.isNullOrBlank()) {
            runCatching {
                val decoded = Base64.getMimeDecoder().decode(base64Content)
                val tmpFile = layout.buildDirectory.file("tmp/release-signing.keystore").get().asFile
                tmpFile.parentFile?.mkdirs()
                tmpFile.writeBytes(decoded)
                if (tmpFile.isFile && tmpFile.length() > 0) {
                    releaseKeystoreFile = tmpFile
                }
            }
        }
    }

    val releaseStorePassword = findValue(
        explicitKeys = listOf(
            "android.injected.signing.store.password",
            "RELEASE_STORE_PASSWORD",
            "RELEASE_KEYSTORE_PASSWORD",
            "KEYSTORE_PASSWORD",
            "KEY_STORE_PASSWORD",
            "STORE_PASSWORD",
            "KEYSTORE_PASS",
            "STORE_PASS",
            "UPLOAD_KEYSTORE_PASSWORD",
            "UPLOAD_STORE_PASSWORD",
            "SIGNING_STORE_PASSWORD",
            "SIGNING_KEYSTORE_PASSWORD",
            "ANDROID_KEYSTORE_PASSWORD",
            "ANDROID_RELEASE_KEYSTORE_PASSWORD",
            "ANDROID_SIGNING_STORE_PASSWORD",
            "PLAY_KEYSTORE_PASSWORD",
            "releaseStorePassword",
            "releaseKeystorePassword",
            "keystorePassword",
            "storePassword"
        ),
        fallbackPredicate = { k -> ("store" in k || "keystore" in k) && ("password" in k || "pass" in k) }
    )

    var releaseKeyAlias = findValue(
        explicitKeys = listOf(
            "android.injected.signing.key.alias",
            "RELEASE_KEY_ALIAS",
            "KEY_ALIAS",
            "UPLOAD_KEY_ALIAS",
            "SIGNING_KEY_ALIAS",
            "ANDROID_KEY_ALIAS",
            "ANDROID_RELEASE_KEY_ALIAS",
            "ANDROID_SIGNING_KEY_ALIAS",
            "PLAY_KEY_ALIAS",
            "KEYALIAS",
            "ALIAS",
            "releaseKeyAlias",
            "keyAlias"
        ),
        fallbackPredicate = { k ->
            "alias" in k && ("key" in k || "release" in k || "signing" in k || "upload" in k || "store" in k)
        }
    )

    val releaseKeyPassword = findValue(
        explicitKeys = listOf(
            "android.injected.signing.key.password",
            "RELEASE_KEY_PASSWORD",
            "KEY_PASSWORD",
            "KEY_PASS",
            "UPLOAD_KEY_PASSWORD",
            "SIGNING_KEY_PASSWORD",
            "ANDROID_KEY_PASSWORD",
            "ANDROID_RELEASE_KEY_PASSWORD",
            "ANDROID_SIGNING_KEY_PASSWORD",
            "PLAY_KEY_PASSWORD",
            "KEYPASSWORD",
            "releaseKeyPassword",
            "keyPassword"
        ),
        fallbackPredicate = { k ->
            "key" in k && ("password" in k || "pass" in k) && "keystore" !in k && "store" !in k
        }
    ) ?: releaseStorePassword

    if (releaseKeyAlias.isNullOrBlank() && releaseKeystoreFile?.isFile == true && !releaseStorePassword.isNullOrBlank()) {
        releaseKeyAlias = runCatching {
            val ks = KeyStore.getInstance(releaseKeystoreFile!!, releaseStorePassword.toCharArray())
            val aliases = ks.aliases()
            if (aliases.hasMoreElements()) aliases.nextElement() else null
        }.getOrNull()
    }

    val hasCompleteReleaseSigning = releaseKeystoreFile?.isFile == true &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    signingConfigs {
        create("debugConfig") {
            if (keystoreFile.isFile) {
                storeFile = keystoreFile
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        create("release") {
            if (hasCompleteReleaseSigning) {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            if (keystoreFile.isFile) {
                signingConfig = signingConfigs.getByName("debugConfig")
            }
        }
        release {
            isMinifyEnabled = false
            if (hasCompleteReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.auth)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
}
