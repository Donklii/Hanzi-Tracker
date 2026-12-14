package com.donklii.hanzitracker.revisao

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.donklii.hanzitracker.dados.modelos.ComponenteHanzi
import com.donklii.hanzitracker.tema.coresHanzi

private const val MAX_ERROS_ANTES_DICA = 3

// ----- Canvas de Desenho de Traços -----
@Composable
fun CanvasDesenhoHanzi(
    hanzi: String,
    jsonTracado: String?,
    carregando: Boolean,
    erroCarga: String?,
    modoMemoria: Boolean,
    modoGuiado: Boolean,
    tracosAlvo: List<Int> = emptyList(),
    aoConcluir: (acertou: Boolean, totalErros: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi

    if (carregando) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (!erroCarga.isNullOrBlank() || jsonTracado.isNullOrBlank()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = erroCarga ?: "Traçado indisponível para '$hanzi'.",
                color = cores.perigo,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    val dados = remember(jsonTracado) {
        runCatching { AnalisarDadosEscritaHanzi(jsonTracado) }.getOrNull()
    }
    if (dados == null || dados.strokes.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text("Traçado inválido para '$hanzi'.", color = cores.perigo)
        }
        return
    }

    val indicesCobrados = remember(dados, tracosAlvo) {
        if (tracosAlvo.isNotEmpty()) {
            tracosAlvo.filter { it in dados.strokes.indices }.sorted()
        } else {
            dados.strokes.indices.toList()
        }
    }

    var faseMemorizacao by remember(hanzi, jsonTracado, modoMemoria) {
        mutableStateOf(modoMemoria)
    }
    var indiceAtualLista by remember(hanzi, jsonTracado) { mutableIntStateOf(0) }
    var totalErros by remember(hanzi, jsonTracado) { mutableIntStateOf(0) }
    var mostrarDica by remember(hanzi, jsonTracado) { mutableStateOf(modoGuiado) }
    var mensagemFeedback by remember(hanzi, jsonTracado) { mutableStateOf<String?>(null) }
    var concluido by remember(hanzi, jsonTracado) { mutableStateOf(false) }

    val tracoUsuarioAtual = remember { mutableStateListOf<Ponto2D>() }
    val pathsSvg = remember(dados) {
        dados.strokes.map { svg -> PathParser().parsePathString(svg).toPath() }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(cores.cartao)
                .border(1.dp, cores.borda, RoundedCornerShape(16.dp)),
        ) {
            val corPrimaria = MaterialTheme.colorScheme.primary
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(hanzi, faseMemorizacao, concluido, indiceAtualLista) {
                        if (faseMemorizacao || concluido || indiceAtualLista !in indicesCobrados.indices) {
                            return@pointerInput
                        }

                        detectDragGestures(
                            onDragStart = { offset ->
                                tracoUsuarioAtual.clear()
                                tracoUsuarioAtual += Ponto2D(
                                    x = (offset.x / size.width).coerceIn(0f, 1f),
                                    y = (offset.y / size.height).coerceIn(0f, 1f),
                                )
                                mensagemFeedback = null
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                tracoUsuarioAtual += Ponto2D(
                                    x = (change.position.x / size.width).coerceIn(0f, 1f),
                                    y = (change.position.y / size.height).coerceIn(0f, 1f),
                                )
                            },
                            onDragEnd = {
                                val idxTraco = indicesCobrados.getOrNull(indiceAtualLista) ?: return@detectDragGestures
                                val mediana = dados.medians.getOrNull(idxTraco).orEmpty()
                                val pontosMediana = ConverterMedianaParaPontosNormalizados(mediana)
                                val avaliacao = AvaliarTracoDesenhado(tracoUsuarioAtual.toList(), pontosMediana)
                                tracoUsuarioAtual.clear()

                                if (avaliacao.aceito) {
                                    indiceAtualLista++
                                    mensagemFeedback = null
                                    if (!modoGuiado) mostrarDica = false

                                    if (indiceAtualLista >= indicesCobrados.size) {
                                        concluido = true
                                        aoConcluir(totalErros <= 2, totalErros)
                                    }
                                } else {
                                    totalErros++
                                    mensagemFeedback = avaliacao.motivo
                                    if (totalErros >= MAX_ERROS_ANTES_DICA) {
                                        mostrarDica = true
                                    }
                                }
                            },
                            onDragCancel = {
                                tracoUsuarioAtual.clear()
                            },
                        )
                    },
            ) {
                desenharGradeGuia(cor = cores.borda.copy(alpha = 0.45f))

                val escala = size.width / TAMANHO_QUADRO_HANZI
                val matriz = Matrix().apply {
                    scale(escala, -escala)
                    translate(0f, -TOPO_COORDENADA_HANZI)
                }

                val conjuntoCobrados = indicesCobrados.toSet()
                val jaDesenhados = indicesCobrados.take(indiceAtualLista).toSet()
                val idxAlvoAtual = indicesCobrados.getOrNull(indiceAtualLista)

                pathsSvg.forEachIndexed { idx, pathOriginal ->
                    val pathTransformado = Path().apply {
                        addPath(pathOriginal)
                        transform(matriz)
                    }

                    when {
                        idx !in conjuntoCobrados -> {
                            drawPath(pathTransformado, color = cores.borda.copy(alpha = 0.85f))
                        }
                        faseMemorizacao -> {
                            drawPath(pathTransformado, color = Color(0xFFE0E0E0))
                        }
                        idx in jaDesenhados -> {
                            drawPath(pathTransformado, color = cores.sucesso)
                        }
                        modoGuiado -> {
                            drawPath(pathTransformado, color = cores.borda.copy(alpha = 0.55f))
                        }
                    }
                }

                if (!faseMemorizacao && mostrarDica && idxAlvoAtual != null && idxAlvoAtual in dados.medians.indices) {
                    val medianaDica = ConverterMedianaParaPontosNormalizados(dados.medians[idxAlvoAtual])
                    if (medianaDica.size >= 2) {
                        val caminhoDica = Path().apply {
                            moveTo(medianaDica.first().x * size.width, medianaDica.first().y * size.height)
                            medianaDica.drop(1).forEach { p ->
                                lineTo(p.x * size.width, p.y * size.height)
                            }
                        }
                        drawPath(
                            path = caminhoDica,
                            color = cores.alerta.copy(alpha = 0.8f),
                            style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawCircle(
                            color = cores.alerta,
                            radius = 12f,
                            center = Offset(medianaDica.first().x * size.width, medianaDica.first().y * size.height),
                        )
                    }
                }

                if (tracoUsuarioAtual.size >= 2) {
                    val caminhoUsuario = Path().apply {
                        moveTo(tracoUsuarioAtual.first().x * size.width, tracoUsuarioAtual.first().y * size.height)
                        tracoUsuarioAtual.drop(1).forEach { p ->
                            lineTo(p.x * size.width, p.y * size.height)
                        }
                    }
                    drawPath(
                        path = caminhoUsuario,
                        color = corPrimaria,
                        style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (faseMemorizacao) {
            Text(
                text = "Observe o caractere e toque em Prosseguir para desenhar de memória.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { faseMemorizacao = false }) {
                Text("Prosseguir")
            }
            return@Column
        }

        Text(
            text = "Traço ${indiceAtualLista.coerceAtMost(indicesCobrados.size)} / ${indicesCobrados.size}  •  Erros: $totalErros",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!mensagemFeedback.isNullOrBlank()) {
            Text(
                text = mensagemFeedback!!,
                style = MaterialTheme.typography.bodyMedium,
                color = cores.perigo,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { mostrarDica = true },
                enabled = !concluido && !mostrarDica,
            ) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Dica")
            }

            OutlinedButton(
                onClick = {
                    indiceAtualLista = 0
                    totalErros = 0
                    concluido = false
                    mensagemFeedback = null
                    tracoUsuarioAtual.clear()
                    mostrarDica = modoGuiado
                    if (modoMemoria) faseMemorizacao = true
                },
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reiniciar")
            }

            if (modoMemoria) {
                OutlinedButton(onClick = { faseMemorizacao = true }) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Espiar")
                }
            }
        }
    }
}



// ----- Montagem de Componentes do Hanzi -----
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanvasMontagemHanzi(
    hanzi: String,
    jsonTracado: String?,
    componentes: List<ComponenteHanzi>,
    distratores: List<String>,
    aoConcluir: (acertou: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi
    val dados = remember(jsonTracado) {
        jsonTracado?.let { runCatching { AnalisarDadosEscritaHanzi(it) }.getOrNull() }
    }

    if (dados == null || componentes.isEmpty()) {
        Text(
            text = "Montagem indisponível para '$hanzi'.",
            color = cores.perigo,
        )
        return
    }

    var slotSelecionado by remember(hanzi) { mutableIntStateOf(0) }
    val slotsPreenchidos = remember(hanzi, componentes) { mutableStateListOf<Int>() }
    var erros by remember(hanzi) { mutableIntStateOf(0) }
    var feedbackErro by remember(hanzi) { mutableStateOf<String?>(null) }

    val caixas = remember(dados, componentes) {
        componentes.map { comp ->
            CalcularCaixaNormalizadaDeTracos(dados, comp.tracos)
                ?: CaixaNormalizada(0.1f, 0.1f, 0.9f, 0.9f)
        }
    }

    val opcoesEmbaralhadas = remember(hanzi, componentes, distratores) {
        (componentes.map { it.caractere } + distratores).shuffled()
    }

    val pathsSvg = remember(dados) {
        dados.strokes.map { PathParser().parsePathString(it).toPath() }
    }

    LaunchedEffect(slotsPreenchidos.size) {
        if (slotsPreenchidos.size == componentes.size && componentes.isNotEmpty()) {
            aoConcluir(erros <= 1)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Toque em uma moldura e selecione o componente correspondente:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(cores.cartao)
                .border(1.dp, cores.borda, RoundedCornerShape(16.dp)),
        ) {
            val larguraCaixa = this.maxWidth
            val alturaCaixa = this.maxHeight
            val corPrimaria = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize()) {
                desenharGradeGuia(cor = cores.borda.copy(alpha = 0.45f))

                val escala = size.width / TAMANHO_QUADRO_HANZI
                val matriz = Matrix().apply {
                    scale(escala, -escala)
                    translate(0f, -TOPO_COORDENADA_HANZI)
                }

                componentes.forEachIndexed { idxSlot, comp ->
                    val preenchido = idxSlot in slotsPreenchidos
                    val caixa = caixas[idxSlot]

                    if (preenchido) {
                        comp.tracos.forEach { idxTraco ->
                            if (idxTraco in pathsSvg.indices) {
                                val p = Path().apply {
                                    addPath(pathsSvg[idxTraco])
                                    transform(matriz)
                                }
                                drawPath(p, color = cores.sucesso)
                            }
                        }
                    } else {
                        val selecionado = idxSlot == slotSelecionado
                        drawRect(
                            color = if (selecionado) corPrimaria else cores.borda,
                            topLeft = Offset(caixa.esq * size.width, caixa.topo * size.height),
                            size = Size(caixa.largura * size.width, caixa.altura * size.height),
                            style = Stroke(width = if (selecionado) 5f else 2.5f),
                        )
                    }
                }
            }

            // Áreas tocáveis sobre as molduras (escolhe menor área se aninhadas)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(caixas, slotsPreenchidos.size) {
                        detectDragGestures { _, _ -> }
                    },
            ) {
                caixas.forEachIndexed { idxSlot, caixa ->
                    if (idxSlot !in slotsPreenchidos) {
                        Box(
                            modifier = Modifier
                                .padding(
                                    start = larguraCaixa * caixa.esq,
                                    top = alturaCaixa * caixa.topo,
                                )
                                .size(
                                    width = larguraCaixa * caixa.largura,
                                    height = alturaCaixa * caixa.altura,
                                )
                                .clickable { slotSelecionado = idxSlot },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!feedbackErro.isNullOrBlank()) {
            Text(
                text = feedbackErro!!,
                style = MaterialTheme.typography.bodyMedium,
                color = cores.perigo,
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            opcoesEmbaralhadas.forEach { peca ->
                Surface(
                    modifier = Modifier.clickable {
                        val alvo = componentes.getOrNull(slotSelecionado) ?: return@clickable
                        if (peca == alvo.caractere) {
                            if (slotSelecionado !in slotsPreenchidos) {
                                slotsPreenchidos += slotSelecionado
                            }
                            feedbackErro = null
                            val proximo = componentes.indices.firstOrNull { it !in slotsPreenchidos }
                            if (proximo != null) slotSelecionado = proximo
                        } else {
                            erros++
                            feedbackErro = "Componente '$peca' não pertence à moldura selecionada."
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cores.borda),
                ) {
                    Text(
                        text = peca,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}



// ----- Desenho Auxiliar -----
private fun androidx.compose.ui.graphics.drawscope.DrawScope.desenharGradeGuia(cor: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
    drawLine(
        color = cor,
        start = Offset(size.width / 2f, 0f),
        end = Offset(size.width / 2f, size.height),
        strokeWidth = 2f,
        pathEffect = dash,
    )
    drawLine(
        color = cor,
        start = Offset(0f, size.height / 2f),
        end = Offset(size.width, size.height / 2f),
        strokeWidth = 2f,
        pathEffect = dash,
    )
}
