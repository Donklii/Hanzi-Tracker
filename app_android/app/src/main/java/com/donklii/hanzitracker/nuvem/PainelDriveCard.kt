package com.donklii.hanzitracker.nuvem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.donklii.hanzitracker.dados.modelos.Info
import com.donklii.hanzitracker.tema.coresHanzi
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

const val ESTADO_NUVEM_DESCONECTADO = "desconectado"
const val ESTADO_NUVEM_CONFLITO = "conflito"
const val ESTADO_NUVEM_CONECTADO = "conectado"
const val ESCOLHA_MANTER_LOCAL = "manterLocal"
const val ESCOLHA_USAR_NUVEM = "usarNuvem"

private const val BASE_BYTES = 1024.0
private val UNIDADES_TAMANHO = listOf("B", "KB", "MB", "GB", "TB")



// ----- Cartão do Google Drive -----
@Composable
fun PainelDriveCard(
    infoNuvem: Info?,
    ocupado: Boolean,
    aoConectar: () -> Unit,
    aoSincronizar: () -> Unit,
    aoDesconectar: () -> Unit,
    aoAbrirConflito: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi
    val estado = infoNuvem?.estado ?: ESTADO_NUVEM_DESCONECTADO

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            cabecalhoDrive(estado = estado)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Salva o vocabulário e as preferências em uma pasta própria do seu Google Drive.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (estado) {
                ESTADO_NUVEM_CONFLITO -> conteudoConflito(
                    infoNuvem = infoNuvem,
                    ocupado = ocupado,
                    aoAbrirConflito = aoAbrirConflito,
                )
                ESTADO_NUVEM_CONECTADO -> conteudoConectado(
                    infoNuvem = infoNuvem,
                    ocupado = ocupado,
                    aoSincronizar = aoSincronizar,
                    aoDesconectar = aoDesconectar,
                )
                else -> conteudoDesconectado(
                    erro = infoNuvem?.erro.orEmpty(),
                    ocupado = ocupado,
                    aoConectar = aoConectar,
                )
            }
        }
    }
}


@Composable
private fun cabecalhoDrive(estado: String) {
    val cores = MaterialTheme.coresHanzi
    val (icone, corIcone, rotuloStatus) = when (estado) {
        ESTADO_NUVEM_CONECTADO -> Triple(Icons.Rounded.CloudDone, cores.sucesso, "Conectado")
        ESTADO_NUVEM_CONFLITO -> Triple(Icons.Rounded.Warning, cores.alerta, "Conflito pendente")
        else -> Triple(Icons.Rounded.CloudOff, MaterialTheme.colorScheme.onSurfaceVariant, "Desconectado")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icone,
                contentDescription = null,
                tint = corIcone,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = "Google Drive",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Text(
            text = rotuloStatus,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = corIcone,
        )
    }
}


@Composable
private fun conteudoDesconectado(
    erro: String,
    ocupado: Boolean,
    aoConectar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi

    if (erro.isNotBlank()) {
        Text(
            text = erro,
            style = MaterialTheme.typography.bodyMedium,
            color = cores.perigo,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }

    Button(
        onClick = aoConectar,
        enabled = !ocupado,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (ocupado) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aguardando autorização no navegador…")
        } else {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Conectar Google Drive")
        }
    }
}


@Composable
private fun conteudoConflito(
    infoNuvem: Info?,
    ocupado: Boolean,
    aoAbrirConflito: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val conta = infoNuvem?.email.orEmpty().ifBlank { "conta Google" }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cores.alerta.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, cores.alerta.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Já existe um backup na nuvem",
                style = MaterialTheme.typography.labelLarge,
                color = cores.alerta,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Conectado como $conta. Nada será sincronizado até você escolher entre os dados locais e os da nuvem.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = aoAbrirConflito,
                enabled = !ocupado,
                colors = ButtonDefaults.buttonColors(containerColor = cores.alerta),
            ) {
                Text("Resolver conflito")
            }
        }
    }
}


