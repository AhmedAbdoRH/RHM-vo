package com.rhmvo.office.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class AuthService(
    private val sessionStore: SessionStore? = null
) {
    suspend fun signIn(username: String): String = withContext(Dispatchers.IO) {
        val tokens = requestSignInOrSignUp(username)
        sessionStore?.saveSession(username, tokens)
        tokens.idToken
    }

    private fun requestSignInOrSignUp(username: String): AuthTokens {
        val payload = JSONObject().apply {
            put("email", "$username@rhmvo.app")
            put("password", "rhmvo-$username-office-2026")
            put("returnSecureToken", true)
        }.toString()

        val signInResult = postJson(SIGN_IN_URL, payload)
        if (signInResult.code in 200..299) {
            return parseTokens(signInResult.body)
        }

        val errorMessage = extractErrorMessage(signInResult.body)
        if (errorMessage.contains("EMAIL_NOT_FOUND")) {
            val signUpResult = postJson(SIGN_UP_URL, payload)
            if (signUpResult.code in 200..299) {
                return parseTokens(signUpResult.body)
            }
            throw FirebaseRestException(
                signUpResult.code,
                extractErrorMessage(signUpResult.body).ifBlank { "Sign-up failed" }
            )
        }

        throw FirebaseRestException(
            signInResult.code,
            errorMessage.ifBlank { "Sign-in failed" }
        )
    }

    private fun postJson(endpoint: String, jsonBody: String): HttpResponse {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return try {
            connection.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            HttpResponse(code = code, body = body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseTokens(rawBody: String): AuthTokens {
        val json = JSONObject(rawBody)
        val idToken = json.optString("idToken")
        val refreshToken = json.optString("refreshToken")
        val expiresInSeconds = json.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
        if (idToken.isBlank()) {
            throw FirebaseRestException(500, "Missing idToken in auth response")
        }
        return AuthTokens(
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtEpochMs = System.currentTimeMillis() + expiresInSeconds * 1000L
        )
    }

    private fun extractErrorMessage(rawBody: String): String {
        return runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
    }

    private data class HttpResponse(
        val code: Int,
        val body: String
    )

    private companion object {
        const val API_KEY = "AIzaSyDIqMlGDV2-8x7ltCt36odRH5u3L5bT1ZY"
        const val SIGN_IN_URL =
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$API_KEY"
        const val SIGN_UP_URL =
            "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API_KEY"
    }
}
