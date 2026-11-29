package com.cantussanctimeinradi.app.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DriveAccountInfo
import com.cantussanctimeinradi.app.model.DriveFileSummary
import com.cantussanctimeinradi.app.model.DriveItemKind
import com.cantussanctimeinradi.app.model.SavedSnippet
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class DriveAuthExpiredException(message: String) : IOException(message)
class DriveApiException(val statusCode: Int, message: String) : IOException(message)

sealed class DriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val accountHint: DriveAccountInfo? = null
    ) : DriveAuthOutcome()
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class NeedsSignInIntent(val intent: Intent) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

@Serializable
data class DriveChantPayload(
    val format: String = "cantus-meinrad-chant-v1",
    val kind: String = "chant",
    val savedAt: String = "",
    val piece: ChantPiece
)

@Serializable
data class DriveSnippetPayload(
    val format: String = "cantus-meinrad-snippet-v1",
    val kind: String = "snippet",
    val savedAt: String = "",
    val snippet: SavedSnippet
)

@Serializable
private data class DriveFileMetadataRequest(
    val name: String,
    val mimeType: String? = null,
    val parents: List<String>? = null,
    val appProperties: Map<String, String>? = null
)

@Serializable
private data class DriveFileResponse(
    val id: String = "",
    val name: String = "",
    val mimeType: String = "",
    val modifiedTime: String = "",
    val size: String? = null,
    val appProperties: Map<String, String>? = null
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileResponse> = emptyList()
)

@Serializable
private data class GoogleUserInfoResponse(
    val email: String = "",
    val name: String = ""
)

/**
 * Native Android Google Drive API v3 client using Google Play Services AuthorizationClient
 * (`drive.file` non-restricted scope) and OkHttp HTTPS transport.
 *
 * Security boundaries:
 * - Short-lived OAuth2 access tokens stay strictly in memory and are never persisted or logged.
 * - All requests use HTTPS to official Google API hosts only.
 * - Drive query strings are escaped and file IDs are validated against strict identifier syntax.
 */
class GoogleDriveService {

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val USERINFO_EMAIL_SCOPE = "https://www.googleapis.com/auth/userinfo.email"
        const val USERINFO_PROFILE_SCOPE = "https://www.googleapis.com/auth/userinfo.profile"

        const val APP_FOLDER_NAME = "Cantus Sancti Meinradi"
        const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        const val JSON_MIME_TYPE = "application/json"
        const val DOCX_MIME_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

        private const val DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"
        private const val USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v3/userinfo"
        private const val SUMMARY_FIELDS = "id,name,mimeType,modifiedTime,size,appProperties"
        private const val MAX_DOWNLOAD_BYTES = 5 * 1024 * 1024 // 5 MB safety bound

