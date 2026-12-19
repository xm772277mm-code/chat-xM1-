package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "GoogleWorkspaceService"

object GoogleWorkspaceScopes {
    val all = listOf(
        "https://www.googleapis.com/auth/gmail.readonly",
        "https://www.googleapis.com/auth/gmail.send",
        "https://www.googleapis.com/auth/calendar.readonly",
        "https://www.googleapis.com/auth/calendar.events",
        "https://www.googleapis.com/auth/drive.readonly",
        "https://www.googleapis.com/auth/documents.readonly",
        "https://www.googleapis.com/auth/spreadsheets.readonly",
        "https://www.googleapis.com/auth/contacts.readonly"
    )
}

data class GoogleQuickShortcut(
    val id: String,
    val label: String,
    val url: String
)

object GoogleQuickShortcuts {
    val items = listOf(
        GoogleQuickShortcut("gmail", "Gmail", "https://mail.google.com"),
        GoogleQuickShortcut("calendar", "Calendar", "https://calendar.google.com"),
        GoogleQuickShortcut("drive", "Drive", "https://drive.google.com"),
        GoogleQuickShortcut("docs", "Docs", "https://docs.google.com"),
        GoogleQuickShortcut("sheets", "Sheets", "https://sheets.google.com"),
        GoogleQuickShortcut("keep", "Keep", "https://keep.google.com"),
        GoogleQuickShortcut("maps", "Maps", "https://maps.google.com"),
        GoogleQuickShortcut("meet", "Meet", "https://meet.google.com"),
        GoogleQuickShortcut("translate", "Translate", "https://translate.google.com"),
        GoogleQuickShortcut("youtube", "YouTube", "https://www.youtube.com")
    )

    fun open(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open Google service URL: $url", e)
        }
    }
}

