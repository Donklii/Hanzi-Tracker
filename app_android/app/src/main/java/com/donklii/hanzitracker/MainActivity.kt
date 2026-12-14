package com.donklii.hanzitracker

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.donklii.hanzitracker.audio.ControladorAudioAndroid
import com.donklii.hanzitracker.configuracoes.PreferenciasTemaAndroid
import com.donklii.hanzitracker.configuracoes.TemaAplicativo
import com.donklii.hanzitracker.navegacao.NavegacaoPrincipal
import com.donklii.hanzitracker.nuvem.AbridorNavegadorAndroid
import com.donklii.hanzitracker.overlay.ControladorOverlayAndroid
import com.donklii.hanzitracker.tema.HanziTrackerTheme

class MainActivity : ComponentActivity() {

    private lateinit var controladorAudio: ControladorAudioAndroid
    private lateinit var controladorOverlay: ControladorOverlayAndroid

    private var temaAplicativo by mutableStateOf(TemaAplicativo.SISTEMA)
    private var uriCompartilhadaPendente by mutableStateOf<Uri?>(null)

    private val solicitadorMediaProjection = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { resultado ->
        val dados = resultado.data
        if (resultado.resultCode == RESULT_OK && dados != null) {
            controladorOverlay.DefinirPermissaoMediaProjection(
                codigoResultado = resultado.resultCode,
                dados = dados,
                iniciarEmSeguida = true,
            )
        }
    }

    private val solicitadorPermissaoOverlay = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (controladorOverlay.temPermissaoOverlay()) {
            controladorOverlay.iniciarCapturaTela()
        }
    }

    private val solicitadorPermissoesTempoExecucao = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }


    // ----- Ciclo de Vida -----
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = HanziTrackerApp.obterContainer(applicationContext)
        temaAplicativo = PreferenciasTemaAndroid.Obter(applicationContext)

        configurarControladoresPlataforma(container)
        solicitarPermissoesIniciaisSeNecessario()
        extrairUriImagemCompartilhada(intent)?.let { uriCompartilhadaPendente = it }

        val versaoApp = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")

        setContent {
            val usarEscuro = when (temaAplicativo) {
                TemaAplicativo.SISTEMA -> isSystemInDarkTheme()
                TemaAplicativo.CLARO -> false
                TemaAplicativo.ESCURO -> true
            }

            HanziTrackerTheme(temaEscuro = usarEscuro) {
                NavegacaoPrincipal(
                    container = container,
                    controladorAudio = controladorAudio,
                    temaAtual = temaAplicativo,
                    aoAlterarTema = { novoTema ->
                        temaAplicativo = novoTema
                        PreferenciasTemaAndroid.Salvar(applicationContext, novoTema)
                    },
                    uriCompartilhada = uriCompartilhadaPendente,
                    aoConsumirUriCompartilhada = { uriCompartilhadaPendente = null },
                    versaoApp = versaoApp,
                )
            }
        }
    }


    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extrairUriImagemCompartilhada(intent)?.let { uri ->
            uriCompartilhadaPendente = uri
        }
    }


    override fun onDestroy() {
        controladorOverlay.aoSolicitarMediaProjection = null
        controladorOverlay.aoSolicitarPermissaoOverlay = null
        controladorAudio.liberar()
        super.onDestroy()
    }



    // ----- Inicialização de Plataformas e Intents -----
    private fun configurarControladoresPlataforma(container: ContainerDependencias) {
        val abridorNavegador = AbridorNavegadorAndroid(contexto = this)
        container.aoAbrirUrlNavegador = abridorNavegador.CriarCallback()

        controladorAudio = ControladorAudioAndroid(
            contextoApp = applicationContext,
            nucleoPonte = container.nucleoPonte,
        )
        container.controladorAudio = controladorAudio

        val existente = container.controladorOverlay as? ControladorOverlayAndroid
        controladorOverlay = existente ?: ControladorOverlayAndroid(applicationContext).also {
            container.controladorOverlay = it
        }

        controladorOverlay.aoSolicitarMediaProjection = {
            val gerenciador = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            solicitadorMediaProjection.launch(gerenciador.createScreenCaptureIntent())
        }
        controladorOverlay.aoSolicitarPermissaoOverlay = {
            solicitadorPermissaoOverlay.launch(
                ControladorOverlayAndroid.CriarIntentConfiguracaoOverlay(this),
            )
        }
    }


    private fun solicitarPermissoesIniciaisSeNecessario() {
        val pendentes = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendentes.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendentes.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (pendentes.isNotEmpty()) {
            solicitadorPermissoesTempoExecucao.launch(pendentes.toTypedArray())
        }
    }


    private fun extrairUriImagemCompartilhada(intent: Intent?): Uri? {
        if (intent == null || intent.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("image/") != true) return null

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