        private val DRIVE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,128}$")

        internal val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
            explicitNulls = false
        }

        internal fun escapeDriveQueryValue(raw: String): String {
            return raw.replace("\\", "\\\\").replace("'", "\\'")
        }

        internal fun validateDriveFileId(fileId: String): String {
            val trimmed = fileId.trim()
            require(DRIVE_ID_REGEX.matches(trimmed)) { "Invalid Google Drive file identifier." }
            return trimmed
        }

        internal fun sanitizeFileName(raw: String, fallback: String, extension: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[/\\\\:*?\"<>|\\r\\n\\t]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(80)
                .ifBlank { fallback }
            return if (cleaned.endsWith(extension, ignoreCase = true)) cleaned else "$cleaned$extension"
        }

        internal fun clampAppProperty(value: String, maxBytes: Int = 96): String {
            val clean = value.replace(Regex("[\\r\\n\\t]+"), " ").trim()
            if (clean.toByteArray(Charsets.UTF_8).size <= maxBytes) return clean
            val sb = StringBuilder()
            var used = 0
            for (ch in clean) {
                val len = ch.toString().toByteArray(Charsets.UTF_8).size
                if (used + len > maxBytes) break
                sb.append(ch)
                used += len
            }
            return sb.toString()
        }

        internal fun buildMultipartRelatedBody(
            metadataJson: String,
            contentMimeType: String,
            contentBytes: ByteArray,
            boundary: String = "cantus_drive_${UUID.randomUUID().toString().replace("-", "")}"
        ): Pair<String, ByteArray> {
            val out = ByteArrayOutputStream()
            fun writeAscii(text: String) = out.write(text.toByteArray(Charsets.UTF_8))

            writeAscii("--$boundary\r\n")
            writeAscii("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            out.write(metadataJson.toByteArray(Charsets.UTF_8))
            writeAscii("\r\n--$boundary\r\n")
            writeAscii("Content-Type: $contentMimeType\r\n\r\n")
            out.write(contentBytes)
            writeAscii("\r\n--$boundary--\r\n")

            return "multipart/related; boundary=$boundary" to out.toByteArray()
        }

        internal fun parseChantJson(rawJson: String): ChantPiece {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val pieceObj = root["piece"]?.jsonObject ?: root
            val parsed = json.decodeFromJsonElement<ChantPiece>(pieceObj)
            require(parsed.lines.isNotEmpty()) { "Drive chant file contains no staff lines." }
            val now = Instant.now().toString()
            return parsed.copy(
                id = parsed.id.ifBlank { MeinradEngine.createChantId() },
                createdAt = parsed.createdAt.ifBlank { now },
                updatedAt = now,
                lines = parsed.lines.map { line ->
                    line.copy(
                        id = line.id.ifBlank { MeinradEngine.createLineId() },
                        tokens = line.tokens.map { tok ->
                            tok.copy(id = tok.id.ifBlank { MeinradEngine.createTokenId() })
                        }
                    )
                }
            )
        }

        internal fun parseSnippetJson(rawJson: String, fallbackTitle: String = "Drive Snippet"): SavedSnippet {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val snippetObj: JsonObject = root["snippet"]?.jsonObject ?: root
            if (snippetObj["tokens"] != null) {
                val parsed = runCatching {
                    json.decodeFromJsonElement<SavedSnippet>(snippetObj)
                }.getOrElse {
                    // Compatible fallback for web-app snippet payloads with slightly different fields
                    val tokens = json.decodeFromJsonElement<List<ChantToken>>(snippetObj.getValue("tokens"))
                    val clefStr = snippetObj["clef"]?.jsonPrimitive?.contentOrNull ?: "C4"
                    val clef = ClefType.entries.firstOrNull { it.name.equals(clefStr, ignoreCase = true) } ?: ClefType.C4
                    SavedSnippet(
                        id = snippetObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { MeinradEngine.createSnippetId() },
                        title = snippetObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { fallbackTitle },
                        clef = clef,
                        bFlatKey = snippetObj["bFlatKey"]?.jsonPrimitive?.booleanOrNull ?: false,
                        mode = snippetObj["mode"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        notes = snippetObj["notes"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        tokens = tokens,
                        updatedAt = Instant.now().toString()
                    )
                }
                require(parsed.tokens.isNotEmpty()) { "Drive snippet file contains no neumes." }
                return parsed.copy(
                    id = MeinradEngine.createSnippetId(),
                    title = parsed.title.ifBlank { fallbackTitle },
                    tokens = parsed.tokens.map { it.copy(id = MeinradEngine.createTokenId()) },
                    updatedAt = Instant.now().toString()
                )
            }
            // Fallback: if someone loads a single-line chant as a snippet
            val piece = parseChantJson(rawJson)
            val firstLine = piece.lines.first()
            return SavedSnippet(
                id = MeinradEngine.createSnippetId(),
                title = piece.title.ifBlank { fallbackTitle },
                clef = firstLine.clef,
                bFlatKey = firstLine.bFlatKey,
                mode = piece.mode,
                notes = piece.sourceRef,
                tokens = firstLine.tokens.map { it.copy(id = MeinradEngine.createTokenId()) },
                updatedAt = Instant.now().toString()
            )
        }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedFolderId: String? = null

    fun hasActiveToken(): Boolean = !cachedAccessToken.isNullOrBlank()

    fun currentAccessToken(): String? = cachedAccessToken

    fun clearSession() {
        cachedAccessToken = null
        cachedFolderId = null
    }

    @Suppress("DEPRECATION")
    private fun buildGoogleSignInOptions(): GoogleSignInOptions {
        return GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestScopes(Scope(DRIVE_FILE_SCOPE))
            .build()
    }

    @Suppress("DEPRECATION")
    fun getSignedInAccountHint(context: Context): DriveAccountInfo? {
        val last = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        val email = last.email.orEmpty()
        if (email.isBlank()) return null
        return DriveAccountInfo(email = email, displayName = last.displayName.orEmpty())
    }

    @Suppress("DEPRECATION")
    suspend fun signOut(context: Context) {
        clearSession()
        runCatching {
            suspendCancellableCoroutine { cont ->
                GoogleSignIn.getClient(context, buildGoogleSignInOptions())
                    .signOut()
                    .addOnCompleteListener {
                        if (cont.isActive) cont.resume(Unit)
                    }
            }
        }
    }

    /**
     * Initiates Google Sign-In & Drive OAuth 2.0 authorization using play-services-auth:
     * 1. Attempts Google Play Services AuthorizationClient (`drive.file` + profile scopes).
     * 2. If interactive consent is required, returns [DriveAuthOutcome.NeedsConsent].
     * 3. If no Google account is linked yet or AuthorizationClient requests sign-in, falls back to
     *    GoogleSignIn account picker ([DriveAuthOutcome.NeedsSignInIntent]) with Drive scope.
     */
    @Suppress("DEPRECATION")
    suspend fun requestAuthorization(context: Context): DriveAuthOutcome {
        // If a GoogleSignIn account with Drive scope is already signed in, try obtaining a fresh OAuth2 token directly
        val existingAccount = GoogleSignIn.getLastSignedInAccount(context)
        if (existingAccount != null && GoogleSignIn.hasPermissions(existingAccount, Scope(DRIVE_FILE_SCOPE))) {
            val tokenOutcome = fetchTokenForGoogleAccount(context, existingAccount)
            if (tokenOutcome is DriveAuthOutcome.Authorized || tokenOutcome is DriveAuthOutcome.NeedsSignInIntent) {
                return tokenOutcome
            }
        }

        val request = AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(DRIVE_FILE_SCOPE),
                    Scope(USERINFO_EMAIL_SCOPE),
                    Scope(USERINFO_PROFILE_SCOPE)
                )
            )
            .build()

        val authClientOutcome = suspendCancellableCoroutine<DriveAuthOutcome> { cont ->
            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val pendingIntent = result.pendingIntent
                    val token = result.accessToken
                    when {
                        result.hasResolution() && pendingIntent != null -> {
                            cont.resume(DriveAuthOutcome.NeedsConsent(pendingIntent))
                        }
                        !token.isNullOrBlank() -> {
                            cachedAccessToken = token
                            cont.resume(DriveAuthOutcome.Authorized(token, getSignedInAccountHint(context)))
                        }
                        else -> {
                            val signInIntent = GoogleSignIn.getClient(context, buildGoogleSignInOptions()).signInIntent
                            cont.resume(DriveAuthOutcome.NeedsSignInIntent(signInIntent))
                        }
                    }
                }
                .addOnFailureListener { error ->
                    if (!cont.isActive) return@addOnFailureListener
                    val apiEx = error as? ApiException
                    if (apiEx?.statusCode == CommonStatusCodes.SIGN_IN_REQUIRED ||
                        apiEx?.statusCode == CommonStatusCodes.RESOLUTION_REQUIRED ||
                        apiEx?.statusCode == CommonStatusCodes.API_NOT_CONNECTED
                    ) {
                        val signInIntent = GoogleSignIn.getClient(context, buildGoogleSignInOptions()).signInIntent
                        cont.resume(DriveAuthOutcome.NeedsSignInIntent(signInIntent))
                    } else {
                        cont.resume(DriveAuthOutcome.Error(mapAuthError(error)))
                    }
                }
        }

        return authClientOutcome
    }

    /**
     * Explicitly builds a Google Sign-In Intent for the Sign in with Google button flow.
     */
    @Suppress("DEPRECATION")
    fun createGoogleSignInIntent(context: Context): Intent {
        return GoogleSignIn.getClient(context, buildGoogleSignInOptions()).signInIntent
    }

    /**
     * Completes an interactive GoogleSignIn / UserRecoverableAuth result from StartActivityForResult.
     */
    @Suppress("DEPRECATION")
    suspend fun completeSignInFromIntent(context: Context, data: Intent?): DriveAuthOutcome {
        return try {
            val account = if (data != null && GoogleSignIn.getSignedInAccountFromIntent(data).isSuccessful) {
                GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
            } else {
                // Might be returning from UserRecoverableAuthException consent where account is already signed in
                GoogleSignIn.getLastSignedInAccount(context)
                    ?: GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
            }
            if (account == null) {
                return DriveAuthOutcome.Error("Google Sign-In was cancelled.")
            }
            fetchTokenForGoogleAccount(context, account)
        } catch (e: ApiException) {
            DriveAuthOutcome.Error(mapAuthError(e))
        } catch (e: Exception) {
            DriveAuthOutcome.Error(e.message ?: "Google Sign-In failed.")
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun fetchTokenForGoogleAccount(
        context: Context,
        account: GoogleSignInAccount
    ): DriveAuthOutcome = withContext(Dispatchers.IO) {
        val androidAccount = account.account
            ?: return@withContext DriveAuthOutcome.Error("Signed-in Google account did not expose an Android account handle.")
        val scopeStr = "oauth2:$DRIVE_FILE_SCOPE $USERINFO_EMAIL_SCOPE $USERINFO_PROFILE_SCOPE"
        try {
            val token = GoogleAuthUtil.getToken(context, androidAccount, scopeStr)
            if (token.isNotBlank()) {
                cachedAccessToken = token
                val hint = DriveAccountInfo(
                    email = account.email.orEmpty().ifBlank { androidAccount.name },
                    displayName = account.displayName.orEmpty()
                )
                DriveAuthOutcome.Authorized(token, hint)
            } else {
                DriveAuthOutcome.Error("Google Play Services returned an empty OAuth token.")
            }
        } catch (recoverable: UserRecoverableAuthException) {
            val recoveryIntent = recoverable.intent
            if (recoveryIntent != null) {
                DriveAuthOutcome.NeedsSignInIntent(recoveryIntent)
            } else {
                DriveAuthOutcome.Error("Additional Google Drive consent is required.")
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Error(mapAuthError(e))
        }
    }

    /**
     * Completes an interactive OAuth consent result returned from ActivityResultContracts.StartIntentSenderForResult.
     */
    fun completeAuthorizationFromIntent(context: Context, data: Intent?): DriveAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                cachedAccessToken = token
                DriveAuthOutcome.Authorized(token, getSignedInAccountHint(context))
            } else {
                DriveAuthOutcome.Error("Google Drive authorization was not granted.")
            }
        } catch (e: ApiException) {
            DriveAuthOutcome.Error(mapAuthError(e))
        } catch (e: Exception) {
            DriveAuthOutcome.Error(e.message ?: "Google Drive authorization failed.")
        }
    }

    private fun mapAuthError(error: Throwable): String {
        val apiEx = error as? ApiException
        return when (apiEx?.statusCode) {
            CommonStatusCodes.CANCELED, 12501 -> "Google Sign-In cancelled."
            CommonStatusCodes.NETWORK_ERROR -> "Network connection unavailable. Check your internet connection and try again."
            CommonStatusCodes.SIGN_IN_REQUIRED -> "Please sign in with a Google account on this device."
            CommonStatusCodes.DEVELOPER_ERROR, 10 ->
                "Google OAuth client is not yet registered for com.cantussanctimeinradi.app (SHA-1 fingerprint). Add an Android OAuth 2.0 Client ID and enable the Google Drive API in Google Cloud Console."
            else -> error.message?.takeIf { it.isNotBlank() }
                ?: "Could not authorize Google Drive on this device."
        }
    }

    suspend fun fetchAccountInfo(accessToken: String): DriveAccountInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(USERINFO_ENDPOINT)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()

        executeJsonRequest(request) { body ->
            val info = json.decodeFromString<GoogleUserInfoResponse>(body)
            DriveAccountInfo(
                email = info.email.ifBlank { "Google Drive Connected" },
                displayName = info.name
            )
        }
    }

    suspend fun ensureAppFolder(accessToken: String): String = withContext(Dispatchers.IO) {
        cachedFolderId?.let { return@withContext it }

        val escapedName = escapeDriveQueryValue(APP_FOLDER_NAME)
        val query = "mimeType = '$FOLDER_MIME_TYPE' and name = '$escapedName' and trashed = false"
        val searchUrl = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("pageSize", "1")
            .build()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val foundId = executeJsonRequest(searchReq) { body ->
            json.decodeFromString<DriveFileListResponse>(body).files.firstOrNull()?.id
        }

        if (!foundId.isNullOrBlank()) {
            cachedFolderId = foundId
            return@withContext foundId
        }

        val createMeta = DriveFileMetadataRequest(
            name = APP_FOLDER_NAME,
            mimeType = FOLDER_MIME_TYPE,
            appProperties = mapOf("cantusApp" to "true", "cantusFolder" to "root")
        )
        val createReq = Request.Builder()
            .url("$DRIVE_FILES_ENDPOINT?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(json.encodeToString(createMeta).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val createdId = executeJsonRequest(createReq) { body ->
            json.decodeFromString<DriveFileResponse>(body).id
        }
        require(createdId.isNotBlank()) { "Could not create '$APP_FOLDER_NAME' folder in Google Drive." }
        cachedFolderId = createdId
        createdId
    }

    suspend fun listFiles(accessToken: String): List<DriveFileSummary> = withContext(Dispatchers.IO) {
        val folderId = ensureAppFolder(accessToken)
        val escapedFolder = escapeDriveQueryValue(folderId)
        val query = "('$escapedFolder' in parents or appProperties has { key='cantusApp' and value='true' }) " +
            "and mimeType != '$FOLDER_MIME_TYPE' and trashed = false"

        val url = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "100")
            .addQueryParameter("fields", "files($SUMMARY_FIELDS)")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        executeJsonRequest(request) { body ->
            val list = json.decodeFromString<DriveFileListResponse>(body)
            list.files.map { it.toSummary() }
        }
    }

    suspend fun saveChant(
        accessToken: String,
        piece: ChantPiece,
        customFileName: String? = null,
        existingFileId: String? = null
    ): DriveFileSummary = withContext(Dispatchers.IO) {
        val folderId = ensureAppFolder(accessToken)
        val fileName = sanitizeFileName(
            raw = customFileName?.takeIf { it.isNotBlank() } ?: piece.title,
            fallback = "untitled-chant",
            extension = ".chant.json"
        )
        val payload = DriveChantPayload(
            savedAt = Instant.now().toString(),
            piece = piece
        )
        val contentBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val tokenCount = piece.lines.sumOf { it.tokens.size }
        val props = mapOf(
            "cantusApp" to "true",
            "cantusKind" to DriveItemKind.CHANT.apiValue,
            "cantusId" to clampAppProperty(piece.id, 64),
            "cantusTitle" to clampAppProperty(piece.title.ifBlank { "Untitled Chant" }),
            "cantusMode" to clampAppProperty(piece.mode, 24),
            "cantusType" to clampAppProperty(piece.liturgicalType, 40),
            "cantusTokens" to tokenCount.toString()
        )
        uploadMultipart(
            accessToken = accessToken,
            folderId = folderId,
            fileName = fileName,
            mimeType = JSON_MIME_TYPE,
            contentBytes = contentBytes,
            appProperties = props,
            existingFileId = existingFileId
        )
    }

    suspend fun saveSnippet(
        accessToken: String,
        snippet: SavedSnippet,
        customFileName: String? = null,
        existingFileId: String? = null
    ): DriveFileSummary = withContext(Dispatchers.IO) {
        val folderId = ensureAppFolder(accessToken)
        val fileName = sanitizeFileName(
            raw = customFileName?.takeIf { it.isNotBlank() } ?: snippet.title,
            fallback = "chant-snippet",
            extension = ".snippet.json"
        )
        val payload = DriveSnippetPayload(
            savedAt = Instant.now().toString(),
            snippet = snippet
        )
        val contentBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val props = mapOf(
            "cantusApp" to "true",
            "cantusKind" to DriveItemKind.SNIPPET.apiValue,
            "cantusId" to clampAppProperty(snippet.id, 64),
            "cantusTitle" to clampAppProperty(snippet.title.ifBlank { "Neume Snippet" }),
            "cantusMode" to clampAppProperty(snippet.mode, 24),
            "cantusClef" to clampAppProperty(snippet.clef.label, 16),
            "cantusTokens" to snippet.tokens.size.toString(),
            "cantusNotes" to clampAppProperty(snippet.notes, 80)
        )
        uploadMultipart(
            accessToken = accessToken,
            folderId = folderId,
            fileName = fileName,
            mimeType = JSON_MIME_TYPE,
            contentBytes = contentBytes,
            appProperties = props,
            existingFileId = existingFileId
        )
    }

    suspend fun uploadDocument(
        accessToken: String,
        fileName: String,
        mimeType: String,
        contentBytes: ByteArray,
        title: String,
        mode: String
    ): DriveFileSummary = withContext(Dispatchers.IO) {
        val folderId = ensureAppFolder(accessToken)
        val safeName = fileName.replace(Regex("[/\\\\:*?\"<>|\\r\\n\\t]+"), "_").take(100).ifBlank { "chant.docx" }
        val props = mapOf(
            "cantusApp" to "true",
            "cantusKind" to DriveItemKind.DOCUMENT.apiValue,
            "cantusTitle" to clampAppProperty(title.ifBlank { safeName }),
            "cantusMode" to clampAppProperty(mode, 24)
        )
        uploadMultipart(
            accessToken = accessToken,
            folderId = folderId,
            fileName = safeName,
            mimeType = mimeType,
            contentBytes = contentBytes,
            appProperties = props,
            existingFileId = null
        )
    }

    suspend fun downloadChant(accessToken: String, fileId: String): ChantPiece = withContext(Dispatchers.IO) {
        val safeId = validateDriveFileId(fileId)
        val raw = downloadTextMedia(accessToken, safeId)
        parseChantJson(raw)
    }

    suspend fun downloadSnippet(
        accessToken: String,
        fileId: String,
        fallbackTitle: String = "Drive Snippet"
    ): SavedSnippet = withContext(Dispatchers.IO) {
        val safeId = validateDriveFileId(fileId)
        val raw = downloadTextMedia(accessToken, safeId)
        parseSnippetJson(raw, fallbackTitle)
    }

    suspend fun deleteFile(accessToken: String, fileId: String): Unit = withContext(Dispatchers.IO) {
        val safeId = validateDriveFileId(fileId)
        val url = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addPathSegment(safeId)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            handleResponseErrors(resp.code, resp.body?.string().orEmpty())
        }
    }

    private fun uploadMultipart(
        accessToken: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        contentBytes: ByteArray,
        appProperties: Map<String, String>,
        existingFileId: String?
    ): DriveFileSummary {
        val isUpdate = !existingFileId.isNullOrBlank()
        val metadata = DriveFileMetadataRequest(
            name = fileName,
            mimeType = mimeType,
            parents = if (isUpdate) null else listOf(folderId),
            appProperties = appProperties
        )
        val metaJson = json.encodeToString(metadata)
        val (contentType, bodyBytes) = buildMultipartRelatedBody(metaJson, mimeType, contentBytes)

        val urlBuilder = DRIVE_UPLOAD_ENDPOINT.toHttpUrl().newBuilder()
        if (isUpdate) {
            urlBuilder.addPathSegment(validateDriveFileId(existingFileId!!))
        }
        val url = urlBuilder
            .addQueryParameter("uploadType", "multipart")
            .addQueryParameter("fields", SUMMARY_FIELDS)
            .build()

        val body = bodyBytes.toRequestBody(contentType.toMediaType())
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")

        val request = if (isUpdate) reqBuilder.patch(body).build() else reqBuilder.post(body).build()

        return executeJsonRequest(request) { responseBody ->
            json.decodeFromString<DriveFileResponse>(responseBody).toSummary()
        }
    }

    private fun downloadTextMedia(accessToken: String, safeId: String): String {
        val url = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addPathSegment(safeId)
            .addQueryParameter("alt", "media")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val source = resp.body?.byteStream()
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                handleResponseErrors(resp.code, errBody)
            }
            if (source == null) throw DriveApiException(resp.code, "Empty response from Google Drive.")
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = source.read(buf)
                if (read == -1) break
                total += read
                if (total > MAX_DOWNLOAD_BYTES) {
                    throw DriveApiException(413, "File exceeds maximum supported chant file size (5 MB).")
                }
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun <T> executeJsonRequest(request: Request, parser: (String) -> T): T {
        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            handleResponseErrors(resp.code, body)
            return parser(body)
        }
    }

    private fun handleResponseErrors(code: Int, body: String) {
        if (code in 200..299) return
        if (code == 401) {
            cachedAccessToken = null
            throw DriveAuthExpiredException("Google Drive session expired. Tap Connect Google Drive to sign in again.")
        }
        val apiMessage = extractGoogleErrorMessage(body)
        when (code) {
            403 -> throw DriveApiException(
                403,
                apiMessage ?: "Google Drive API access denied. Ensure the Google Drive API is enabled for your app project."
            )
            404 -> throw DriveApiException(404, "Requested file was not found in Google Drive.")
            else -> throw DriveApiException(code, apiMessage ?: "Google Drive request failed (HTTP $code).")
        }
    }

    private fun extractGoogleErrorMessage(body: String): String? {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                ?: obj["error_description"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    private fun DriveFileResponse.toSummary(): DriveFileSummary {
        val props = appProperties.orEmpty()
        val inferredKind = when {
            props["cantusKind"] != null -> DriveItemKind.fromApi(props["cantusKind"])
            name.endsWith(".snippet.json", ignoreCase = true) -> DriveItemKind.SNIPPET
            mimeType == DOCX_MIME_TYPE || name.endsWith(".docx", ignoreCase = true) -> DriveItemKind.DOCUMENT
            else -> DriveItemKind.CHANT
        }
        val cleanTitle = props["cantusTitle"]?.takeIf { it.isNotBlank() }
            ?: name.removeSuffix(".chant.json").removeSuffix(".snippet.json").removeSuffix(".json")
        return DriveFileSummary(
            id = id,
            name = name,
            mimeType = mimeType,
            kind = inferredKind,
            modifiedTime = modifiedTime,
            sizeBytes = size?.toLongOrNull() ?: 0L,
            title = cleanTitle,
            mode = props["cantusMode"].orEmpty(),
            liturgicalType = props["cantusType"].orEmpty(),
            clefLabel = props["cantusClef"].orEmpty(),
            tokenCount = props["cantusTokens"]?.toIntOrNull() ?: 0,
            notes = props["cantusNotes"].orEmpty()
        )
    }
}
