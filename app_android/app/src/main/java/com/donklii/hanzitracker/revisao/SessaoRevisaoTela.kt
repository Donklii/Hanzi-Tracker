package com.donklii.hanzitracker.revisao

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.dados.modelos.OpcaoRevisao
import com.donklii.hanzitracker.dados.modelos.QuestaoRevisao
import com.donklii.hanzitracker.tema.coresHanzi

// ----- Runner da Sessão de Revisão -----
@Composable
fun SessaoRevisaoTela(
    sessao: EstadoSessaoRevisao,
    controladorAudio: ControladorAudio?,
    tradicionalAtivo: Boolean,
    lerAoCompletarDesenho: Boolean,
    aoResponder: (acertou: Boolean, feedback: String) -> Unit,
    aoAvancar: () -> Unit,
    aoMarcarAprendida: (String) -> Unit,
    aoSair: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = MaterialTheme.coresHanzi

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = aoSair) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar")
                }
                Column {
                    Text(
                        text = sessao.tituloSessao,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (sessao.emRecuperacao) {
                        Text(
                            text = "Rodada de recuperação",
                            style = MaterialTheme.typography.labelSmall,
                            color = cores.alerta,
                        )
                    }
                }
            }

            if (sessao.questoes.isNotEmpty() && !sessao.concluida) {
                Text(
                    text = "${sessao.indiceAtual + 1} / ${sessao.questoes.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (sessao.questoes.isNotEmpty() && !sessao.concluida) {
            val progresso = (sessao.indiceAtual + if (sessao.respondida) 1 else 0).toFloat() / sessao.questoes.size.toFloat()
            LinearProgressIndicator(
                progress = { progresso.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (sessao.carregandoQuestoes) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        if (!sessao.erroSessao.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(text = sessao.erroSessao, color = cores.perigo)
                    Button(onClick = aoSair) { Text("Voltar") }
                }
            }
            return@Column
        }

        if (sessao.concluida) {
            telaPlacarFinal(
                sessao = sessao,
                aoMarcarAprendida = aoMarcarAprendida,
                aoVoltar = aoSair,
            )
            return@Column
        }

        val questao = sessao.questaoAtual ?: return@Column

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            conteudoQuestao(
                questao = questao,
                sessao = sessao,
                controladorAudio = controladorAudio,
                tradicionalAtivo = tradicionalAtivo,
                lerAoCompletarDesenho = lerAoCompletarDesenho,
                aoResponder = aoResponder,
            )

            if (sessao.respondida) {
                val cor = if (sessao.ultimoAcerto) cores.sucesso else cores.perigo
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, cor.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (sessao.ultimoAcerto) "Correto!" else "Resposta incorreta",
                            style = MaterialTheme.typography.titleMedium,
                            color = cor,
                            fontWeight = FontWeight.Bold,
                        )
                        if (sessao.feedbackResposta.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(sessao.feedbackResposta, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (questao.definicao.isNotBlank() && questao.pinyin.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${questao.hanzi} (${questao.pinyin}) — ${questao.definicao}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Button(
                    onClick = aoAvancar,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (sessao.indiceAtual + 1 < sessao.questoes.size) "Próxima questão" else "Finalizar",
                    )
                }
            }
        }
    }
}


