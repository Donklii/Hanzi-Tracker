package com.donklii.hanzitracker.descobrimento

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.donklii.hanzitracker.comum.CardHanziBase
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.ControladorOverlay
import com.donklii.hanzitracker.comum.EstadoOverlay
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.dados.modelos.LinhaTraduzida
import com.donklii.hanzitracker.tema.coresHanzi
import java.io.File
import kotlin.math.min

@Composable
fun DescobrimentoTela(
    viewModel: DescobrimentoViewModel,
    controladorAudio: ControladorAudio,
    controladorOverlay: ControladorOverlay?,
    aoAbrirDetalhe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contexto = LocalContext.current
    val estado by viewModel.estado.collectAsState()
    val estadoOverlayState = controladorOverlay?.estadoCaptura?.collectAsState()
    val estadoOverlay = estadoOverlayState?.value ?: EstadoOverlay.Inativo

    var uriFotoTemporaria by remember { mutableStateOf<Uri?>(null) }

    val seletorGaleria = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.ProcessarUri(contexto.contentResolver, uri)
        }
    }

    val capturadorCamera = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { sucesso ->
        val uri = uriFotoTemporaria
        if (sucesso && uri != null) {
            viewModel.ProcessarUri(contexto.contentResolver, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.RecarregarVocab()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CabecalhoFontesCaptura(
                estadoOverlay = estadoOverlay,
                processandoOcr = estado.processandoOcr,
                aoAbrirCamera = {
                    val uri = criarUriFotoCache(contexto)
                    uriFotoTemporaria = uri
                    capturadorCamera.launch(uri)
                },
                aoAbrirGaleria = {
                    seletorGaleria.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                aoAlternarOverlay = {
                    if (controladorOverlay == null) return@CabecalhoFontesCaptura
                    if (estadoOverlay is EstadoOverlay.Ativo || estadoOverlay is EstadoOverlay.Escaneando) {
                        controladorOverlay.pararCapturaTela()
                    } else {
                        controladorOverlay.iniciarCapturaTela()
                    }
                },
            )
        }

        if (estado.erro != null) {
            item { BannerStatusDescobrimento(mensagem = estado.erro.orEmpty(), ehErro = true) }
        }

        if (estado.aviso != null) {
            item { BannerStatusDescobrimento(mensagem = estado.aviso.orEmpty(), ehErro = false) }
        }

        if (estadoOverlay is EstadoOverlay.Erro) {
            item { BannerStatusDescobrimento(mensagem = estadoOverlay.mensagem, ehErro = true) }
        }

        if (estado.processandoOcr) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Analisando caracteres chineses com ML Kit...")
                    }
                }
            }
        }

        val bitmap = estado.bitmapPreview
        if (bitmap != null) {
            item {
                PreviaImagemComCaixas(
                    bitmap = bitmap,
                    cards = estado.cards,
                    mapaStatusVocab = estado.mapaStatusVocab,
                )
            }
        }

        if (estado.linhas.isNotEmpty()) {
            item {
                SecaoTraducaoEhResumoIa(
                    linhas = estado.linhas,
                    resumoGemini = estado.resumoGemini,
                    traduzindoLinhas = estado.traduzindoLinhas,
                    resumindoGemini = estado.resumindoGemini,
                    aoTraduzirPadrao = { viewModel.TraduzirLinhas(usarGemini = false) },
                    aoTraduzirGemini = { viewModel.TraduzirLinhas(usarGemini = true) },
                    aoResumirGemini = viewModel::ResumirTelaComGemini,
                )
            }
        }

        if (estado.cards.isNotEmpty()) {
            item {
                Text(
                    text = "Palavras Identificadas (${estado.cards.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            items(estado.cards, key = { "${it.hanzi}_${it.caixa.joinToString()}" }) { card ->
                val statusVocab = estado.mapaStatusVocab[card.hanzi].orEmpty()
                val ehTradicional = card.tipoHanzi.equals("tradicional", ignoreCase = true)

                CardHanziBase(
                    hanzi = card.hanzi,
                    pinyin = card.pinyin,
                    significados = card.significados,
                    tipoHanzi = card.tipoHanzi,
                    statusVocab = statusVocab,
                    nivelHsk = card.nivelHSK,
                    onClick = { aoAbrirDetalhe(card.hanzi) },
                    acoes = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (controladorAudio.ttsDisponivel()) {
                                IconButton(
                                    onClick = { controladorAudio.falar(card.hanzi, ehTradicional) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Ouvir pronúncia",
                                    )
                                }
                            }
                            FilterChip(
                                selected = statusVocab.equals("estudo", ignoreCase = true),
                                onClick = { viewModel.AlternarStatusVocab(card.hanzi, "estudo") },
                                label = { Text("Estudar") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                            FilterChip(
                                selected = statusVocab.equals("aprendido", ignoreCase = true),
                                onClick = { viewModel.AlternarStatusVocab(card.hanzi, "aprendido") },
                                label = { Text("Aprendido") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    },
                )
            }
        } else if (bitmap == null && !estado.processandoOcr) {
            item {
                CartaoInstrucaoInicial()
            }
        }
    }
}



// ----- Cabeçalho de Ações -----
@Composable
private fun CabecalhoFontesCaptura(
    estadoOverlay: EstadoOverlay,
    processandoOcr: Boolean,
    aoAbrirCamera: () -> Unit,
    aoAbrirGaleria: () -> Unit,
    aoAlternarOverlay: () -> Unit,
) {
    val overlayLigado = estadoOverlay is EstadoOverlay.Ativo || estadoOverlay is EstadoOverlay.Escaneando

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Descobrimento OCR",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = aoAbrirCamera,
                enabled = !processandoOcr,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Câmera")
            }

            OutlinedButton(
                onClick = aoAbrirGaleria,
                enabled = !processandoOcr,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Galeria")
            }
        }

        OutlinedButton(
            onClick = aoAlternarOverlay,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = if (overlayLigado) Icons.Filled.StopCircle else Icons.Filled.Layers,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when (estadoOverlay) {
                    is EstadoOverlay.Ativo -> "Parar bolha flutuante de tela"
                    is EstadoOverlay.Escaneando -> "Escaneando tela..."
                    else -> "Ativar captura flutuante sobre outros apps"
                },
            )
        }
    }
}


