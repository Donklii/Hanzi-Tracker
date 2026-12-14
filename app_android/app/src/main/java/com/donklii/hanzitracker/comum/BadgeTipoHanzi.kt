package com.donklii.hanzitracker.comum

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.donklii.hanzitracker.tema.coresHanzi

private data class EstiloBadgeHanzi(
    val rotulo: String,
    val corTexto: Color,
    val corFundo: Color,
)

@Composable
fun BadgeTipoHanzi(
    tipoHanzi: String,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi
    val estilo = when (tipoHanzi.trim().lowercase()) {
        "simplificado" -> EstiloBadgeHanzi(
            rotulo = "Simplificado",
            corTexto = cores.simplificado,
            corFundo = cores.simplificado.copy(alpha = 0.14f),
        )
        "tradicional" -> EstiloBadgeHanzi(
            rotulo = "Tradicional",
            corTexto = cores.tradicional,
            corFundo = cores.tradicional.copy(alpha = 0.14f),
        )
        "ambos" -> EstiloBadgeHanzi(
            rotulo = "Ambos",
            corTexto = cores.pinyin,
            corFundo = cores.pinyin.copy(alpha = 0.14f),
        )
        else -> null
    }
    if (estilo == null) return

    Text(
        text = estilo.rotulo,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = estilo.corTexto,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(estilo.corFundo)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