@Composable
private fun conteudoConectado(
    infoNuvem: Info?,
    ocupado: Boolean,
    aoSincronizar: () -> Unit,
    aoDesconectar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val conta = infoNuvem?.email.orEmpty().ifBlank { "Conta Google" }
    val resumoSync = if (!infoNuvem?.ultimaSincronizacao.isNullOrBlank()) {
        val data = FormatarDataIso(infoNuvem!!.ultimaSincronizacao)
        val tamanho = FormatarTamanhoBytes(infoNuvem.remotoBytes)
        "Última sincronização: $data ($tamanho na nuvem)"
    } else {
        "Ainda não sincronizado nesta sessão."
    }

    Text(
        text = "Conta: $conta",
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = resumoSync,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (!infoNuvem?.erro.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = infoNuvem!!.erro,
            style = MaterialTheme.typography.bodyMedium,
            color = cores.perigo,
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = aoSincronizar,
            enabled = !ocupado,
            modifier = Modifier.weight(1f),
        ) {
            if (ocupado) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sincronizando…")
            } else {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sincronizar")
            }
        }

        OutlinedButton(
            onClick = aoDesconectar,
            enabled = !ocupado,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = cores.perigo),
        ) {
            Text("Desconectar")
        }
    }
}



// ----- Diálogo de Resolução de Conflito -----
@Composable
fun DialogConflitoNuvem(
    aberto: Boolean,
    infoNuvem: Info?,
    ocupado: Boolean,
    aoEscolher: (String) -> Unit,
    aoFechar: () -> Unit,
) {
    if (!aberto || infoNuvem == null) return

    AlertDialog(
        onDismissRequest = { if (!ocupado) aoFechar() },
        title = { Text("Backup existente no Google Drive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Este Google Drive já possui um backup de outra instalação. Escolha qual versão manter — a outra será sobrescrita de forma irreversível.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                opcaoConflitoCard(
                    titulo = "Manter dados deste dispositivo",
                    detalhe = "Dados locais: ${FormatarTamanhoBytes(infoNuvem.localBytes)}",
                    aviso = "O backup na nuvem será sobrescrito.",
                    icone = Icons.Rounded.PhoneAndroid,
                    habilitado = !ocupado,
                    aoClicar = { aoEscolher(ESCOLHA_MANTER_LOCAL) },
                )

                opcaoConflitoCard(
                    titulo = "Usar dados da nuvem",
                    detalhe = "Backup de ${FormatarDataIso(infoNuvem.remotoModificadoEm)} (${FormatarTamanhoBytes(infoNuvem.remotoBytes)})",
                    aviso = "O vocabulário e as configurações locais serão substituídos.",
                    icone = Icons.Rounded.CloudSync,
                    habilitado = !ocupado,
                    aoClicar = { aoEscolher(ESCOLHA_USAR_NUVEM) },
                )

                if (ocupado) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Aplicando escolha…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = aoFechar, enabled = !ocupado) {
                Text("Decidir depois")
            }
        },
    )
}


@Composable
private fun opcaoConflitoCard(
    titulo: String,
    detalhe: String,
    aviso: String,
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    habilitado: Boolean,
    aoClicar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = habilitado, onClick = aoClicar),
        shape = RoundedCornerShape(12.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detalhe,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = aviso,
                style = MaterialTheme.typography.labelSmall,
                color = cores.perigo,
            )
        }
    }
}



// ----- Utilitários de Formatação -----
fun FormatarTamanhoBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"

    val indice = (ln(bytes.toDouble()) / ln(BASE_BYTES)).toInt()
        .coerceIn(0, UNIDADES_TAMANHO.lastIndex)
    val valor = bytes / BASE_BYTES.pow(indice.toDouble())

    return if (indice == 0) {
        "$bytes B"
    } else {
        String.format(Locale.getDefault(), "%.2f %s", valor, UNIDADES_TAMANHO[indice])
    }
}


fun FormatarDataIso(textoIso: String): String {
    val limpo = textoIso.trim()
    if (limpo.isEmpty()) return "data desconhecida"

    val formatosEntrada = listOf(
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd",
    )

    for (padrao in formatosEntrada) {
        val data = runCatching {
            SimpleDateFormat(padrao, Locale.US).parse(limpo)
        }.getOrNull()
        if (data != null) {
            return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
                .format(data)
        }
    }

    return limpo
}
