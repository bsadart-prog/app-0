package africa.wano.nativeapp

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Google sign-in on the phone itself. The token WANO gives back is the same one the web screens use, so the web fallback screens open already signed in. */
object Auth {
    private const val WEB_CLIENT = "55562515274-97v0u95ogo7t61fnlr5am1jsbopvvuqa.apps.googleusercontent.com"
    private const val KEY = "wano.session"
    @Volatile var session: JSONObject? = null

    fun load(ctx: Context) {
        val s = ctx.getSharedPreferences("wano", Context.MODE_PRIVATE).getString(KEY, null)
        session = try { if (s != null) JSONObject(s) else null } catch (e: Exception) { null }
    }
    private fun save(ctx: Context, j: JSONObject?) {
        session = j
        ctx.getSharedPreferences("wano", Context.MODE_PRIVATE).edit().apply { if (j == null) remove(KEY) else putString(KEY, j.toString()) }.apply()
    }
    val token get() = session?.optString("token")
    val user get() = session?.optJSONObject("user")
    fun signOut(ctx: Context) = save(ctx, null)

    /** Asks Google for the account's ID token. Returns (token, null) or (null, message). */
    suspend fun googleToken(act: Activity): Pair<String?, String?> {
        return try {
            val opt = GetGoogleIdOption.Builder().setServerClientId(WEB_CLIENT).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
            val res = CredentialManager.create(act).getCredential(act, GetCredentialRequest.Builder().addCredentialOption(opt).build())
            val cred = res.credential
            if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null to "Google sign-in did not return an account."
            GoogleIdTokenCredential.createFrom(cred.data).idToken to null
        } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) { null to "Sign-in was cancelled."
        } catch (e: androidx.credentials.exceptions.NoCredentialException) { null to "No Google account on this phone. Add one in Settings, then try again."
        } catch (e: Exception) { null to "Google sign-in could not finish (" + e.javaClass.simpleName + "). Try again." }
    }

    /** Returns null on success, or a short message for the person. */
    suspend fun signIn(act: Activity): String? {
        val (tok, err) = googleToken(act); if (tok == null) return err
        val r = post("/v1/auth/google", JSONObject().put("credential", tok))
        return if (r.first in 200..299) { save(act, JSONObject(r.second)); null } else "Sign-in was not accepted (error ${r.first}). Try again."
    }

    suspend fun post(path: String, body: JSONObject): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            val c = URL(Cfg.API + path).openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 5000; c.readTimeout = 8000
            c.setRequestProperty("content-type", "application/json"); c.setRequestProperty("user-agent", Cfg.UA)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            code to txt
        } catch (e: Exception) { 0 to "" }
    }

    /** The web's WanoAccount.api: same server, bearer token from the signed-in session. Returns the status and the JSON body. */
    suspend fun api(method: String, path: String, body: JSONObject? = null): Pair<Int, JSONObject?> = withContext(Dispatchers.IO) {
        try {
            val c = URL(Cfg.API + path).openConnection() as HttpURLConnection
            c.requestMethod = method; c.connectTimeout = 6000; c.readTimeout = 10000
            c.setRequestProperty("content-type", "application/json"); c.setRequestProperty("user-agent", Cfg.UA)
            token?.takeIf { it.isNotBlank() }?.let { c.setRequestProperty("authorization", "Bearer $it") }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) } }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            code to (try { JSONObject(txt) } catch (e: Exception) { null })
        } catch (e: Exception) { 0 to null }
    }
}
