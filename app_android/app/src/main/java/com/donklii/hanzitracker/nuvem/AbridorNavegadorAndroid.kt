package com.donklii.hanzitracker.nuvem

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

private val ESQUEMAS_PERMITIDOS = setOf("http", "https")

class AbridorNavegadorAndroid(
    private val contexto: Context,
    private val aoFalhar: ((String) -> Unit)? = null,
) {

    // ----- Abertura de URL -----
    fun AbrirUrl(url: String): Boolean {
        val urlLimpa = url.trim()
        if (urlLimpa.isEmpty()) return false

        val uri = Uri.parse(urlLimpa)
        val esquema = uri.scheme?.lowercase()
        if (esquema !in ESQUEMAS_PERMITIDOS) {
            aoFalhar?.invoke("URL inválida para abertura no navegador")
            return false
        }

        if (tentarCustomTabs(uri)) return true

        return tentarNavegadorPadrao(uri)
    }


    fun CriarCallback(): (String) -> Unit = { url -> AbrirUrl(url) }



    // ----- Estratégias de Navegação -----
    private fun tentarCustomTabs(uri: Uri): Boolean {
        val pacoteCustomTabs = runCatching {
            CustomTabsClient.getPackageName(contexto, null)
        }.getOrNull()
        if (pacoteCustomTabs.isNullOrBlank()) return false

        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.intent.setPackage(pacoteCustomTabs)
        if (contexto !is Activity) {
            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            customTabsIntent.launchUrl(contexto, uri)
            true
        } catch (_erro: ActivityNotFoundException) {
            false
        } catch (_erro: SecurityException) {
            false
        }
    }


    private fun tentarNavegadorPadrao(uri: Uri): Boolean {
        val intentVisualizacao = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (contexto !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return try {
            contexto.startActivity(intentVisualizacao)
            true
        } catch (_erro: ActivityNotFoundException) {
            aoFalhar?.invoke("Nenhum navegador compatível encontrado para abrir o link")
            false
        } catch (erro: SecurityException) {
            aoFalhar?.invoke(erro.message ?: "Permissão negada ao abrir o navegador")
            false
        }
    }
}
