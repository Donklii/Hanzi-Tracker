package com.donklii.hanzitracker.overlay

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.donklii.hanzitracker.HanziTrackerApp
import com.donklii.hanzitracker.MainActivity
import com.donklii.hanzitracker.R
import com.donklii.hanzitracker.comum.EstadoOverlay
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.dados.modelos.LinhaTraduzida
import com.donklii.hanzitracker.ocr.MotorOcrMlKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val CANAL_NOTIFICACAO_ID = "hanzi_overlay_captura"
private const val ID_NOTIFICACAO = 1407
private const val ATRASO_OCULTAR_OVERLAY_MS = 140L

class ServicoOverlayCaptura : Service() {

    private val escopoServico = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val motorOcr = MotorOcrMlKit()

    private lateinit var windowManager: WindowManager
    private var mediaProjection: MediaProjection? = null

    private var botaoFlutuante: TextView? = null
    private var painelResultados: View? = null
    private val caixasDestaque = mutableListOf<View>()


    // ----- Ciclo de Vida do Service -----
    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        criarCanalNotificacao()
    }


    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) {
            pararTudo()
            return START_NOT_STICKY
        }

        iniciarNotificacaoPrimeiroPlano()

        val codigo = intent?.getIntExtra(EXTRA_CODIGO_PROJECTION, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val dados = obterIntentParcelable(intent)
        if (codigo != Activity.RESULT_OK || dados == null) {
            CanalEstadoOverlay.Atualizar(EstadoOverlay.Erro("Permissão de captura de tela não concedida"))
            pararTudo()
            return START_NOT_STICKY
        }

        val gerenciador = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val novaProjection = gerenciador.getMediaProjection(codigo, dados)
        if (novaProjection == null) {
            CanalEstadoOverlay.Atualizar(EstadoOverlay.Erro("Não foi possível iniciar captura de tela"))
            pararTudo()
            return START_NOT_STICKY
        }

        mediaProjection?.stop()
        novaProjection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    escopoServico.launch { pararTudo() }
                }
            },
            android.os.Handler(Looper.getMainLooper()),
        )
        mediaProjection = novaProjection

        mostrarBotaoFlutuante()
        CanalEstadoOverlay.Atualizar(EstadoOverlay.Ativo)
        return START_NOT_STICKY
    }


    override fun onDestroy() {
        removerTodasJanelasOverlay()
        mediaProjection?.stop()
        mediaProjection = null
        motorOcr.Fechar()
        escopoServico.cancel()
        CanalEstadoOverlay.Atualizar(EstadoOverlay.Inativo)
        super.onDestroy()
    }


    override fun onBind(intent: Intent?): IBinder? = null



    // ----- Botão Flutuante e Painel Overlay -----
    @SuppressLint("ClickableViewAccessibility")
    private fun mostrarBotaoFlutuante() {
        if (botaoFlutuante != null) return

        val bolha = TextView(this).apply {
            text = "汉"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF4F46E5"))
                setStroke(4, Color.WHITE)
            }
            elevation = 12f
        }

        val tamanhoPx = dpParaPx(54)
        val params = criarLayoutParamsOverlay(
            largura = tamanhoPx,
            altura = tamanhoPx,
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = dpParaPx(180)
        }

        var inicioX = 0
        var inicioY = 0
        var toqueX = 0f
        var toqueY = 0f
        var moveu = false

        bolha.setOnTouchListener { _, evento ->
            when (evento.action) {
                MotionEvent.ACTION_DOWN -> {
                    inicioX = params.x
                    inicioY = params.y
                    toqueX = evento.rawX
                    toqueY = evento.rawY
                    moveu = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (evento.rawX - toqueX).toInt()
                    val dy = (evento.rawY - toqueY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moveu = true
                    params.x = inicioX + dx
                    params.y = inicioY + dy
                    windowManager.updateViewLayout(bolha, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moveu) {
                        executarCapturaEhOcr()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(bolha, params)
        botaoFlutuante = bolha
    }


    private fun executarCapturaEhOcr() {
        val projection = mediaProjection ?: return

        escopoServico.launch {
            CanalEstadoOverlay.Atualizar(EstadoOverlay.Escaneando)
            limparCaixasDestaque()
            removerPainelResultados()
            botaoFlutuante?.visibility = View.INVISIBLE
            delay(ATRASO_OCULTAR_OVERLAY_MS)

            runCatching {
                val bitmap = withContext(Dispatchers.Default) {
                    capturarFrameUnico(projection)
                }
                val resultadosOcr = motorOcr.ReconhecerBitmap(bitmap)
                bitmap.recycle()

                val container = HanziTrackerApp.obterContainer(applicationContext)
                container.garantirNucleoIniciado()

                val processado = container.nucleoPonte.processarOcr(resultadosOcr)
                val config = container.nucleoPonte.obterConfig()
                val linhasTraduzidas = if (config.traducaoAtiva && processado.linhas.isNotEmpty()) {
                    runCatching { container.nucleoPonte.traduzirLinhas(processado.linhas) }
                        .getOrDefault(processado.linhas)
                } else {
                    processado.linhas
                }
                val vocabs = container.nucleoPonte.obterVocab().associate { it.hanzi to it.status }

                Triple(processado.cards, linhasTraduzidas, vocabs) to config.destacarEstudoTela
            }.onSuccess { (dados, destacarEstudo) ->
                val (cards, linhas, mapaVocab) = dados
                botaoFlutuante?.visibility = View.VISIBLE
                if (destacarEstudo) {
                    exibirCaixasEstudo(cards, mapaVocab)
                }
                exibirPainelResultados(cards, linhas, mapaVocab)
                CanalEstadoOverlay.Atualizar(EstadoOverlay.Ativo)
            }.onFailure { erro ->
                botaoFlutuante?.visibility = View.VISIBLE
                CanalEstadoOverlay.Atualizar(
                    EstadoOverlay.Erro(erro.message ?: "Falha na captura OCR da tela"),
                )
            }
        }
    }



    // ----- Captura de Tela 1-Frame -----
    private fun capturarFrameUnico(projection: MediaProjection): Bitmap {
        val metricas = obterMetricasTela()
        val largura = metricas.widthPixels.coerceAtLeast(1)
        val altura = metricas.heightPixels.coerceAtLeast(1)
        val densidade = metricas.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM)

        val reader = ImageReader.newInstance(largura, altura, PixelFormat.RGBA_8888, 2)
        var virtualDisplay: VirtualDisplay? = null

        try {
            virtualDisplay = projection.createVirtualDisplay(
                "HanziTrackerCaptura",
                largura,
                altura,
                densidade,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                null,
            )

            var imagemCapturada = reader.acquireLatestImage()
            var tentativas = 0
            while (imagemCapturada == null && tentativas < 20) {
                Thread.sleep(25L)
                imagemCapturada = reader.acquireLatestImage()
                tentativas++
            }

            val imagem = imagemCapturada
                ?: throw IllegalStateException("Não foi possível obter frame da tela.")

            imagem.use { frame ->
                val plano = frame.planes[0]
                val buffer = plano.buffer
                val pixelStride = plano.pixelStride
                val rowStride = plano.rowStride
                val rowPadding = rowStride - pixelStride * largura

                val bitmapComPadding = Bitmap.createBitmap(
                    largura + rowPadding / pixelStride,
                    altura,
                    Bitmap.Config.ARGB_8888,
                )
                bitmapComPadding.copyPixelsFromBuffer(buffer)

                return if (rowPadding == 0) {
                    bitmapComPadding
                } else {
                    val recortado = Bitmap.createBitmap(bitmapComPadding, 0, 0, largura, altura)
                    bitmapComPadding.recycle()
                    recortado
                }
            }
        } finally {
            virtualDisplay?.release()
            reader.close()
        }
    }


    private fun obterMetricasTela(): DisplayMetrics {
        val metricas = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metricas)
        return metricas
    }



    // ----- Destaques e Painel Flutuante de Resultados -----
    private fun exibirCaixasEstudo(
        cards: List<FlashcardCard>,
        mapaVocab: Map<String, String>,
    ) {
        val apenasEstudo = cards.filter { card ->
            mapaVocab[card.hanzi].equals("estudo", ignoreCase = true) && card.caixa.size == 4
        }

        apenasEstudo.take(20).forEach { card ->
            val x0 = card.caixa[0].toInt()
            val y0 = card.caixa[1].toInt()
            val x1 = card.caixa[2].toInt()
            val y1 = card.caixa[3].toInt()
            val largura = (x1 - x0).coerceAtLeast(12)
            val altura = (y1 - y0).coerceAtLeast(12)

            val destaque = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(4, Color.parseColor("#FF2196F3"))
                    cornerRadius = 8f
                }
            }

            val params = criarLayoutParamsOverlay(
                largura = largura,
                altura = altura,
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = x0
                y = y0
            }

            windowManager.addView(destaque, params)
            caixasDestaque.add(destaque)
        }
    }


    private fun exibirPainelResultados(
        cards: List<FlashcardCard>,
        linhas: List<LinhaTraduzida>,
        mapaVocab: Map<String, String>,
    ) {
        val container = HanziTrackerApp.obterContainer(applicationContext)
        val layoutRaiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpParaPx(14), dpParaPx(12), dpParaPx(14), dpParaPx(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE171717"))
                cornerRadius = dpParaPx(16).toFloat()
                setStroke(2, Color.parseColor("#FF404040"))
            }
        }

        val cabecalho = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titulo = TextView(this).apply {
            text = "OCR na Tela (${cards.size} palavras)"
            textSize = 15f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val botaoFechar = Button(this).apply {
            text = "Fechar"
            setOnClickListener {
                limparCaixasDestaque()
                removerPainelResultados()
            }
        }
        cabecalho.addView(titulo)
        cabecalho.addView(botaoFechar)
        layoutRaiz.addView(cabecalho)

        val rolagem = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpParaPx(240),
            )
        }
        val lista = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        if (linhas.isNotEmpty()) {
            linhas.filter { it.traducao.isNotBlank() }.take(4).forEach { linha ->
                val tvLinha = TextView(this).apply {
                    text = "${linha.texto}\n→ ${linha.traducao}"
                    setTextColor(Color.parseColor("#FFD4D4D8"))
                    textSize = 12f
                    setPadding(0, dpParaPx(4), 0, dpParaPx(6))
                }
                lista.addView(tvLinha)
            }
        }

        cards.take(15).forEach { card ->
            val status = mapaVocab[card.hanzi].orEmpty()
            val significado = card.significados.firstOrNull().orEmpty()
            val itemView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dpParaPx(6), 0, dpParaPx(6))
            }
            val textoCard = TextView(this).apply {
                text = "${card.hanzi} [${card.pinyin}] - $significado"
                setTextColor(if (status == "estudo") Color.parseColor("#FF60A5FA") else Color.WHITE)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    container.controladorAudio?.falar(
                        texto = card.hanzi,
                        tradicional = card.tipoHanzi.equals("tradicional", ignoreCase = true),
                    )
                }
            }
            val botaoEstudar = Button(this).apply {
                text = if (status == "estudo") "Em estudo" else "Estudar"
                setOnClickListener {
                    escopoServico.launch {
                        runCatching { container.nucleoPonte.adicionarVocab(card.hanzi, "estudo") }
                        text = "Em estudo"
                    }
                }
            }
            itemView.addView(textoCard)
            itemView.addView(botaoEstudar)
            lista.addView(itemView)
        }

        if (cards.isEmpty() && linhas.isEmpty()) {
            lista.addView(
                TextView(this).apply {
                    text = "Nenhum caractere chinês detectado nesta captura."
                    setTextColor(Color.LTGRAY)
                    textSize = 13f
                },
            )
        }

        rolagem.addView(lista)
        layoutRaiz.addView(rolagem)

        val params = criarLayoutParamsOverlay(
            largura = WindowManager.LayoutParams.MATCH_PARENT,
            altura = WindowManager.LayoutParams.WRAP_CONTENT,
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dpParaPx(24)
        }

        windowManager.addView(layoutRaiz, params)
        painelResultados = layoutRaiz
    }



    // ----- Utilitários de Notificação e Limpeza -----
    private fun criarCanalNotificacao() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val canal = NotificationChannel(
            CANAL_NOTIFICACAO_ID,
            "Captura flutuante de OCR",
            NotificationManager.IMPORTANCE_LOW,
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(canal)
    }


    private fun iniciarNotificacaoPrimeiroPlano() {
        val abrirAppIntent = Intent(this, MainActivity::class.java)
        val pendente = PendingIntent.getActivity(
            this,
            0,
            abrirAppIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notificacao: Notification = NotificationCompat.Builder(this, CANAL_NOTIFICACAO_ID)
            .setContentTitle("Hanzi Tracker — Captura de Tela")
            .setContentText("Toque na bolha flutuante para reconhecer caracteres na tela")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendente)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ID_NOTIFICACAO,
                notificacao,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(ID_NOTIFICACAO, notificacao)
        }
    }


    private fun criarLayoutParamsOverlay(
        largura: Int,
        altura: Int,
        flags: Int,
    ): WindowManager.LayoutParams {
        val tipoJanela = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            largura,
            altura,
            tipoJanela,
            flags,
            PixelFormat.TRANSLUCENT,
        )
    }


    private fun obterIntentParcelable(intent: Intent?): Intent? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DADOS_PROJECTION, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_DADOS_PROJECTION)
        }
    }


    private fun removerPainelResultados() {
        painelResultados?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        painelResultados = null
    }


    private fun limparCaixasDestaque() {
        caixasDestaque.forEach { view ->
            runCatching { windowManager.removeView(view) }
        }
        caixasDestaque.clear()
    }


    private fun removerTodasJanelasOverlay() {
        limparCaixasDestaque()
        removerPainelResultados()
        botaoFlutuante?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        botaoFlutuante = null
    }


    private fun pararTudo() {
        removerTodasJanelasOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }


    private fun dpParaPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()


    companion object {
        const val ACAO_INICIAR = "com.donklii.hanzitracker.overlay.INICIAR"
        const val ACAO_PARAR = "com.donklii.hanzitracker.overlay.PARAR"
        const val EXTRA_CODIGO_PROJECTION = "extra_codigo_projection"
        const val EXTRA_DADOS_PROJECTION = "extra_dados_projection"
    }
}