@Composable
private fun conteudoQuestao(
    questao: QuestaoRevisao,
    sessao: EstadoSessaoRevisao,
    controladorAudio: ControladorAudio?,
    tradicionalAtivo: Boolean,
    lerAoCompletarDesenho: Boolean,
    aoResponder: (Boolean, String) -> Unit,
) {
    val variante = questao.variante.lowercase()

    when {
        variante == "desenho_montagem" -> {
            cabecalhoPalavraQuestao(questao, exibirHanzi = false)
            CanvasMontagemHanzi(
                hanzi = questao.hanzi,
                jsonTracado = sessao.jsonTracadoAtual,
                componentes = questao.componentesMontagem,
                distratores = questao.distratoresMontagem,
                aoConcluir = { acertou ->
                    if (lerAoCompletarDesenho) controladorAudio?.falar(questao.hanzi, tradicionalAtivo)
                    aoResponder(acertou, "")
                },
            )
        }
        questao.modo == "desenho" -> {
            cabecalhoPalavraQuestao(questao, exibirHanzi = false)
            if (questao.fraseLacuna.isNotBlank()) {
                Text(
                    text = questao.fraseLacuna,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            CanvasDesenhoHanzi(
                hanzi = questao.hanzi,
                jsonTracado = sessao.jsonTracadoAtual,
                carregando = sessao.carregandoTracado,
                erroCarga = sessao.erroTracado,
                modoMemoria = variante != "desenho_guiado",
                modoGuiado = variante == "desenho_guiado",
                tracosAlvo = questao.tracosAlvo,
                aoConcluir = { acertou, totalErros ->
                    if (lerAoCompletarDesenho) controladorAudio?.falar(questao.hanzi, tradicionalAtivo)
                    aoResponder(acertou, "Erros de traçado: $totalErros")
                },
            )
        }
        variante.startsWith("ordenacao") || variante == "fonetica_fila_pinyin" -> {
            atividadeOrdenacaoPecas(
                questao = questao,
                respondida = sessao.respondida,
                controladorAudio = controladorAudio,
                tradicionalAtivo = tradicionalAtivo,
                aoResponder = aoResponder,
            )
        }
        questao.modo == "pronuncia" -> {
            atividadePronuncia(
                questao = questao,
                respondida = sessao.respondida,
                controladorAudio = controladorAudio,
                tradicionalAtivo = tradicionalAtivo,
                aoResponder = aoResponder,
            )
        }
        variante.startsWith("compreensao") -> {
            atividadeCompreensao(
                questao = questao,
                respondida = sessao.respondida,
                aoResponder = aoResponder,
            )
        }
        else -> {
            atividadeMultiplaEscolha(
                questao = questao,
                respondida = sessao.respondida,
                controladorAudio = controladorAudio,
                tradicionalAtivo = tradicionalAtivo,
                aoResponder = aoResponder,
            )
        }
    }
}


@Composable
private fun cabecalhoPalavraQuestao(
    questao: QuestaoRevisao,
    exibirHanzi: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (exibirHanzi && questao.hanzi.isNotBlank()) {
            Text(
                text = questao.hanzi,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (questao.pinyin.isNotBlank()) {
            Text(
                text = questao.pinyin,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.coresHanzi.pinyin,
            )
        }
        if (questao.definicao.isNotBlank()) {
            Text(
                text = questao.definicao,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@Composable
private fun atividadeMultiplaEscolha(
    questao: QuestaoRevisao,
    respondida: Boolean,
    controladorAudio: ControladorAudio?,
    tradicionalAtivo: Boolean,
    aoResponder: (Boolean, String) -> Unit,
) {
    val variante = questao.variante.lowercase()
    val ehImagemParaSig = variante == "imagem_para_significado"
    val ehSigParaImagem = variante == "significado_para_imagem"
    val ehFoneticaComAudio = questao.modo == "fonetica"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ehImagemParaSig) {
            imagemAssetHanzi(palavra = questao.hanzi, modifier = Modifier.size(160.dp))
        } else if (questao.fraseLacuna.isNotBlank()) {
            Text(questao.fraseLacuna, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (questao.fraseTraducao.isNotBlank() && variante == "traducao_contexto") {
                Text("Escolha a tradução correspondente:", style = MaterialTheme.typography.bodyMedium)
            } else if (questao.fraseTraducao.isNotBlank()) {
                Text(
                    questao.fraseTraducao,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (variante.startsWith("significado_para_hanzi") || ehSigParaImagem) {
            Text(
                text = questao.definicao,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Text(
                text = questao.hanzi,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        if (ehFoneticaComAudio) {
            val textoFala = questao.fraseOriginal.ifBlank { questao.hanzi }
            OutlinedButton(
                onClick = { controladorAudio?.falar(textoFala, tradicionalAtivo) },
                enabled = controladorAudio?.ttsDisponivel() == true,
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ouvir pronúncia")
            }
        }

        questao.opcoes.forEach { opcao ->
            cartaoOpcaoRevisao(
                opcao = opcao,
                exibirImagem = ehSigParaImagem,
                respondida = respondida,
                onClick = {
                    if (!respondida) {
                        aoResponder(opcao.correta, "")
                    }
                },
            )
        }
    }
}


@Composable
private fun cartaoOpcaoRevisao(
    opcao: OpcaoRevisao,
    exibirImagem: Boolean,
    respondida: Boolean,
    onClick: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val corBorda = when {
        respondida && opcao.correta -> cores.sucesso
        else -> cores.borda
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !respondida, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = cores.cartao,
        border = BorderStroke(if (respondida && opcao.correta) 2.dp else 1.dp, corBorda),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (exibirImagem) {
                imagemAssetHanzi(palavra = opcao.hanzi, modifier = Modifier.size(56.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                val textoPrincipal = opcao.definicao.ifBlank { opcao.hanzi }
                Text(
                    text = textoPrincipal,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (opcao.pinyin.isNotBlank() && opcao.definicao.isNotBlank()) {
                    Text(
                        text = opcao.pinyin,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cores.pinyin,
                    )
                }
            }
            if (respondida && opcao.correta) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = cores.sucesso)
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun atividadeOrdenacaoPecas(
    questao: QuestaoRevisao,
    respondida: Boolean,
    controladorAudio: ControladorAudio?,
    tradicionalAtivo: Boolean,
    aoResponder: (Boolean, String) -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val escolhidas = remember(questao) { mutableStateListOf<String>() }
    val disponiveis = remember(questao) {
        val base = questao.elementosOrdenacao.map { it.texto }.ifEmpty { questao.pecasEsperadas }
        base.shuffled()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (questao.fraseTraducao.isNotBlank()) {
            Text(
                text = questao.fraseTraducao,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (questao.variante.lowercase() == "fonetica_fila_pinyin" && controladorAudio?.ttsDisponivel() == true) {
            OutlinedButton(onClick = { controladorAudio.falar(questao.fraseOriginal, tradicionalAtivo) }) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ouvir frase")
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = cores.cartao,
            border = BorderStroke(1.dp, cores.borda),
        ) {
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (escolhidas.isEmpty()) {
                    Text(
                        text = "Toque nos blocos abaixo na ordem correta",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    escolhidas.forEachIndexed { idx, peca ->
                        OutlinedButton(
                            onClick = { if (!respondida) escolhidas.removeAt(idx) },
                        ) {
                            Text(peca)
                        }
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            disponiveis.forEach { peca ->
                val jaUsada = escolhidas.count { it == peca } >= disponiveis.count { it == peca }
                OutlinedButton(
                    onClick = { if (!respondida && !jaUsada) escolhidas += peca },
                    enabled = !respondida && !jaUsada,
                ) {
                    Text(peca)
                }
            }
        }

        if (!respondida) {
            Button(
                onClick = {
                    val esperado = questao.pecasEsperadas
                    val acertou = escolhidas.toList() == esperado
                    aoResponder(acertou, "Esperado: ${esperado.joinToString(" ")}")
                },
                enabled = escolhidas.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Confirmar ordem")
            }
        }
    }
}


@Composable
private fun atividadeCompreensao(
    questao: QuestaoRevisao,
    respondida: Boolean,
    aoResponder: (Boolean, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.coresHanzi.cartao,
            border = BorderStroke(1.dp, MaterialTheme.coresHanzi.borda),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(questao.fraseOriginal, style = MaterialTheme.typography.bodyLarge)
                if (questao.contextoTraduzido.isNotBlank()) {
                    Text(
                        questao.contextoTraduzido,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = questao.perguntaCompreensao,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (questao.perguntaTraduzida.isNotBlank()) {
            Text(
                text = questao.perguntaTraduzida,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        questao.opcoes.forEachIndexed { idx, opcao ->
            cartaoOpcaoRevisao(
                opcao = opcao.copy(correta = opcao.correta || idx == questao.indiceRespostaCorreta),
                exibirImagem = false,
                respondida = respondida,
                onClick = {
                    if (!respondida) {
                        val acertou = opcao.correta || idx == questao.indiceRespostaCorreta
                        aoResponder(acertou, "")
                    }
                },
            )
        }
    }
}


@Composable
private fun atividadePronuncia(
    questao: QuestaoRevisao,
    respondida: Boolean,
    controladorAudio: ControladorAudio?,
    tradicionalAtivo: Boolean,
    aoResponder: (Boolean, String) -> Unit,
) {
    val contexto = LocalContext.current
    val cores = MaterialTheme.coresHanzi
    var escutando by remember(questao) { mutableStateOf(false) }
    var transcricao by remember(questao) { mutableStateOf("") }
    var erroAudio by remember(questao) { mutableStateOf<String?>(null) }

    val iniciarEscuta = {
        erroAudio = null
        escutando = true
        controladorAudio?.escutar(
            onParcial = { parcial -> transcricao = parcial },
            onResultado = { finalTexto ->
                escutando = false
                transcricao = finalTexto
                val alvo = questao.fraseOriginal.ifBlank { questao.hanzi }
                val acertou = finalTexto.contains(alvo) || alvo.contains(finalTexto)
                aoResponder(acertou, "Reconhecido: $finalTexto")
            },
            onErro = { msg ->
                escutando = false
                erroAudio = msg
            },
        )
    }

    val launcherPermissao = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { concedida ->
        if (concedida) {
            iniciarEscuta()
        } else {
            erroAudio = "Permissão de microfone negada."
        }
    }

    val alvoTexto = questao.fraseOriginal.ifBlank { questao.hanzi }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(alvoTexto, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        if (questao.pinyin.isNotBlank()) {
            Text(questao.pinyin, style = MaterialTheme.typography.titleMedium, color = cores.pinyin)
        }
        if (questao.definicao.isNotBlank()) {
            Text(questao.definicao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { controladorAudio?.falar(alvoTexto, tradicionalAtivo) },
                enabled = controladorAudio?.ttsDisponivel() == true,
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ouvir")
            }

            Button(
                onClick = {
                    if (escutando) {
                        controladorAudio?.pararEscuta()
                        escutando = false
                        return@Button
                    }
                    val temPermissao = ContextCompat.checkSelfPermission(
                        contexto,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (temPermissao) {
                        iniciarEscuta()
                    } else {
                        launcherPermissao.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                enabled = !respondida && controladorAudio?.sttDisponivel() == true,
            ) {
                Icon(
                    imageVector = if (escutando) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (escutando) "Parar" else "Falar")
            }
        }

        if (transcricao.isNotBlank()) {
            Text("Fala capturada: $transcricao", style = MaterialTheme.typography.bodyMedium)
        }
        if (!erroAudio.isNullOrBlank()) {
            Text(erroAudio!!, style = MaterialTheme.typography.bodyMedium, color = cores.perigo)
        }
    }
}


@Composable
private fun imagemAssetHanzi(
    palavra: String,
    modifier: Modifier = Modifier,
) {
    val contexto = LocalContext.current
    val bitmap = remember(palavra) {
        runCatching {
            contexto.assets.open("imagens_hanzi/$palavra.png").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = palavra,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Text(
            text = palavra,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}


@Composable
private fun telaPlacarFinal(
    sessao: EstadoSessaoRevisao,
    aoMarcarAprendida: (String) -> Unit,
    aoVoltar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Sessão concluída!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Acertos: ${sessao.acertos}  •  Erros: ${sessao.erros}",
            style = MaterialTheme.typography.titleMedium,
            color = cores.sucesso,
        )

        if (sessao.sugestoesAprendido.isNotEmpty()) {
            Text(
                text = "Palavras prontas para marcar como Aprendidas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            sessao.sugestoesAprendido.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cores.cartao,
                    border = BorderStroke(1.dp, cores.borda),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.hanzi} (${item.pinyin})", fontWeight = FontWeight.Bold)
                            Text(item.significado, style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = { aoMarcarAprendida(item.hanzi) }) {
                            Text("Aprendida")
                        }
                    }
                }
            }
        }

        Button(
            onClick = aoVoltar,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Voltar para Revisão")
        }
    }
}
