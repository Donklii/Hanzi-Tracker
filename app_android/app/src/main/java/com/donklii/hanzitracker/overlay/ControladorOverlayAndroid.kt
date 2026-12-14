package com.donklii.hanzitracker.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.donklii.hanzitracker.comum.ControladorOverlay
import com.donklii.hanzitracker.comum.EstadoOverlay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object CanalEstadoOverlay {
    private val _estado = MutableStateFlow<EstadoOverlay>(EstadoOverlay.Inativo)
    val estado: StateFlow<EstadoOverlay> = _estado.asStateFlow()

    fun Atualizar(novoEstado: EstadoOverlay) {
        _estado.value = novoEstado
    }
}

class ControladorOverlayAndroid(
    private val contextoApp: Context,
) : ControladorOverlay {

    override val estadoCaptura: StateFlow<EstadoOverlay> = CanalEstadoOverlay.estado

    private var codigoMediaProjection: Int? = null
    private var dadosMediaProjection: Intent? = null

    var aoSolicitarMediaProjection: (() -> Unit)? = null
    var aoSolicitarPermissaoOverlay: (() -> Unit)? = null


    // ----- Permissões -----
    override fun temPermissaoOverlay(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return Settings.canDrawOverlays(contextoApp)
    }


    fun TemPermissaoMediaProjection(): Boolean =
        codigoMediaProjection != null && dadosMediaProjection != null


    fun DefinirPermissaoMediaProjection(
        codigoResultado: Int,
        dados: Intent,
        iniciarEmSeguida: Boolean = true,
    ) {
        codigoMediaProjection = codigoResultado
        dadosMediaProjection = dados
        if (iniciarEmSeguida) {
            iniciarCapturaTela()
        }
    }



    // ----- Controle do Serviço de Captura -----
    override fun iniciarCapturaTela() {
        if (!temPermissaoOverlay()) {
            CanalEstadoOverlay.Atualizar(
                EstadoOverlay.Erro("Permissão para sobrepor outros aplicativos necessária."),
            )
            aoSolicitarPermissaoOverlay?.invoke()
            return
        }

        val codigo = codigoMediaProjection
        val dados = dadosMediaProjection
        if (codigo == null || dados == null) {
            aoSolicitarMediaProjection?.invoke()
            return
        }

        val intent = Intent(contextoApp, ServicoOverlayCaptura::class.java).apply {
            action = ServicoOverlayCaptura.ACAO_INICIAR
            putExtra(ServicoOverlayCaptura.EXTRA_CODIGO_PROJECTION, codigo)
            putExtra(ServicoOverlayCaptura.EXTRA_DADOS_PROJECTION, dados)
        }
        ContextCompat.startForegroundService(contextoApp, intent)
    }


    override fun pararCapturaTela() {
        val intent = Intent(contextoApp, ServicoOverlayCaptura::class.java).apply {
            action = ServicoOverlayCaptura.ACAO_PARAR
        }
        contextoApp.startService(intent)
        CanalEstadoOverlay.Atualizar(EstadoOverlay.Inativo)
    }


    companion object {
        fun CriarIntentConfiguracaoOverlay(contexto: Context): Intent =
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${contexto.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
