package com.donklii.hanzitracker.dicionario

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.donklii.hanzitracker.comum.BadgeTipoHanzi
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.NavegadorDetalhe
import com.donklii.hanzitracker.dados.modelos.DecomposicaoHanzi
import com.donklii.hanzitracker.dados.modelos.EntradaDicionario
import com.donklii.hanzitracker.revisao.ConverterMedianaParaPontosNormalizados
import com.donklii.hanzitracker.revisao.DadosEscritaHanzi
import com.donklii.hanzitracker.tema.coresHanzi
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalDetalheHanzi(
    navegadorDetalhe: NavegadorDetalhe,
    viewModel: DetalheHanziViewModel,
    controladorAudio: ControladorAudio,
) {
    val hanziSelecionado by navegadorDetalhe.hanziSelecionado.collectAsState()
    val estado by viewModel.estado.collectAsState()
    val alvo = hanziSelecionado ?: return

    LaunchedEffect(alvo) {
        viewModel.CarregarHanzi(alvo)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { navegadorDetalhe.fecharDetalhe() },
        sheetState = sheetState,
    ) {
        ConteudoModalDetalhe(
            estado = estado,
            controladorAudio = controladorAudio,
            aoFechar = { navegadorDetalhe.fecharDetalhe() },
            aoAlternarTradicional = viewModel::AlternarTradicional,
            aoSelecionarCaractere = viewModel::SelecionarCaractere,
            aoDefinirStatusVocab = viewModel::DefinirStatusVocab,
            aoAbrirOutroHanzi = { outro -> navegadorDetalhe.abrirDetalhe(outro) },
        )
    }
}



// ----- Conteúdo do Modal -----
@Composable
private fun ConteudoModalDetalhe(
    estado: EstadoDetalheHanzi,
    controladorAudio: ControladorAudio,
    aoFechar: () -> Unit,
    aoAlternarTradicional: () -> Unit,
    aoSelecionarCaractere: (String) -> Unit,
    aoDefinirStatusVocab: (String) -> Unit,
    aoAbrirOutroHanzi: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        CabecalhoDetalhe(
            estado = estado,
            controladorAudio = controladorAudio,
            aoAlternarTradicional = aoAlternarTradicional,
            aoFechar = aoFechar,
        )

        Spacer(modifier = Modifier.height(10.dp))

        BarraStatusVocabDetalhe(
            statusAtual = estado.statusVocab,
            aoDefinirStatus = aoDefinirStatusVocab,
        )

        if (estado.erro != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = estado.erro,
                color = MaterialTheme.coresHanzi.perigo,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (estado.carregando) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return
        }

        Spacer(modifier = Modifier.height(14.dp))
        SecaoDefinicoesDetalhe(entradas = estado.entradas)

        if (estado.caracteresIndividuais.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(14.dp))
            SecaoDecomposicaoECompostos(
                caracteres = estado.caracteresIndividuais,
                caractereSelecionado = estado.caractereInspecionado,
                decomposicao = estado.decomposicaoAtual,
                compostos = estado.compostosDoCaractere,
                dadosEscrita = estado.dadosEscrita,
                aoSelecionarCaractere = aoSelecionarCaractere,
                aoAbrirOutroHanzi = aoAbrirOutroHanzi,
            )
        }

        if (estado.estatisticas.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(14.dp))
            SecaoEstatisticasDetalhe(estatisticas = estado.estatisticas)
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}


