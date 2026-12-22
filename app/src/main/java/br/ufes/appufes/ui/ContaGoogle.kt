package br.ufes.appufes.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import br.ufes.appufes.MainActivity
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.system.exitProcess

/** Acesso só à pasta oculta do app no Drive (escopo drive.appdata, não vê seus arquivos). */
object ContaGoogle {
    private val pedido = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
        .build()

    /** Só leitura do Gmail da conta [email] (o e-mail institucional), separado da conta do Drive. */
    fun pedidoGmail(email: String): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/gmail.readonly")))
        .setAccount(android.accounts.Account(email, "com.google"))
        .build()

    /** Token sem mostrar nada; nulo se for preciso você autorizar de novo (pelos Ajustes). */
    suspend fun tokenSilencioso(ctx: Context, pedido: AuthorizationRequest = this.pedido): String? {
        val r = Identity.getAuthorizationClient(ctx).authorize(pedido).aguardar()
        return if (r.hasResolution()) null else r.accessToken
    }

    /** Pede a autorização mostrando a tela do Google. [pronto] recebe o token, ou a mensagem de erro. */
    @Composable
    fun conectar(pedido: () -> AuthorizationRequest = { this.pedido }, pronto: (Result<String>) -> Unit): (Context) -> Unit {
        val ctx = LocalContext.current
        val lancador = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
            pronto(
                runCatching {
                    Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(res.data).accessToken
                        ?: error("O Google não devolveu acesso.")
                },
            )
        }
        return { contexto ->
            val activity = contexto.achaActivity()
            if (activity == null) pronto(Result.failure(IllegalStateException("Não consegui abrir o login do Google."))) else Identity.getAuthorizationClient(activity).authorize(pedido())
                .addOnSuccessListener { r: AuthorizationResult ->
                    val pi = r.pendingIntent
                    if (r.hasResolution() && pi != null) lancador.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    else r.accessToken?.let { pronto(Result.success(it)) } ?: pronto(Result.failure(IllegalStateException("Sem acesso.")))
                }
                .addOnFailureListener { pronto(Result.failure(it)) }
        }
    }

    /** Depois de trocar o banco em disco, reabrir do zero evita usar a conexão antiga. */
    fun reiniciar(ctx: Context) {
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        exitProcess(0)
    }
}

/** Dentro de Dialog/tema o contexto vem embrulhado (ContextThemeWrapper); desembrulha até a Activity. */
tailrec fun Context.achaActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.achaActivity()
    else -> null
}

suspend fun <T> Task<T>.aguardar(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}
