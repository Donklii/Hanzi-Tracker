package com.donklii.hanzitracker.revisao

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.configuracoes.MODOS_REVISAO_CATALOGO
import com.donklii.hanzitracker.tema.coresHanzi

// ----- Tela Principal da Aba Revisão -----
@Composable
fun RevisaoTela(
    viewModel: RevisaoViewModel,
    controladorAudio: ControladorAudio?,
    modifier: Modifier = Modifier,
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()

    if (estado.abaAtual == AbaRevisaoHub.SESSAO && estado.sessao != null) {
        SessaoRevisaoTela(
            sessao = estado.sessao!!,
            controladorAudio = controladorAudio,
            tradicionalAtivo = estado.config.tipoHanziExibicao == "tradicional",
            lerAoCompletarDesenho = estado.config.lerPinyinAoCompletarDesenho,
            aoResponder = { acertou, feedback -> viewModel.RegistrarResultadoQuestaoAtual(acertou, feedback) },
            aoAvancar = { viewModel.AvancarQuestao() },
            aoMarcarAprendida = { viewModel.MarcarSugestaoAprendida(it) },
            aoSair = { viewModel.EncerrarSessaoVoltarHub() },
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = estado.abaAtual == AbaRevisaoHub.SELECAO,
                onClick = { viewModel.SelecionarAbaHub(AbaRevisaoHub.SELECAO) },
                label = { Text("Modos & Foco") },
            )
            FilterChip(
                selected = estado.abaAtual == AbaRevisaoHub.JORNADA,
                onClick = { viewModel.SelecionarAbaHub(AbaRevisaoHub.JORNADA) },
                label = { Text("Jornada") },
            )
        }

        if (estado.abaAtual == AbaRevisaoHub.JORNADA) {
            JornadaTela(
                estadoJornada = estado.estadoJornada,
                progressoJornada = estado.progressoJornada,
                aoIniciarNivel = { nivelId, revIndex, titulo ->
                    viewModel.IniciarJornada(nivelId, revIndex, titulo)
                },
                aoTentarNovamente = { viewModel.CarregarDadosHub() },
            )
            return@Column
        }

        selecaoRevisaoConteudo(
            estado = estado,
            viewModel = viewModel,
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun selecaoRevisaoConteudo(
    estado: RevisaoUiState,
    viewModel: RevisaoViewModel,
) {
    val cores = MaterialTheme.coresHanzi
    var novoHanziFoco by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!estado.erroGeral.isNullOrBlank()) {
            item {
                Text(estado.erroGeral, color = cores.perigo, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (!estado.mensagemFeedback.isNullOrBlank()) {
            item {
                Text(estado.mensagemFeedback, color = cores.sucesso, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Revisão Geral",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sessão mista com ${estado.config.revisaoQuantidadeQuestoes} questões priorizando seu grupo de foco.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.IniciarRevisao("geral", "Revisão Geral") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Iniciar Revisão Geral")
                    }
                }
            }
        }

        item {
            Text(
                text = "Praticar por modalidade",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MODOS_REVISAO_CATALOGO.forEach { modo ->
                    val desabilitadoPorAudio = (modo.chave == "fonetica" && !estado.ttsDisponivel) ||
                        (modo.chave == "pronuncia" && !estado.sttDisponivel)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !desabilitadoPorAudio) {
                                viewModel.IniciarRevisao(modo.chave, modo.titulo)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = cores.cartao,
                        border = BorderStroke(1.dp, cores.borda),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(modo.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (desabilitadoPorAudio) "Requer motor de voz/microfone do Android disponível." else modo.descricao,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (desabilitadoPorAudio) cores.alerta else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (desabilitadoPorAudio) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = cores.cartao,
                border = BorderStroke(1.dp, cores.borda),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Grupo de Foco", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = novoHanziFoco,
                            onValueChange = { novoHanziFoco = it },
                            label = { Text("Adicionar hanzi ao foco") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.AdicionarAoFoco(novoHanziFoco)
                                novoHanziFoco = ""
                            },
                            enabled = novoHanziFoco.isNotBlank(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    when (val foco = estado.estadoFoco) {
                        is EstadoCarregamento.Carregando -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        is EstadoCarregamento.Erro -> Text(foco.mensagem, color = cores.perigo)
                        is EstadoCarregamento.Vazio -> Text(foco.mensagem, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        is EstadoCarregamento.Sucesso -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                foco.dados.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, cores.borda),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("${item.hanzi} (${item.areasConcluidas}/5)")
                                            IconButton(
                                                onClick = { viewModel.RemoverDoFoco(item.hanzi) },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remover", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (estado.config.geminiApiKey.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = cores.cartao,
                    border = BorderStroke(1.dp, cores.borda),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Gerar exercícios com Gemini", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.GerarConteudoIa("frases", 10) },
                                enabled = !estado.gerandoIa,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Frases")
                            }
                            OutlinedButton(
                                onClick = { viewModel.GerarConteudoIa("compreensao", 5) },
                                enabled = !estado.gerandoIa,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Compreensão")
                            }
                        }
                    }
                }
            }
        }
    }
}
