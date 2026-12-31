package eg.eldabaa.tube.account

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import eg.eldabaa.tube.BuildConfig
import eg.eldabaa.tube.core.AccountGate

/**
 * دخول جوجل على مرحلتين: (1) اختيار الحساب من شيت جوجل، (2) تصريح youtube.readonly مثبّت على نفس الحساب.
 * بعد التصريح بنتأكد إنه لنفس الحساب ونفس الصلاحية، وإلا نرفض. (مبني على باتش Instinct v3 بعد مراجعة.)
 */
object GoogleAccount {
    sealed interface Step {
        data class Ready(val token: String) : Step
        data class Consent(val pi: PendingIntent) : Step
        data class Failed(val code: String) : Step { val arabic get() = arabicOf(code) }
    }

    suspend fun pick(context: Context): Result<String> = runCatching {
        if (BuildConfig.YOUTUBE_WEB_CLIENT_ID.isBlank()) error("E_NO_CLIENT_ID")
        val opt = GetGoogleIdOption.Builder().setServerClientId(BuildConfig.YOUTUBE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
        val cred = CredentialManager.create(context).getCredential(context, GetCredentialRequest.Builder().addCredentialOption(opt).build()).credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) error("E_NO_ID_TOKEN")
        GoogleIdTokenCredential.createFrom(cred.data).id.ifBlank { error("E_NO_ACCOUNT") }
    }

    fun authorize(activity: Activity, account: String): Step = try {
        val req = AuthorizationRequest.builder().setAccount(Account(account, "com.google"))
            .setRequestedScopes(listOf(Scope(AccountGate.SCOPE), Scope("email"))).build()  // email عشان نقدر نتأكد إن التصريح لنفس الحساب
        stepOf(Tasks.await(Identity.getAuthorizationClient(activity).authorize(req)), account)
    } catch (e: Throwable) { failOf(e) }

    fun consentResult(activity: Activity, data: Intent?, account: String?): Step = try {
        if (data == null || account.isNullOrBlank()) Step.Failed("E_CANCELLED")
        else stepOf(Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data), account)
    } catch (e: Throwable) { failOf(e) }

    private fun stepOf(r: AuthorizationResult, account: String): Step {
        if (r.hasResolution()) return r.pendingIntent?.let { Step.Consent(it) } ?: Step.Failed("E_NO_CONSENT_UI")
        @Suppress("DEPRECATION") val who = r.toGoogleSignInAccount()?.email
        if (!AccountGate.identityMatches(account, who, r.grantedScopes)) return Step.Failed(if (AccountGate.SCOPE !in r.grantedScopes) "E_SCOPE" else "E_ACCOUNT_MISMATCH")
        return r.accessToken?.takeIf { it.isNotBlank() }?.let { Step.Ready(it) } ?: Step.Failed("E_NO_TOKEN")
    }

    fun failOf(e: Throwable): Step.Failed {
        val m = e.message.orEmpty() + " " + e.javaClass.simpleName
        return Step.Failed(when {
            m.contains("E_") -> Regex("E_[A-Z_0-9]+").find(m)!!.value
            m.contains("Cancellation") || m.contains("cancel", true) -> "E_CANCELLED"
            m.contains("NoCredential") -> "E_NO_ACCOUNT"
            m.contains("DEVELOPER_ERROR", true) || m.contains(": 10:") -> "E_BAD_SIGNING"
            else -> "E_UNKNOWN"
        })
    }

    fun arabicOf(code: String): String = when (code) {
        "E_NO_CLIENT_ID" -> "النسخة دي مش متظبطة لربط الحساب."
        "E_CANCELLED" -> "الدخول اتلغى. دوس «اربط حساب يوتيوب» تاني."
        "E_NO_ACCOUNT" -> "مفيش حساب جوجل على التليفون. ضيفه من إعدادات التليفون."
        "E_BAD_SIGNING" -> "النسخة دي مش متسجلة عند جوجل لسه."
        "E_SCOPE" -> "ما اتسمحش بقراءة الاشتراكات."
        "E_ACCOUNT_MISMATCH" -> "الحساب اللي اتسمح غير اللي اخترته. جرّب تاني."
        "E_INCOMPLETE_SUBS" -> "الاشتراكات ما اتحملتش كلها. جرّب تاني."
        "E_NO_CHANNEL" -> "الحساب ده مالوش قناة يوتيوب."
        "E_HTTP_401" -> "التصريح خلص. اربط الحساب تاني."
        "E_HTTP_403" -> "يوتيوب رفض الطلب للحساب ده."
        else -> "ربط الحساب ما نجحش. جرّب تاني."
    }
}