@Composable
private fun BannerStatusDescobrimento(
    mensagem: String,
    ehErro: Boolean,
) {
    val cores = MaterialTheme.coresHanzi
    val corTexto = if (ehErro) cores.perigo else cores.alerta
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = corTexto.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = mensagem,
            color = corTexto,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}



// ----- Prévia de Imagem com Caixas OCR -----
@Composable
private fun PreviaImagemComCaixas(
    bitmap: Bitmap,
    cards: List<FlashcardCard>,
    mapaStatusVocab: Map<String, String>,
) {
    val cores = MaterialTheme.coresHanzi
    val razao = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
        .coerceIn(0.6f, 2.2f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(razao),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Imagem analisada no OCR",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )

        val corPadrao = MaterialTheme.colorScheme.primary
        Canvas(modifier = Modifier.fillMaxSize()) {
            val escala = min(
                size.width / bitmap.width.coerceAtLeast(1).toFloat(),
                size.height / bitmap.height.coerceAtLeast(1).toFloat(),
            )
            val deslocamentoX = (size.width - bitmap.width * escala) / 2f
            val deslocamentoY = (size.height - bitmap.height * escala) / 2f

            cards.forEach { card ->
                if (card.caixa.size != 4) return@forEach

                val x0 = card.caixa[0].toFloat() * escala + deslocamentoX
                val y0 = card.caixa[1].toFloat() * escala + deslocamentoY
                val largura = ((card.caixa[2] - card.caixa[0]).toFloat() * escala).coerceAtLeast(4f)
                val altura = ((card.caixa[3] - card.caixa[1]).toFloat() * escala).coerceAtLeast(4f)

                val corCaixa = when (mapaStatusVocab[card.hanzi]?.lowercase()) {
                    "estudo" -> cores.estudo
                    "aprendido" -> cores.sucesso
                    else -> corPadrao
                }

                drawRect(
                    color = corCaixa,
                    topLeft = Offset(x0, y0),
                    size = Size(largura, altura),
                    style = Stroke(width = 3f),
                )
            }
        }
    }
}



// ----- Tradução de Linhas e Resumo Gemini -----
@Composable
private fun SecaoTraducaoEhResumoIa(
    linhas: List<LinhaTraduzida>,
    resumoGemini: String,
    traduzindoLinhas: Boolean,
    resumindoGemini: Boolean,
    aoTraduzirPadrao: () -> Unit,
    aoTraduzirGemini: () -> Unit,
    aoResumirGemini: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Linhas Reconhecidas (${linhas.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = aoTraduzirPadrao, enabled = !traduzindoLinhas) {
                    Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (traduzindoLinhas) "Traduzindo..." else "Traduzir")
                }
                OutlinedButton(onClick = aoTraduzirGemini, enabled = !traduzindoLinhas) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Traduzir IA")
                }
                OutlinedButton(onClick = aoResumirGemini, enabled = !resumindoGemini) {
                    Text(if (resumindoGemini) "Resumindo..." else "Resumo IA")
                }
            }

            if (resumoGemini.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Text(
                        text = resumoGemini,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            linhas.forEach { linha ->
                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(text = linha.texto, style = MaterialTheme.typography.bodyLarge)
                    if (linha.traducao.isNotBlank()) {
                        Text(
                            text = linha.traducao,
                            style = MaterialTheme.typography.bodySmall,
                            color = cores.pinyin,
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun CartaoInstrucaoInicial() {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Pronto para reconhecer texto em chinês",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Tire uma foto, escolha uma captura da galeria, compartilhe uma imagem de outro app para o Hanzi Tracker ou ative a bolha flutuante de tela.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


private fun criarUriFotoCache(contexto: Context): Uri {
    val pasta = File(contexto.cacheDir, "capturas_camera").apply { mkdirs() }
    val arquivo = File(pasta, "foto_ocr_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        contexto,
        "${contexto.packageName}.fileprovider",
        arquivo,
    )
}
