package com.donklii.hanzitracker

import android.app.Application
import android.content.Context
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.ControladorOverlay
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.comum.EstadoNavegadorDetalhe
import com.donklii.hanzitracker.comum.NavegadorDetalhe
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import com.donklii.hanzitracker.dados.ponte.NucleoPonteJni
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

private const val PASTA_DADOS_NUCLEO = "nucleo_dados"
private const val PASTA_ASSETS_IMAGENS_HANZI = "imagens_hanzi"

class ContainerDependencias(
    private val contextoApp: Context,
    val nucleoPonte: NucleoPonte = NucleoPonteJni(),
    val navegadorDetalhe: NavegadorDetalhe = EstadoNavegadorDetalhe(),
) {
    private val mutexInicio = Mutex()
    private val _estadoNucleo = MutableStateFlow<EstadoCarregamento<Unit>>(EstadoCarregamento.Carregando)
    val estadoNucleo: StateFlow<EstadoCarregamento<Unit>> = _estadoNucleo.asStateFlow()

    @Volatile
    var aoAbrirUrlNavegador: ((String) -> Unit)? = null

    @Volatile
    var controladorAudio: ControladorAudio? = null

    @Volatile
    var controladorOverlay: ControladorOverlay? = null



    // ----- Ciclo de Vida do Núcleo -----
    suspend fun garantirNucleoIniciado() {
        if (_estadoNucleo.value is EstadoCarregamento.Sucesso) return

        mutexInicio.withLock {
            if (_estadoNucleo.value is EstadoCarregamento.Sucesso) return

            _estadoNucleo.value = EstadoCarregamento.Carregando
            try {
                val pastaDados = File(contextoApp.filesDir, PASTA_DADOS_NUCLEO)
                if (!pastaDados.exists()) pastaDados.mkdirs()

                nucleoPonte.iniciar(pastaDados.absolutePath) { url ->
                    aoAbrirUrlNavegador?.invoke(url)
                }

                registrarImagensEmpacotadas()
                _estadoNucleo.value = EstadoCarregamento.Sucesso(Unit)
            } catch (erro: Throwable) {
                val mensagem = erro.message ?: "Falha ao inicializar núcleo nativo"
                _estadoNucleo.value = EstadoCarregamento.Erro(mensagem)
                throw erro
            }
        }
    }


    private suspend fun registrarImagensEmpacotadas() {
        val arquivos = contextoApp.assets.list(PASTA_ASSETS_IMAGENS_HANZI) ?: return
        val palavras = arquivos
            .filter { it.endsWith(".png", ignoreCase = true) }
            .map { it.substringBeforeLast('.') }
            .filter { it.isNotBlank() }

        if (palavras.isEmpty()) return

        nucleoPonte.registrarImagensDisponiveisJson(Json.encodeToString(palavras))
    }
}

class HanziTrackerApp : Application() {

    private val escopoApp = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var container: ContainerDependencias
        private set

    override fun onCreate() {
        super.onCreate()
        container = ContainerDependencias(applicationContext)
        escopoApp.launch {
            runCatching { container.garantirNucleoIniciado() }
        }
    }

    override fun onTerminate() {
        runBlocking(Dispatchers.IO) {
            runCatching { container.nucleoPonte.encerrar() }
        }
        escopoApp.cancel()
        super.onTerminate()
    }

    companion object {
        fun obterContainer(context: Context): ContainerDependencias =
            (context.applicationContext as HanziTrackerApp).container
    }
}