class GoogleWorkspaceService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun syncAll(accessToken: String, driveQuery: String = ""): GoogleWorkspaceSnapshot =
        coroutineScope {
            val emailsDeferred = async { fetchRecentEmails(accessToken) }
            val eventsDeferred = async { fetchUpcomingEvents(accessToken) }
            val filesDeferred = async { searchDriveFiles(accessToken, driveQuery) }
            val contactsDeferred = async { fetchContacts(accessToken) }

            val emailsRes = emailsDeferred.await()
            val eventsRes = eventsDeferred.await()
            val filesRes = filesDeferred.await()
            val contactsRes = contactsDeferred.await()

            val firstError = listOfNotNull(
                emailsRes.exceptionOrNull()?.localizedMessage,
                eventsRes.exceptionOrNull()?.localizedMessage,
                filesRes.exceptionOrNull()?.localizedMessage,
                contactsRes.exceptionOrNull()?.localizedMessage
            ).firstOrNull()

            GoogleWorkspaceSnapshot(
                isConnected = true,
                emails = emailsRes.getOrDefault(emptyList()),
                events = eventsRes.getOrDefault(emptyList()),
                files = filesRes.getOrDefault(emptyList()),
                contacts = contactsRes.getOrDefault(emptyList()),
                lastSyncedMillis = System.currentTimeMillis(),
                errorMessage = if (
                    emailsRes.isFailure && eventsRes.isFailure &&
                    filesRes.isFailure && contactsRes.isFailure
                ) firstError else null
            )
        }

    suspend fun fetchRecentEmails(accessToken: String): Result<List<GmailSummary>> =
        withContext(Dispatchers.IO) {
            try {
                val listReq = Request.Builder()
                    .url("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=6")
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                val ids = client.newCall(listReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Gmail HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONObject(body).optJSONArray("messages") ?: return@withContext Result.success(emptyList())
                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id")?.takeIf(String::isNotBlank) }
                }

                val summaries = ids.mapNotNull { id ->
                    val msgReq = Request.Builder()
                        .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date")
                        .header("Authorization", "Bearer $accessToken")
                        .build()
                    client.newCall(msgReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val obj = JSONObject(resp.body?.string().orEmpty())
                        val headers = obj.optJSONObject("payload")?.optJSONArray("headers")
                        var from = ""
                        var subject = ""
                        var date = ""
                        if (headers != null) {
                            for (i in 0 until headers.length()) {
                                val h = headers.optJSONObject(i) ?: continue
                                when (h.optString("name")) {
                                    "From" -> from = h.optString("value")
                                    "Subject" -> subject = h.optString("value")
                                    "Date" -> date = h.optString("value")
                                }
                            }
                        }
                        GmailSummary(
                            id = id,
                            from = from.ifBlank { "مرسل غير معروف" }.take(80),
                            subject = subject.ifBlank { "(بدون عنوان)" }.take(120),
                            snippet = obj.optString("snippet").take(200),
                            date = date.take(30)
                        )
                    }
                }
                Result.success(summaries)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "fetchRecentEmails failed", e)
                Result.failure(e)
            }
        }

    suspend fun sendEmail(
        accessToken: String,
        to: String,
        subject: String,
        bodyText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(to.contains("@")) { "عنوان البريد غير صالح." }
            val rfc2822 = buildString {
                append("To: ${to.trim()}\r\n")
                append("Subject: =?UTF-8?B?${Base64.encodeToString(subject.trim().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}?=\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n")
                append("\r\n")
                append(bodyText.trim())
            }
            val encoded = Base64.encodeToString(
                rfc2822.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val payload = JSONObject().put("raw", encoded).toString()
            val req = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(Unit)
                else Result.failure(IllegalStateException("فشل الإرسال (HTTP ${resp.code})"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "sendEmail failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchUpcomingEvents(accessToken: String): Result<List<CalendarEventItem>> =
        withContext(Dispatchers.IO) {
            try {
                val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val nowIso = URLEncoder.encode(isoFormat.format(Date()), "UTF-8")
                val req = Request.Builder()
                    .url("https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=8&singleEvents=true&orderBy=startTime&timeMin=$nowIso")
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Calendar HTTP ${resp.code}"))
                    }
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items")
                        ?: return@withContext Result.success(emptyList())

                    val items = (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        val startObj = o.optJSONObject("start")
                        val start = startObj?.optString("dateTime").takeIf { !it.isNullOrBlank() }
                            ?: startObj?.optString("date").orEmpty()
                        CalendarEventItem(
                            id = o.optString("id"),
                            summary = o.optString("summary").ifBlank { "(بدون عنوان)" },
                            startTime = start,
                            location = o.optString("location"),
                            htmlLink = o.optString("htmlLink")
                        )
                    }
                    Result.success(items)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "fetchUpcomingEvents failed", e)
                Result.failure(e)
            }
        }

    suspend fun createCalendarEvent(
        accessToken: String,
        title: String,
        startIso: String,
        endIso: String,
        description: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("summary", title.trim())
                .put("description", description.trim())
                .put("start", JSONObject().put("dateTime", startIso).put("timeZone", TimeZone.getDefault().id))
                .put("end", JSONObject().put("dateTime", endIso).put("timeZone", TimeZone.getDefault().id))
                .toString()

            val req = Request.Builder()
                .url("https://www.googleapis.com/calendar/v3/calendars/primary/events")
                .header("Authorization", "Bearer $accessToken")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(Unit)
                else Result.failure(IllegalStateException("فشل إنشاء الموعد (HTTP ${resp.code})"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "createCalendarEvent failed", e)
            Result.failure(e)
        }
    }

    suspend fun searchDriveFiles(accessToken: String, query: String): Result<List<DriveFileItem>> =
        withContext(Dispatchers.IO) {
            try {
                val safeQ = query.trim().replace("'", "\\'")
                val filter = if (safeQ.isNotEmpty()) {
                    "trashed = false and name contains '$safeQ'"
                } else {
                    "trashed = false"
                }
                val encodedQ = URLEncoder.encode(filter, "UTF-8")
                val req = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files?pageSize=12&orderBy=modifiedTime%20desc&fields=files(id,name,mimeType,modifiedTime,webViewLink)&q=$encodedQ")
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Drive HTTP ${resp.code}"))
                    }
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
                        ?: return@withContext Result.success(emptyList())

                    val files = (0 until arr.length()).mapNotNull { i ->
                        val f = arr.optJSONObject(i) ?: return@mapNotNull null
                        DriveFileItem(
                            id = f.optString("id"),
                            name = f.optString("name"),
                            mimeType = f.optString("mimeType"),
                            modifiedTime = f.optString("modifiedTime").take(10),
                            webViewLink = f.optString("webViewLink")
                        )
                    }
                    Result.success(files)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "searchDriveFiles failed", e)
                Result.failure(e)
            }
        }

    suspend fun fetchContacts(accessToken: String): Result<List<ContactItem>> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("https://people.googleapis.com/v1/people/me/connections?personFields=names,emailAddresses&pageSize=20")
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Contacts HTTP ${resp.code}"))
                    }
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("connections")
                        ?: return@withContext Result.success(emptyList())

                    val contacts = (0 until arr.length()).mapNotNull { i ->
                        val c = arr.optJSONObject(i) ?: return@mapNotNull null
                        val name = c.optJSONArray("names")?.optJSONObject(0)?.optString("displayName").orEmpty()
                        val email = c.optJSONArray("emailAddresses")?.optJSONObject(0)?.optString("value").orEmpty()
                        if (name.isBlank() && email.isBlank()) null
                        else ContactItem(name = name.ifBlank { email }, email = email)
                    }
                    Result.success(contacts)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "fetchContacts failed", e)
                Result.failure(e)
            }
        }

    fun buildContextSnippet(snapshot: GoogleWorkspaceSnapshot): String {
        if (!snapshot.isConnected) return ""
        return buildString {
            if (snapshot.emails.isNotEmpty()) {
                appendLine("=== أحدث رسائل Gmail ===")
                snapshot.emails.take(5).forEach {
                    appendLine("- ${it.subject} | من: ${it.from} | مقتطف: ${it.snippet}")
                }
            }
            if (snapshot.events.isNotEmpty()) {
                appendLine("=== مواعيد Google Calendar القادمة ===")
                snapshot.events.take(5).forEach {
                    appendLine("- ${it.summary} | الوقت: ${it.startTime} ${if (it.location.isNotBlank()) "| المكان: ${it.location}" else ""}")
                }
            }
            if (snapshot.files.isNotEmpty()) {
                appendLine("=== ملفات Google Drive / Docs / Sheets الأخيرة ===")
                snapshot.files.take(6).forEach {
                    appendLine("- [${it.kindLabel}] ${it.name} (${it.modifiedTime})")
                }
            }
        }.trim()
    }
}
