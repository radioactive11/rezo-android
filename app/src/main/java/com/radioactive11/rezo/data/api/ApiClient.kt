package com.radioactive11.rezo.data.api

import com.radioactive11.rezo.AppConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

// A failed call to rezo-srv. `status` is the HTTP status (rezo-srv's error bodies are plain text,
// e.g. "invalid token", which becomes `body`), or 0 when no answer came (no connection) or the
// answer couldn't be read. Every failure from ApiClient is one of these, so callers can catch
// just ApiError (and never swallow a coroutine's cancellation by catching Exception).
class ApiError(val status: Int, val body: String) :
    Exception(body.ifEmpty { "Request failed with $status" })

// Calls rezo-srv (/api/v1) as the signed-in user, like the iPhone app's API enum and rezo-web's
// fetchWithClerkToken. `token` gives a fresh Clerk session token, or null when signed out.
class ApiClient(private val token: suspend () -> String?) {
    // The JSON settings for every reply and body. Unknown keys are skipped (the server adds fields
    // over time); a null field is left out of a body, as the iPhone app does.
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = true
    }

    // The iPhone app waits up to 60 seconds for an answer. The first ask for a song's similar
    // songs can take ~20 s while the server builds its list.
    private val http = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val baseUrl = AppConfig.API_BASE_URL.toHttpUrl()

    // GET `path` (with `query`) and decode the JSON body.
    suspend fun <T> get(path: String, query: List<Pair<String, String>>, reply: DeserializationStrategy<T>): T =
        decode(reply, send("GET", path, query, null))

    // Sends `method` to `path` with `body` as JSON and decodes the reply.
    suspend fun <B, T> send(
        method: String,
        path: String,
        body: B,
        bodyType: SerializationStrategy<B>,
        reply: DeserializationStrategy<T>,
    ): T = decode(reply, send(method, path, emptyList(), json.encodeToString(bodyType, body)))

    // Sends `method` to `path` with no body and decodes the reply: POST …/invite.
    suspend fun <T> send(method: String, path: String, reply: DeserializationStrategy<T>): T =
        decode(reply, send(method, path, emptyList(), null))

    // Sends `method` to `path` (with `body` as JSON, if any) for a reply with nothing to read, such
    // as 204 No Content: DELETE /api/v1/playlists/{id}, PUT /api/v1/likes/{id}.
    suspend fun <B> call(method: String, path: String, body: B, bodyType: SerializationStrategy<B>) {
        send(method, path, emptyList(), json.encodeToString(bodyType, body))
    }

    suspend fun call(method: String, path: String) {
        send(method, path, emptyList(), null)
    }

    suspend inline fun <reified T> get(path: String, vararg query: Pair<String, String>): T =
        get(path, query.toList(), serializer<T>())

    suspend inline fun <reified B, reified T> post(path: String, body: B): T =
        send("POST", path, body, serializer<B>(), serializer<T>())

    suspend inline fun <reified B, reified T> patch(path: String, body: B): T =
        send("PATCH", path, body, serializer<B>(), serializer<T>())

    private fun <T> decode(reply: DeserializationStrategy<T>, text: String): T = try {
        json.decodeFromString(reply, text)
    } catch (e: SerializationException) {
        throw ApiError(0, "Unreadable reply: ${e.message}")
    } catch (e: IllegalArgumentException) {
        throw ApiError(0, "Unreadable reply: ${e.message}")
    }

    // Sends the request, signed in, and returns the reply's body. Each try carries a fresh Clerk
    // token (they last a minute).
    private suspend fun send(method: String, path: String, query: List<Pair<String, String>>, body: String?): String {
        val url = baseUrl.newBuilder().addPathSegments(path.removePrefix("/")).apply {
            for ((name, value) in query) addQueryParameter(name, value)
        }.build()
        var attempt = 0
        while (true) {
            val token = token()
            val request = Request.Builder()
                .url(url)
                .method(method, requestBody(method, body))
                .apply { if (token != null) header("Authorization", "Bearer $token") }
                .build()
            val (status, text) = execute(request)
            if (status in 200..299) return text

            // A 401 right after sign-up usually means the Clerk webhook hasn't created the user in
            // rezo-srv yet, so it's worth trying again after these pauses.
            if (status == 401 && token != null && attempt < unauthorizedRetryDelaysMs.size) {
                delay(unauthorizedRetryDelaysMs[attempt])
                attempt += 1
                continue
            }
            throw ApiError(status, text.trim())
        }
    }

    // OkHttp wants a body (even an empty one) for POST, PUT and PATCH.
    private fun requestBody(method: String, body: String?): RequestBody? = when {
        body != null -> body.toRequestBody(jsonType)
        method == "POST" || method == "PUT" || method == "PATCH" -> ByteArray(0).toRequestBody(null)
        else -> null
    }

    // Runs the call off the main thread; cancelling the coroutine cancels the call.
    private suspend fun execute(request: Request): Pair<Int, String> = suspendCancellableCoroutine { continuation ->
        val call = http.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(ApiError(0, e.message ?: "No connection"))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use { it.code to it.body.string() }
                } catch (e: IOException) {
                    continuation.resumeWithException(ApiError(0, e.message ?: "No connection"))
                    return
                }
                continuation.resume(result)
            }
        })
    }

    private companion object {
        val jsonType = "application/json".toMediaType()
        val unauthorizedRetryDelaysMs = listOf(800L, 1600L)
    }
}
