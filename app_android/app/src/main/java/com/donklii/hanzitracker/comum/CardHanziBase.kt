package com.donklii.hanzitracker.comum

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.donklii.hanzitracker.tema.coresHanzi

@Composable
fun CardHanziBase(
    hanzi: String,
    pinyin: String,
    significados: List<String>,
    tipoHanzi: String = "",
    statusVocab: String = "",
    nivelHsk: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    acoes: (@Composable RowScope.() -> Unit)? = null,
) {
    val cores = MaterialTheme.coresHanzi
    val corBorda = when (statusVocab.lowercase()) {
        "estudo" -> cores.estudo
        "aprendido" -> cores.sucesso
        else -> cores.borda
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, corBorda),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = hanzi,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (nivelHsk > 0) {
                        Text(
                            text = "HSK $nivelHsk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (tipoHanzi.isNotBlank()) {
                        BadgeTipoHanzi(tipoHanzi = tipoHanzi)
                    }
                }
            }

            if (pinyin.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pinyin,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = cores.pinyin,
                )
            }

            if (significados.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = significados.joinToString("; "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (acoes != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = acoes,
                )
            }
        }
    }
}
