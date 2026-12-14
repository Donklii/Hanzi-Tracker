package com.donklii.hanzitracker.revisao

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.dados.modelos.Arvore
import com.donklii.hanzitracker.dados.modelos.Nivel
import com.donklii.hanzitracker.dados.modelos.Ramo
import com.donklii.hanzitracker.tema.coresHanzi

// ----- Tela da Jornada de Revisão -----
@Composable
fun JornadaTela(
    estadoJornada: EstadoCarregamento<Arvore>,
    progressoJornada: Map<String, Int>,
    aoIniciarNivel: (nivelId: String, revIndex: Int, tituloNivel: String) -> Unit,
    aoTentarNovamente: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi
    var nivelSelecionado by remember { mutableStateOf<Nivel?>(null) }

    when (estadoJornada) {
        is EstadoCarregamento.Carregando -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is EstadoCarregamento.Erro -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(estadoJornada.mensagem, color = cores.perigo)
                    Button(onClick = aoTentarNovamente) { Text("Tentar novamente") }
                }
            }
        }
        is EstadoCarregamento.Vazio -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Árvore da Jornada vazia.")
            }
        }
        is EstadoCarregamento.Sucesso -> {
            val arvore = estadoJornada.dados
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items = arvore.ramos, key = { it.id }) { ramo ->
                    cartaoRamoJornada(
                        ramo = ramo,
                        progressoJornada = progressoJornada,
                        aoClicarNivel = { nivelSelecionado = it },
                    )
                }
            }

            nivelSelecionado?.let { nivel ->
                dialogDetalhesNivelJornada(
                    nivel = nivel,
                    concluidas = progressoJornada[nivel.id] ?: 0,
                    aoFechar = { nivelSelecionado = null },
                    aoIniciar = { revIdx ->
                        nivelSelecionado = null
                        aoIniciarNivel(nivel.id, revIdx, nivel.titulo)
                    },
                )
            }
        }
    }
}


@Composable
private fun cartaoRamoJornada(
    ramo: Ramo,
    progressoJornada: Map<String, Int>,
    aoClicarNivel: (Nivel) -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val totalRevisoes = ramo.niveis.sumOf { it.revisoes.size }.coerceAtLeast(1)
    val concluidasRamo = ramo.niveis.sumOf { (progressoJornada[it.id] ?: 0).coerceAtMost(it.revisoes.size) }
    val fracao = concluidasRamo.toFloat() / totalRevisoes.toFloat()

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ramo.nome,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (ramo.dificuldade.isNotBlank()) {
                        Text(
                            text = ramo.dificuldade,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "$concluidasRamo / $totalRevisoes",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { fracao.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ramo.niveis.forEachIndexed { idx, nivel ->
                    val concluidasNivel = (progressoJornada[nivel.id] ?: 0).coerceAtMost(nivel.revisoes.size)
                    val completo = nivel.revisoes.isNotEmpty() && concluidasNivel >= nivel.revisoes.size
                    val anteriorCompleto = idx == 0 || run {
                        val ant = ramo.niveis[idx - 1]
                        (progressoJornada[ant.id] ?: 0) >= ant.revisoes.size
                    }
                    val desbloqueado = anteriorCompleto || concluidasNivel > 0

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = desbloqueado) { aoClicarNivel(nivel) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            when {
                                completo -> cores.sucesso
                                desbloqueado -> cores.borda
                                else -> cores.borda.copy(alpha = 0.4f)
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nivel.titulo,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (desbloqueado) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = nivel.palavras.take(5).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "$concluidasNivel/${nivel.revisoes.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    imageVector = when {
                                        completo -> Icons.Rounded.CheckCircle
                                        desbloqueado -> Icons.Rounded.PlayArrow
                                        else -> Icons.Rounded.Lock
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        completo -> cores.sucesso
                                        desbloqueado -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun dialogDetalhesNivelJornada(
    nivel: Nivel,
    concluidas: Int,
    aoFechar: () -> Unit,
    aoIniciar: (revIndex: Int) -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val proximaEtapa = concluidas.coerceIn(0, (nivel.revisoes.size - 1).coerceAtLeast(0))

    androidx.compose.material3.AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(nivel.titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Palavras: ${nivel.palavras.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                nivel.revisoes.forEachIndexed { idx, tipo ->
                    val feita = idx < concluidas
                    val liberada = idx <= concluidas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Etapa ${idx + 1}: $tipo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (feita) cores.sucesso else MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedButton(
                            onClick = { aoIniciar(idx) },
                            enabled = liberada,
                        ) {
                            Text(if (feita) "Refazer" else "Praticar")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (nivel.revisoes.isNotEmpty()) {
                Button(onClick = { aoIniciar(proximaEtapa) }) {
                    Text(if (concluidas >= nivel.revisoes.size) "Refazer etapa" else "Continuar")
                }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = aoFechar) { Text("Fechar") }
        },
    )
}