@Composable
private fun CabecalhoDetalhe(
    estado: EstadoDetalheHanzi,
    controladorAudio: ControladorAudio,
    aoAlternarTradicional: () -> Unit,
    aoFechar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val tipoExibido = estado.expansao?.tipoHanzi.orEmpty()
    val nivelHsk = estado.expansao?.nivelHSK ?: 0
    val ranking = estado.expansao?.posicaoRanking ?: 0

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = estado.hanziExibido.ifBlank { estado.hanziOriginal },
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (tipoExibido.isNotBlank()) {
                    BadgeTipoHanzi(tipoHanzi = tipoExibido)
                }
                if (nivelHsk > 0) {
                    Text(
                        text = "HSK $nivelHsk",
                        style = MaterialTheme.typography.labelMedium,
                        color = cores.pinyin,
                    )
                }
                if (ranking > 0) {
                    Text(
                        text = "#$ranking",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (controladorAudio.ttsDisponivel()) {
                IconButton(
                    onClick = {
                        controladorAudio.falar(
                            texto = estado.hanziExibido.ifBlank { estado.hanziOriginal },
                            tradicional = estado.exibindoTradicional,
                        )
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Ouvir pronúncia")
                }
            }

            OutlinedButton(onClick = aoAlternarTradicional) {
                Icon(
                    Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (estado.exibindoTradicional) " Simp." else " Trad.",
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            IconButton(onClick = aoFechar) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar detalhes")
            }
        }
    }
}


@Composable
private fun BarraStatusVocabDetalhe(
    statusAtual: String,
    aoDefinirStatus: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(
            selected = statusAtual.equals("estudo", ignoreCase = true),
            onClick = { aoDefinirStatus("estudo") },
            label = { Text("Em estudo") },
            leadingIcon = {
                Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            },
        )
        FilterChip(
            selected = statusAtual.equals("aprendido", ignoreCase = true),
            onClick = { aoDefinirStatus("aprendido") },
            label = { Text("Aprendido") },
            leadingIcon = {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            },
        )
    }
}



// ----- Definições CC-CEDICT -----
@Composable
private fun SecaoDefinicoesDetalhe(entradas: List<EntradaDicionario>) {
    val cores = MaterialTheme.coresHanzi
    Text(
        text = "Leituras e Significados",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (entradas.isEmpty()) {
        Text(
            text = "Nenhuma entrada exata encontrada no dicionário para esta forma.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entradas.forEach { entrada ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = cores.cartao,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entrada.pinyin,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cores.pinyin,
                        )
                        if (entrada.tradicional.isNotBlank() && entrada.tradicional != entrada.simplificado) {
                            Text(
                                text = "${entrada.simplificado} / ${entrada.tradicional}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (entrada.significados.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = entrada.significados.joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}



// ----- Decomposição, Compostos e Prévia de Traços -----
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecaoDecomposicaoECompostos(
    caracteres: List<String>,
    caractereSelecionado: String,
    decomposicao: DecomposicaoHanzi?,
    compostos: List<String>,
    dadosEscrita: DadosEscritaHanzi?,
    aoSelecionarCaractere: (String) -> Unit,
    aoAbrirOutroHanzi: (String) -> Unit,
) {
    Text(
        text = "Estrutura e Decomposição",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        caracteres.forEach { caractere ->
            FilterChip(
                selected = caractere == caractereSelecionado,
                onClick = { aoSelecionarCaractere(caractere) },
                label = {
                    Text(
                        text = caractere,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
            )
        }
    }

    if (dadosEscrita != null && dadosEscrita.medians.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        PreviaOrdemTracos(
            caractere = caractereSelecionado,
            dadosEscrita = dadosEscrita,
        )
    }

    if (decomposicao != null) {
        Spacer(modifier = Modifier.height(12.dp))
        CartaoDecomposicao(
            decomposicao = decomposicao,
            aoSelecionarComponente = aoAbrirOutroHanzi,
        )
    }

    if (compostos.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Caracteres que usam $caractereSelecionado",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            compostos.take(18).forEach { composto ->
                SuggestionChip(
                    onClick = { aoAbrirOutroHanzi(composto) },
                    label = { Text(composto, style = MaterialTheme.typography.titleSmall) },
                )
            }
        }
    }
}


@Composable
private fun PreviaOrdemTracos(
    caractere: String,
    dadosEscrita: DadosEscritaHanzi,
) {
    val cores = MaterialTheme.coresHanzi
    var tracosVisiveis by remember(caractere) { mutableIntStateOf(dadosEscrita.medians.size) }

    LaunchedEffect(caractere, dadosEscrita.medians.size) {
        tracosVisiveis = 0
        for (i in 1..dadosEscrita.medians.size) {
            delay(380L)
            tracosVisiveis = i
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .background(cores.cartao, RoundedCornerShape(12.dp))
                .border(1.dp, cores.borda, RoundedCornerShape(12.dp)),
        ) {
            val corGuia = cores.borda
            val corTraco = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.matchParentSize()) {
                drawLine(
                    color = corGuia,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 1.5f,
                )
                drawLine(
                    color = corGuia,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5f,
                )

                dadosEscrita.medians.take(tracosVisiveis).forEach { mediana ->
                    val pontos = ConverterMedianaParaPontosNormalizados(mediana)
                    if (pontos.size < 2) return@forEach

                    val caminho = Path().apply {
                        moveTo(pontos.first().x * size.width, pontos.first().y * size.height)
                        pontos.drop(1).forEach { ponto ->
                            lineTo(ponto.x * size.width, ponto.y * size.height)
                        }
                    }
                    drawPath(
                        path = caminho,
                        color = corTraco,
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }

        Column {
            Text(
                text = "Ordem dos traços",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${dadosEscrita.medians.size} traços no caractere $caractere",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartaoDecomposicao(
    decomposicao: DecomposicaoHanzi,
    aoSelecionarComponente: (String) -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val componentes = decomposicao.decomposicao.filter { it.code in 0x4E00..0x9FFF }
        .map { it.toString() }
        .distinct()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cores.cartao,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (decomposicao.radical.isNotBlank()) {
                Text(
                    text = "Radical: ${decomposicao.radical}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (decomposicao.decomposicao.isNotBlank()) {
                Text(
                    text = "Decomposição: ${decomposicao.decomposicao}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (decomposicao.etimologia.dica.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Dica (${decomposicao.etimologia.tipo}): ${decomposicao.etimologia.dica}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (componentes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    componentes.forEach { comp ->
                        SuggestionChip(
                            onClick = { aoSelecionarComponente(comp) },
                            label = { Text(comp) },
                        )
                    }
                }
            }
        }
    }
}



// ----- Estatísticas de Revisão -----
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecaoEstatisticasDetalhe(estatisticas: Map<String, Int>) {
    Text(
        text = "Desempenho nas 5 Áreas",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        estatisticas.entries.forEach { (area, sequencia) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.coresHanzi.cartao,
            ) {
                Text(
                    text = "${area.replaceFirstChar { it.uppercase() }}: $sequencia",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
