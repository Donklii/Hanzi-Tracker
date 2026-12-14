package com.donklii.hanzitracker.busca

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.donklii.hanzitracker.comum.CardHanziBase
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.tema.coresHanzi

@Composable
fun BuscaTela(
    viewModel: BuscaViewModel,
    controladorAudio: ControladorAudio,
    aoAbrirDetalhe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val estado by viewModel.estado.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.RecarregarVocab()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Buscar no Dicionário",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(10.dp))

        BarraPesquisaDicionario(
            termo = estado.termoBusca,
            aoAlterarTermo = viewModel::AtualizarTermo,
            aoBuscar = { viewModel.ExecutarBusca() },
            aoLimpar = viewModel::LimparBusca,
        )

        if (estado.sugestoesPinyin.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FaixaSugestoesPinyin(
                sugestoes = estado.sugestoesPinyin,
                aoClicarSugestao = { hanzi ->
                    aoAbrirDetalhe(hanzi)
                },
            )
        }

        if (estado.erro != null) {
            Spacer(modifier = Modifier.height(10.dp))
            BannerErroBusca(mensagem = estado.erro.orEmpty())
        }

        Spacer(modifier = Modifier.height(12.dp))

        CorpoResultadosBusca(
            estado = estado,
            controladorAudio = controladorAudio,
            aoAbrirDetalhe = aoAbrirDetalhe,
            aoAlternarStatus = viewModel::AlternarStatusVocab,
        )
    }
}



// ----- Barra de Pesquisa e Sugestões -----
@Composable
private fun BarraPesquisaDicionario(
    termo: String,
    aoAlterarTermo: (String) -> Unit,
    aoBuscar: () -> Unit,
    aoLimpar: () -> Unit,
) {
    OutlinedTextField(
        value = termo,
        onValueChange = aoAlterarTermo,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Hanzi, pinyin (sem tom ou com número) ou significado") },
        leadingIcon = {
            IconButton(onClick = aoBuscar) {
                Icon(Icons.Filled.Search, contentDescription = "Pesquisar")
            }
        },
        trailingIcon = {
            if (termo.isNotEmpty()) {
                IconButton(onClick = aoLimpar) {
                    Icon(Icons.Filled.Clear, contentDescription = "Limpar busca")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { aoBuscar() }),
    )
}


@Composable
private fun FaixaSugestoesPinyin(
    sugestoes: List<String>,
    aoClicarSugestao: (String) -> Unit,
) {
    Column {
        Text(
            text = "Sugestões por pinyin",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sugestoes) { hanzi ->
                AssistChip(
                    onClick = { aoClicarSugestao(hanzi) },
                    label = {
                        Text(
                            text = hanzi,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                )
            }
        }
    }
}


@Composable
private fun BannerErroBusca(mensagem: String) {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = cores.perigo.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(
            text = mensagem,
            color = cores.perigo,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}



// ----- Lista de Resultados -----
@Composable
private fun CorpoResultadosBusca(
    estado: EstadoBusca,
    controladorAudio: ControladorAudio,
    aoAbrirDetalhe: (String) -> Unit,
    aoAlternarStatus: (String, String) -> Unit,
) {
    if (estado.buscando) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (!estado.buscaExecutada) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Digite um caractere, pinyin ou termo para pesquisar no CC-CEDICT.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    if (estado.cardsResultado.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nenhum resultado encontrado para \"${estado.termoBusca}\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(estado.cardsResultado, key = { "${it.hanzi}_${it.pinyin}" }) { card ->
            ItemResultadoBusca(
                card = card,
                statusVocab = estado.mapaStatusVocab[card.hanzi].orEmpty(),
                controladorAudio = controladorAudio,
                aoAbrirDetalhe = aoAbrirDetalhe,
                aoAlternarStatus = aoAlternarStatus,
            )
        }
    }
}


@Composable
private fun ItemResultadoBusca(
    card: FlashcardCard,
    statusVocab: String,
    controladorAudio: ControladorAudio,
    aoAbrirDetalhe: (String) -> Unit,
    aoAlternarStatus: (String, String) -> Unit,
) {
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
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Ouvir pronúncia",
                        )
                    }
                }

                FilterChip(
                    selected = statusVocab.equals("estudo", ignoreCase = true),
                    onClick = { aoAlternarStatus(card.hanzi, "estudo") },
                    label = { Text("Estudar") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )

                FilterChip(
                    selected = statusVocab.equals("aprendido", ignoreCase = true),
                    onClick = { aoAlternarStatus(card.hanzi, "aprendido") },
                    label = { Text("Aprendido") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        },
    )
}
