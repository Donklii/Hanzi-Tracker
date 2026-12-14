package com.donklii.hanzitracker.estudos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.donklii.hanzitracker.comum.CardHanziBase
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.dados.modelos.RecomendacaoBaralho
import com.donklii.hanzitracker.dados.modelos.Vocab
import com.donklii.hanzitracker.tema.coresHanzi

@Composable
fun EstudosTela(
    viewModel: EstudosViewModel,
    controladorAudio: ControladorAudio,
    aoAbrirDetalhe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val estado by viewModel.estado.collectAsState()
    val listaFiltrada = remember(
        estado.vocabs,
        estado.abaSelecionada,
        estado.filtroTexto,
        estado.ordenacao,
    ) {
        FiltrarOrdenarVocabs(
            vocabs = estado.vocabs,
            aba = estado.abaSelecionada,
            filtroTexto = estado.filtroTexto,
            ordenacao = estado.ordenacao,
        )
    }

    LaunchedEffect(Unit) {
        viewModel.Carregar()
    }

    if (estado.exibirModalSugestoesOcr) {
        DialogSugestoesOcr(
            sugestoes = estado.sugestoesOcr,
            aoAceitar = { hanzi -> viewModel.AlterarStatusVocab(hanzi, "estudo") },
            aoDispensarTodas = viewModel::DispensarTodasSugestoesOcr,
            aoFechar = { viewModel.DefinirModalSugestoesOcr(false) },
        )
    }

    if (estado.carregando && estado.vocabs.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CartaoProgressoDicionario(
                descobertas = estado.contadores.totalDescobertas,
                totalDicionario = estado.totalDicionario,
                quantidadeSugestoesOcr = estado.sugestoesOcr.size,
                aoAbrirSugestoesOcr = { viewModel.DefinirModalSugestoesOcr(true) },
            )
        }

        if (estado.erro != null) {
            item {
                BannerErroEstudos(mensagem = estado.erro.orEmpty())
            }
        }

        item {
            SecaoBaralhoRecomendado(
                baralho = estado.baralho,
                atualizando = estado.atualizandoBaralho,
                aoVirarCarta = viewModel::VirarCarta,
                aoGerarNovoBaralho = viewModel::GerarNovoBaralho,
                aoEstudarCarta = { hanzi -> viewModel.AlterarStatusVocab(hanzi, "estudo") },
                aoAbrirDetalhe = aoAbrirDetalhe,
            )
        }

        item {
            CabecalhoAbasEhFiltrosVocab(
                estado = estado,
                aoSelecionarAba = viewModel::SelecionarAba,
                aoSelecionarOrdenacao = viewModel::SelecionarOrdenacao,
                aoAlterarFiltro = viewModel::AtualizarFiltroTexto,
            )
        }

        if (listaFiltrada.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Nenhuma palavra nesta categoria.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(listaFiltrada, key = { "${it.id}_${it.hanzi}" }) { vocab ->
                ItemVocabEstudo(
                    vocab = vocab,
                    controladorAudio = controladorAudio,
                    aoAbrirDetalhe = aoAbrirDetalhe,
                    aoAlterarStatus = viewModel::AlterarStatusVocab,
                    aoRemover = viewModel::RemoverVocab,
                )
            }
        }
    }
}



// ----- Progresso Global e Sugestões OCR -----
@Composable
private fun CartaoProgressoDicionario(
    descobertas: Int,
    totalDicionario: Int,
    quantidadeSugestoesOcr: Int,
    aoAbrirSugestoesOcr: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val proporcao = if (totalDicionario > 0) {
        (descobertas.toFloat() / totalDicionario.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Meus Estudos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$descobertas / $totalDicionario descobertos",
                    style = MaterialTheme.typography.labelLarge,
                    color = cores.pinyin,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { proporcao },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
            )

            if (quantidadeSugestoesOcr > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = aoAbrirSugestoesOcr,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("$quantidadeSugestoesOcr sugestões vistas frequentemente no OCR")
                }
            }
        }
    }
}


@Composable
private fun BannerErroEstudos(mensagem: String) {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = cores.perigo.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = mensagem,
            color = cores.perigo,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}



// ----- Baralho Recomendado -----
@Composable
private fun SecaoBaralhoRecomendado(
    baralho: List<RecomendacaoBaralho>,
    atualizando: Boolean,
    aoVirarCarta: (String) -> Unit,
    aoGerarNovoBaralho: () -> Unit,
    aoEstudarCarta: (String) -> Unit,
    aoAbrirDetalhe: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Baralho Recomendado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = aoGerarNovoBaralho,
                enabled = !atualizando,
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (atualizando) "Gerando..." else "Novo baralho")
            }
        }

        if (baralho.isEmpty()) {
            Text(
                text = "Nenhuma carta recomendada disponível no momento.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(baralho, key = { it.hanzi }) { carta ->
                CartaRecomendacaoBaralho(
                    carta = carta,
                    aoVirar = { aoVirarCarta(carta.hanzi) },
                    aoEstudar = { aoEstudarCarta(carta.hanzi) },
                    aoAbrirDetalhe = { aoAbrirDetalhe(carta.hanzi) },
                )
            }
        }
    }
}


