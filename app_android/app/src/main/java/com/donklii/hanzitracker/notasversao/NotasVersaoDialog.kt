package com.donklii.hanzitracker.notasversao

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.donklii.hanzitracker.dados.modelos.GrupoNota
import com.donklii.hanzitracker.dados.modelos.Nota
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import com.donklii.hanzitracker.tema.coresHanzi
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

private val FORMATO_DATA_NOTA = SimpleDateFormat("yyyy-MM-dd", Locale.US)



// ----- Host Automático no Root -----
@Composable
fun NotasVersaoAutomaticoHost(
    nucleoPonte: NucleoPonte,
    nucleoPronto: Boolean,
) {
    val escopo = rememberCoroutineScope()
    var verificado by remember { mutableStateOf(false) }
    var aberto by remember { mutableStateOf(false) }
    var notasNaoVistas by remember { mutableStateOf<List<Nota>>(emptyList()) }

    LaunchedEffect(nucleoPronto) {
        if (!nucleoPronto || verificado) return@LaunchedEffect

        verificado = true
        val notas = runCatching { nucleoPonte.obterNotasVersaoNaoVistas() }
            .getOrDefault(emptyList())
        if (notas.isEmpty()) return@LaunchedEffect

        notasNaoVistas = notas
        aberto = true
    }

    NotasVersaoDialog(
        aberto = aberto,
        titulo = "O Hanzi Tracker foi atualizado",
        notas = notasNaoVistas,
        aoFechar = {
            aberto = false
            val ids = notasNaoVistas.map { it.id }.filter { it.isNotBlank() }
            if (ids.isEmpty()) return@NotasVersaoDialog

            escopo.launch {
                runCatching { nucleoPonte.marcarNotasVersaoVistas(ids) }
            }
        },
    )
}



// ----- Diálogo Reutilizável (Automático e Histórico) -----
@Composable
fun NotasVersaoDialog(
    aberto: Boolean,
    titulo: String,
    notas: List<Nota>,
    carregando: Boolean = false,
    erro: String? = null,
    textoBotaoFechar: String = "Entendi",
    aoFechar: () -> Unit,
) {
    if (!aberto) return

    val cores = MaterialTheme.coresHanzi

    Dialog(
        onDismissRequest = aoFechar,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, cores.borda),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                cabecalhoDialogNotas(titulo = titulo, aoFechar = aoFechar)
                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier.weight(1f, fill = false)) {
                    corpoDialogNotas(
                        notas = notas,
                        carregando = carregando,
                        erro = erro,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(onClick = aoFechar) {
                        Text(textoBotaoFechar)
                    }
                }
            }
        }
    }
}


@Composable
private fun cabecalhoDialogNotas(
    titulo: String,
    aoFechar: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NewReleases,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        IconButton(onClick = aoFechar) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Fechar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@Composable
private fun corpoDialogNotas(
    notas: List<Nota>,
    carregando: Boolean,
    erro: String?,
) {
    val cores = MaterialTheme.coresHanzi

    if (carregando) {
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

    if (!erro.isNullOrBlank()) {
        Text(
            text = erro,
            style = MaterialTheme.typography.bodyMedium,
            color = cores.perigo,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        return
    }

    if (notas.isEmpty()) {
        Text(
            text = "Nenhuma nota de versão disponível no momento.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(
            items = notas,
            key = { nota -> nota.id.ifBlank { "${nota.titulo}_${nota.data}" } },
        ) { nota ->
            cartaoNotaVersao(nota = nota)
        }
    }
}


@Composable
private fun cartaoNotaVersao(nota: Nota) {
    val cores = MaterialTheme.coresHanzi

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = nota.titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val dataFormatada = formatarDataNota(nota.data)
            if (dataFormatada.isNotBlank()) {
                Text(
                    text = dataFormatada,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider(color = cores.borda)

        nota.grupos.forEach { grupo ->
            secaoGrupoNota(grupo = grupo)
        }
    }
}


@Composable
private fun secaoGrupoNota(grupo: GrupoNota) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (grupo.titulo.isNotBlank()) {
            Text(
                text = grupo.titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        grupo.itens.forEach { item ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}



// ----- Utilitários -----
private fun formatarDataNota(dataIso: String): String {
    val limpo = dataIso.trim()
    if (limpo.isEmpty()) return ""

    val data = runCatching {
        synchronized(FORMATO_DATA_NOTA) { FORMATO_DATA_NOTA.parse(limpo) }
    }.getOrNull() ?: return limpo

    return DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault()).format(data)
}