@Composable
private fun CartaRecomendacaoBaralho(
    carta: RecomendacaoBaralho,
    aoVirar: () -> Unit,
    aoEstudar: () -> Unit,
    aoAbrirDetalhe: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier
            .width(220.dp)
            .clickable(onClick = aoVirar),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, if (carta.revelada) cores.estudo else cores.borda),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = carta.hanzi,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (carta.nivelHSK > 0) {
                    Text(
                        text = "HSK ${carta.nivelHSK}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cores.pinyin,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!carta.revelada) {
                Text(
                    text = "Toque para revelar leitura e significado",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = carta.pinyin,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cores.pinyin,
                )
                Text(
                    text = carta.significado,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (carta.motivo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = carta.motivo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = aoEstudar) { Text("Estudar") }
                    TextButton(onClick = aoAbrirDetalhe) { Text("Detalhes") }
                }
            }
        }
    }
}



// ----- Abas, Filtros e Lista de Vocabulário -----
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CabecalhoAbasEhFiltrosVocab(
    estado: EstadoEstudos,
    aoSelecionarAba: (AbaEstudos) -> Unit,
    aoSelecionarOrdenacao: (OrdenacaoVocab) -> Unit,
    aoAlterarFiltro: (String) -> Unit,
) {
    val abas = AbaEstudos.entries
    val indiceSelecionado = abas.indexOf(estado.abaSelecionada).coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryTabRow(selectedTabIndex = indiceSelecionado) {
            abas.forEachIndexed { indice, aba ->
                val quantidade = when (aba) {
                    AbaEstudos.EM_ESTUDO -> estado.contadores.emEstudo
                    AbaEstudos.APRENDIDAS -> estado.contadores.aprendidas
                    AbaEstudos.JA_VISTAS -> estado.contadores.jaVistas
                }
                Tab(
                    selected = indice == indiceSelecionado,
                    onClick = { aoSelecionarAba(aba) },
                    text = { Text("${aba.titulo} ($quantidade)") },
                )
            }
        }

        OutlinedTextField(
            value = estado.filtroTexto,
            onValueChange = aoAlterarFiltro,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Filtrar vocabulário por hanzi, pinyin ou significado") },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OrdenacaoVocab.entries.forEach { modo ->
                FilterChip(
                    selected = estado.ordenacao == modo,
                    onClick = { aoSelecionarOrdenacao(modo) },
                    label = { Text(modo.titulo) },
                )
            }
        }
    }
}


@Composable
private fun ItemVocabEstudo(
    vocab: Vocab,
    controladorAudio: ControladorAudio,
    aoAbrirDetalhe: (String) -> Unit,
    aoAlterarStatus: (String, String) -> Unit,
    aoRemover: (String) -> Unit,
) {
    val ehTradicional = vocab.tipoHanzi.equals("tradicional", ignoreCase = true)
    val statusAtual = vocab.status.lowercase()

    CardHanziBase(
        hanzi = vocab.hanzi,
        pinyin = vocab.pinyin,
        significados = listOf(vocab.significado).filter { it.isNotBlank() },
        tipoHanzi = vocab.tipoHanzi,
        statusVocab = statusAtual,
        onClick = { aoAbrirDetalhe(vocab.hanzi) },
        acoes = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (controladorAudio.ttsDisponivel()) {
                    IconButton(
                        onClick = { controladorAudio.falar(vocab.hanzi, ehTradicional) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Ouvir pronúncia")
                    }
                }

                if (statusAtual != "estudo") {
                    FilterChip(
                        selected = false,
                        onClick = { aoAlterarStatus(vocab.hanzi, "estudo") },
                        label = { Text("Estudar") },
                        leadingIcon = {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }

                if (statusAtual != "aprendido") {
                    FilterChip(
                        selected = false,
                        onClick = { aoAlterarStatus(vocab.hanzi, "aprendido") },
                        label = { Text("Aprendido") },
                        leadingIcon = {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }

                IconButton(
                    onClick = { aoRemover(vocab.hanzi) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remover palavra")
                }
            }
        },
    )
}



// ----- Modal de Sugestões de OCR -----
@Composable
private fun DialogSugestoesOcr(
    sugestoes: List<Vocab>,
    aoAceitar: (String) -> Unit,
    aoDispensarTodas: () -> Unit,
    aoFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Palavras frequentes no OCR") },
        text = {
            if (sugestoes.isEmpty()) {
                Text("Nenhuma sugestão pendente.")
            } else {
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sugestoes, key = { it.hanzi }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.hanzi} (${item.pinyin})",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${item.significado} • vista ${item.vezesVistaOcr}x",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(onClick = { aoAceitar(item.hanzi) }) {
                                Text("Estudar")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = aoFechar) {
                Text("Fechar")
            }
        },
        dismissButton = {
            if (sugestoes.isNotEmpty()) {
                TextButton(onClick = aoDispensarTodas) {
                    Text("Ocultar sugestões")
                }
            }
        },
    )
}
