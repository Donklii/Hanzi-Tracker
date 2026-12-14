package com.donklii.hanzitracker.configuracoes

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.comum.EstadoOverlay
import com.donklii.hanzitracker.dados.modelos.Config
import com.donklii.hanzitracker.dados.modelos.ItemArmazenamento
import com.donklii.hanzitracker.notasversao.NotasVersaoDialog
import com.donklii.hanzitracker.nuvem.DialogConflitoNuvem
import com.donklii.hanzitracker.nuvem.FormatarTamanhoBytes
import com.donklii.hanzitracker.nuvem.PainelDriveCard
import com.donklii.hanzitracker.tema.coresHanzi
import kotlin.math.roundToInt

// ----- Tela Principal de Configurações -----
@Composable
fun ConfiguracoesTela(
    viewModel: ConfiguracoesViewModel,
    estadoOverlay: EstadoOverlay = EstadoOverlay.Inativo,
    versaoApp: String = "1.0",
    modifier: Modifier = Modifier,
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var secaoSelecionada by remember { mutableStateOf(SecaoConfiguracao.TODAS) }

    DisposableEffect(lifecycleOwner) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                viewModel.AtualizarPermissaoOverlay()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observador)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observador) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        barraSecoes(
            selecionada = secaoSelecionada,
            aoSelecionar = { secaoSelecionada = it },
        )

        val carga = estado.estadoCarga
        if (carga is EstadoCarregamento.Carregando) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        if (carga is EstadoCarregamento.Erro) {
            painelErroCarga(
                mensagem = carga.mensagem,
                aoTentarNovamente = { viewModel.CarregarDadosIniciais() },
            )
            return@Column
        }

        val config = (carga as EstadoCarregamento.Sucesso).dados

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!estado.mensagemFeedback.isNullOrBlank() || !estado.erroOperacao.isNullOrBlank()) {
                item {
                    bannerFeedback(
                        mensagem = estado.mensagemFeedback,
                        erro = estado.erroOperacao,
                        aoFechar = { viewModel.LimparFeedback() },
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.GERAL) {
                item {
                    secaoGeral(
                        config = config,
                        temaApp = estado.temaApp,
                        aoAlterarTema = { viewModel.AlterarTema(it) },
                        aoAtualizarConfig = { transform -> viewModel.AtualizarConfig(transformar = transform) },
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.OCR_OVERLAY) {
                item {
                    secaoOcrOverlay(
                        config = config,
                        temPermissaoOverlay = estado.temPermissaoOverlay,
                        estadoOverlay = estadoOverlay,
                        aoAbrirPermissao = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${contexto.packageName}"),
                            )
                            contexto.startActivity(intent)
                        },
                        aoAlternarCaptura = { ativo -> viewModel.AlternarCapturaOverlay(ativo) },
                        aoAtualizarConfig = { transform -> viewModel.AtualizarConfig(transformar = transform) },
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.REVISAO_ESTUDO) {
                item {
                    secaoRevisao(
                        config = config,
                        aoAtualizarConfig = { transform -> viewModel.AtualizarConfig(transformar = transform) },
                        aoAlternarModo = { viewModel.AlternarModoRevisao(it) },
                        aoAlternarSubAtividade = { modo, sub -> viewModel.AlternarSubAtividade(modo, sub) },
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.TRADUCAO_GEMINI) {
                item {
                    secaoTraducaoEhIa(
                        config = config,
                        estado = estado,
                        aoAtualizarConfig = { transform -> viewModel.AtualizarConfig(transformar = transform) },
                        aoAlternarTraducao = { viewModel.AlternarTraducaoAtiva(it) },
                        aoAlternarGemini = { viewModel.AlternarGeminiAtivo(it) },
                        aoSelecionarModeloGemini = { viewModel.SelecionarModeloGemini(it) },
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.ARMAZENAMENTO) {
                item {
                    secaoNuvemEhArmazenamento(
                        estado = estado,
                        viewModel = viewModel,
                    )
                }
            }

            if (secaoSelecionada == SecaoConfiguracao.TODAS || secaoSelecionada == SecaoConfiguracao.INFO) {
                item {
                    secaoInfo(
                        versaoApp = versaoApp,
                        aoAbrirNotas = { viewModel.AbrirHistoricoNotasVersao() },
                    )
                }
            }
        }
    }

    DialogConflitoNuvem(
        aberto = estado.conflitoNuvemAberto,
        infoNuvem = estado.infoNuvem,
        ocupado = estado.nuvemOcupada,
        aoEscolher = { viewModel.ResolverConflitoNuvem(it) },
        aoFechar = { viewModel.FecharConflitoNuvem() },
    )

    confirmacaoLimpezaBancoDialog(
        item = estado.itemPendenteConfirmacao,
        aoConfirmar = { viewModel.ConfirmarLimpezaArmazenamento() },
        aoCancelar = { viewModel.CancelarLimpezaArmazenamento() },
    )

    NotasVersaoDialog(
        aberto = estado.historicoNotasAberto,
        titulo = "Histórico de novidades",
        notas = estado.notasHistorico,
        carregando = estado.carregandoNotas,
        erro = estado.erroNotas,
        textoBotaoFechar = "Fechar",
        aoFechar = { viewModel.FecharHistoricoNotasVersao() },
    )
}



// ----- Seções de Conteúdo -----
@Composable
private fun secaoGeral(
    config: Config,
    temaApp: TemaAplicativo,
    aoAlterarTema: (TemaAplicativo) -> Unit,
    aoAtualizarConfig: ((Config) -> Config) -> Unit,
) {
    cartaoSecao(
        titulo = "Geral",
        descricao = "Idioma das traduções, aparência e grafia preferida dos caracteres.",
    ) {
        rotuloCampo("Tema do aplicativo")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TemaAplicativo.entries.forEach { opcao ->
                FilterChip(
                    selected = temaApp == opcao,
                    onClick = { aoAlterarTema(opcao) },
                    label = { Text(opcao.rotulo) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        rotuloCampo("Idioma de definições e frases")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OPCOES_IDIOMA_TRADUCAO.forEach { opcao ->
                FilterChip(
                    selected = config.idiomaTraducao == opcao.valor,
                    onClick = { aoAtualizarConfig { it.copy(idiomaTraducao = opcao.valor) } },
                    label = { Text(opcao.rotulo) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        rotuloCampo("Grafia exibida (Dicionário e Revisão)")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OPCOES_TIPO_HANZI.forEach { opcao ->
                FilterChip(
                    selected = config.tipoHanziExibicao == opcao.valor,
                    onClick = { aoAtualizarConfig { it.copy(tipoHanziExibicao = opcao.valor) } },
                    label = { Text(opcao.rotulo) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        rotuloCampo("Grafia gerada no OCR")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OPCOES_TIPO_HANZI.forEach { opcao ->
                FilterChip(
                    selected = config.tipoHanziGerado == opcao.valor,
                    onClick = { aoAtualizarConfig { it.copy(tipoHanziGerado = opcao.valor) } },
                    label = { Text(opcao.rotulo) },
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        linhaInterruptor(
            titulo = "Restringir escrita pela grafia exibida",
            subtitulo = "Alinha busca por desenho e atividades à grafia selecionada.",
            marcado = config.restringirHanziDesenho,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(restringirHanziDesenho = novo) } },
        )
        linhaInterruptor(
            titulo = "Sugerir palavras mais vistas no OCR",
            subtitulo = "Mostra recomendações de estudo com base nas capturas recentes.",
            marcado = config.mostrarSugestaoPalavrasVistas,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(mostrarSugestaoPalavrasVistas = novo) } },
        )
    }
}


@Composable
private fun secaoOcrOverlay(
    config: Config,
    temPermissaoOverlay: Boolean,
    estadoOverlay: EstadoOverlay,
    aoAbrirPermissao: () -> Unit,
    aoAlternarCaptura: (Boolean) -> Unit,
    aoAtualizarConfig: ((Config) -> Config) -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val overlayAtivo = estadoOverlay is EstadoOverlay.Ativo || estadoOverlay is EstadoOverlay.Escaneando

    cartaoSecao(
        titulo = "OCR & Overlay (ML Kit)",
        descricao = "Motor offline Google ML Kit Chinese e captura de tela flutuante.",
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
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
                    Text(
                        text = if (temPermissaoOverlay) "Permissão de sobreposição concedida" else "Permissão de sobreposição pendente",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (temPermissaoOverlay) cores.sucesso else cores.alerta,
                    )
                    Text(
                        text = if (temPermissaoOverlay) "Pronto para exibir destaques sobre outros apps." else "Necessária para a bolha e pop-ups sobre outros apps.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (temPermissaoOverlay) {
                    OutlinedButton(onClick = { aoAlternarCaptura(overlayAtivo) }) {
                        Text(if (overlayAtivo) "Parar" else "Iniciar")
                    }
                } else {
                    Button(onClick = aoAbrirPermissao) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Permitir")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        val pctConfianca = (config.confiancaMinimaOcr * 100).roundToInt()
        rotuloCampo("Confiança mínima do OCR: $pctConfianca%")
        Slider(
            value = config.confiancaMinimaOcr.toFloat().coerceIn(CONFIANCA_OCR_MIN.toFloat(), CONFIANCA_OCR_MAX.toFloat()),
            onValueChange = { valor ->
                aoAtualizarConfig { it.copy(confiancaMinimaOcr = valor.toDouble()) }
            },
            valueRange = CONFIANCA_OCR_MIN.toFloat()..CONFIANCA_OCR_MAX.toFloat(),
            steps = 17,
        )

        linhaInterruptor(
            titulo = "Destacar palavras em estudo na tela",
            subtitulo = "Desenha moldura de destaque nos caracteres em estudo.",
            marcado = config.destacarEstudoTela,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(destacarEstudoTela = novo) } },
        )
        linhaInterruptor(
            titulo = "Destacar caracteres parciais",
            subtitulo = "Realça palavras compostas que contêm hanzi em estudo.",
            marcado = config.destacarEstudoParcialTela,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(destacarEstudoParcialTela = novo) } },
        )
    }
}


@Composable
private fun secaoRevisao(
    config: Config,
    aoAtualizarConfig: ((Config) -> Config) -> Unit,
    aoAlternarModo: (String) -> Unit,
    aoAlternarSubAtividade: (String, String) -> Unit,
) {
    var mostrarSubAtividades by remember { mutableStateOf(false) }

    cartaoSecao(
        titulo = "Revisão & Estudo",
        descricao = "Quantidade de questões, grupo de foco e modos ativos na revisão geral.",
    ) {
        rotuloCampo("Questões por sessão: ${config.revisaoQuantidadeQuestoes}")
        Slider(
            value = config.revisaoQuantidadeQuestoes.toFloat().coerceIn(QUESTOES_REVISAO_MIN.toFloat(), QUESTOES_REVISAO_MAX.toFloat()),
            onValueChange = { valor ->
                aoAtualizarConfig { it.copy(revisaoQuantidadeQuestoes = valor.roundToInt()) }
            },
            valueRange = QUESTOES_REVISAO_MIN.toFloat()..QUESTOES_REVISAO_MAX.toFloat(),
        )

        linhaInterruptor(
            titulo = "Priorizar grupo de foco na revisão",
            subtitulo = "Dá prioridade às palavras selecionadas no grupo de foco.",
            marcado = config.priorizarEstudoRevisao,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(priorizarEstudoRevisao = novo) } },
        )
        linhaInterruptor(
            titulo = "Tamanho do foco automático",
            subtitulo = "Ajusta automaticamente o tamanho do grupo de foco.",
            marcado = config.tamanhoFocoAutomatico,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(tamanhoFocoAutomatico = novo) } },
        )

        if (!config.tamanhoFocoAutomatico) {
            rotuloCampo("Tamanho manual do foco: ${config.tamanhoFocoRevisao}")
            Slider(
                value = config.tamanhoFocoRevisao.toFloat().coerceIn(TAMANHO_FOCO_MIN.toFloat(), TAMANHO_FOCO_MAX.toFloat()),
                onValueChange = { valor ->
                    aoAtualizarConfig { it.copy(tamanhoFocoRevisao = valor.roundToInt()) }
                },
                valueRange = TAMANHO_FOCO_MIN.toFloat()..TAMANHO_FOCO_MAX.toFloat(),
            )
        }

        linhaInterruptor(
            titulo = "Revisar questões erradas ao final",
            subtitulo = "Cria rodada extra de recuperação antes de finalizar a sessão.",
            marcado = config.revisarErradasAoFinal,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(revisarErradasAoFinal = novo) } },
        )
        linhaInterruptor(
            titulo = "Leitura automática ao completar desenho",
            subtitulo = "Pronuncia o caractere via TTS ao concluir os traços.",
            marcado = config.lerPinyinAoCompletarDesenho,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(lerPinyinAoCompletarDesenho = novo) } },
        )

        Spacer(modifier = Modifier.height(8.dp))
        rotuloCampo("Modos da Revisão Geral")
        MODOS_REVISAO_CATALOGO.forEach { modo ->
            val ativo = modo.chave !in config.modosRevisaoGeralDesativados
            linhaInterruptor(
                titulo = modo.titulo,
                subtitulo = modo.descricao,
                marcado = ativo,
                aoMudar = { aoAlternarModo(modo.chave) },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = { mostrarSubAtividades = !mostrarSubAtividades },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (mostrarSubAtividades) "Ocultar sub-atividades" else "Personalizar sub-atividades")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (mostrarSubAtividades) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
            )
        }

        if (mostrarSubAtividades) {
            Spacer(modifier = Modifier.height(8.dp))
            MODOS_REVISAO_CATALOGO.forEach { modo ->
                val subs = SUB_ATIVIDADES_POR_MODO[modo.chave].orEmpty()
                if (subs.isNotEmpty()) {
                    Text(
                        text = modo.titulo,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    subs.forEach { sub ->
                        val subAtiva = sub.chave !in config.atividadesDesativadas
                        linhaInterruptor(
                            titulo = "${sub.titulo} (${sub.dificuldade})",
                            subtitulo = sub.descricao,
                            marcado = subAtiva,
                            aoMudar = { aoAlternarSubAtividade(modo.chave, sub.chave) },
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun secaoTraducaoEhIa(
    config: Config,
    estado: ConfiguracoesUiState,
    aoAtualizarConfig: ((Config) -> Config) -> Unit,
    aoAlternarTraducao: (Boolean) -> Unit,
    aoAlternarGemini: (Boolean) -> Unit,
    aoSelecionarModeloGemini: (String) -> Unit,
) {
    cartaoSecao(
        titulo = "Tradução & Gemini IA",
        descricao = "Chaves de API, cotas e provedor de tradução contextual.",
    ) {
        linhaInterruptor(
            titulo = "Ativar Google Translate",
            subtitulo = "Traduz linhas inteiras do OCR fora do dicionário.",
            marcado = config.traducaoAtiva,
            aoMudar = aoAlternarTraducao,
        )

        campoChaveApi(
            rotulo = "Chave API Google Translate",
            valor = config.traducaoApiKey,
            aoMudar = { nova -> aoAtualizarConfig { it.copy(traducaoApiKey = nova) } },
        )

        estado.cotaTraducao?.let { cota ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cota mensal (${cota.anoMes}): ${cota.caracteresUsados} / ${cota.cotaTotal} caracteres (${cota.percentual.roundToInt()}%)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { (cota.percentual / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }

        linhaInterruptor(
            titulo = "Usar cache local de traduções",
            subtitulo = "Evita gastar cota em frases repetidas.",
            marcado = config.traducaoUsarCache,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(traducaoUsarCache = novo) } },
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.coresHanzi.borda)

        linhaInterruptor(
            titulo = "Ativar Gemini IA",
            subtitulo = "Gera frases, compreensão e resumos de tela.",
            marcado = config.geminiAtivo,
            aoMudar = aoAlternarGemini,
        )

        campoChaveApi(
            rotulo = "Chave API Gemini",
            valor = config.geminiApiKey,
            aoMudar = { nova -> aoAtualizarConfig { it.copy(geminiApiKey = nova) } },
        )

        Spacer(modifier = Modifier.height(8.dp))
        rotuloCampo("Modelo Gemini")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OPCOES_MODELO_GEMINI.forEach { modelo ->
                FilterChip(
                    selected = config.geminiModelo == modelo.valor,
                    onClick = { aoSelecionarModeloGemini(modelo.valor) },
                    label = { Text(modelo.rotulo) },
                )
            }
        }

        estado.cotaGemini?.let { cota ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Uso diário Gemini (${cota.data}): ${cota.requisicoesUsadas} / ${config.geminiLimiteRequisicoesDia} requisições",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        linhaInterruptor(
            titulo = "Enviar imagem capturada no resumo Gemini",
            subtitulo = "Inclui a captura para contextualizar o resumo da tela.",
            marcado = config.geminiEnviarImagem,
            aoMudar = { novo -> aoAtualizarConfig { it.copy(geminiEnviarImagem = novo) } },
        )
    }
}


@Composable
private fun secaoNuvemEhArmazenamento(
    estado: ConfiguracoesUiState,
    viewModel: ConfiguracoesViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PainelDriveCard(
            infoNuvem = estado.infoNuvem,
            ocupado = estado.nuvemOcupada,
            aoConectar = { viewModel.ConectarNuvem() },
            aoSincronizar = { viewModel.SincronizarNuvem() },
            aoDesconectar = { viewModel.DesconectarNuvem() },
            aoAbrirConflito = { viewModel.AbrirConflitoNuvem() },
        )

        cartaoSecao(
            titulo = "Armazenamento local",
            descricao = "Espaço ocupado pelo banco de vocabulário, caches e logs.",
        ) {
            if (estado.carregandoArmazenamento) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                return@cartaoSecao
            }

            if (!estado.erroArmazenamento.isNullOrBlank()) {
                Text(
                    text = estado.erroArmazenamento,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.coresHanzi.perigo,
                )
                return@cartaoSecao
            }

            if (estado.itensArmazenamento.isEmpty()) {
                Text(
                    text = "Nenhum dado armazenado ainda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@cartaoSecao
            }

            estado.itensArmazenamento.forEachIndexed { idx, item ->
                val corIndicador = CORES_CATEGORIA_ARMAZENAMENTO[idx % CORES_CATEGORIA_ARMAZENAMENTO.size]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(corIndicador),
                        )
                        Column {
                            Text(
                                text = "${item.rotulo} — ${FormatarTamanhoBytes(item.bytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = item.descricao,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (item.limpavel && item.bytes > 0L) {
                        IconButton(
                            onClick = { viewModel.SolicitarLimpezaArmazenamento(item) },
                            enabled = !estado.armazenamentoOcupado,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Limpar ${item.rotulo}",
                                tint = if (item.perigoso) MaterialTheme.coresHanzi.perigo else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun secaoInfo(
    versaoApp: String,
    aoAbrirNotas: () -> Unit,
) {
    cartaoSecao(
        titulo = "Sobre o Hanzi Tracker",
        descricao = "Versão instalada e histórico de atualizações.",
    ) {
        Text(
            text = "Versão Android: $versaoApp",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(onClick = aoAbrirNotas) {
            Icon(Icons.Rounded.NewReleases, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Notas de versão / Novidades")
        }
    }
}



// ----- Componentes Auxiliares -----
@Composable
private fun barraSecoes(
    selecionada: SecaoConfiguracao,
    aoSelecionar: (SecaoConfiguracao) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SecaoConfiguracao.entries.forEach { secao ->
            FilterChip(
                selected = selecionada == secao,
                onClick = { aoSelecionar(secao) },
                label = { Text(secao.rotulo) },
            )
        }
    }
}


@Composable
private fun cartaoSecao(
    titulo: String,
    descricao: String,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cores.cartao,
        border = BorderStroke(1.dp, cores.borda),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = descricao,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            conteudo()
        }
    }
}


@Composable
private fun linhaInterruptor(
    titulo: String,
    subtitulo: String,
    marcado: Boolean,
    aoMudar: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { aoMudar(!marcado) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = marcado, onCheckedChange = aoMudar)
    }
}


@Composable
private fun campoChaveApi(
    rotulo: String,
    valor: String,
    aoMudar: (String) -> Unit,
) {
    var visivel by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = valor,
        onValueChange = aoMudar,
        label = { Text(rotulo) },
        singleLine = true,
        visualTransformation = if (visivel) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visivel = !visivel }) {
                Icon(
                    imageVector = if (visivel) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visivel) "Ocultar" else "Mostrar",
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}


@Composable
private fun rotuloCampo(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}


@Composable
private fun bannerFeedback(
    mensagem: String?,
    erro: String?,
    aoFechar: () -> Unit,
) {
    val cores = MaterialTheme.coresHanzi
    val ehErro = !erro.isNullOrBlank()
    val texto = erro ?: mensagem ?: return
    val cor = if (ehErro) cores.perigo else cores.sucesso

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, cor.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = texto,
                style = MaterialTheme.typography.bodyMedium,
                color = cor,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = aoFechar) {
                Text("OK")
            }
        }
    }
}


@Composable
private fun painelErroCarga(
    mensagem: String,
    aoTentarNovamente: () -> Unit,
) {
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
            Text(
                text = mensagem,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.coresHanzi.perigo,
            )
            Button(onClick = aoTentarNovamente) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tentar novamente")
            }
        }
    }
}


@Composable
private fun confirmacaoLimpezaBancoDialog(
    item: ItemArmazenamento?,
    aoConfirmar: () -> Unit,
    aoCancelar: () -> Unit,
) {
    if (item == null) return

    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Confirmar limpeza de ${item.rotulo}") },
        text = {
            Text(
                text = "Esta ação apagará permanentemente os dados de '${item.rotulo}' (${FormatarTamanhoBytes(item.bytes)}). Deseja continuar?",
            )
        },
        confirmButton = {
            Button(
                onClick = aoConfirmar,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.coresHanzi.perigo),
            ) {
                Text("Apagar")
            }
        },
        dismissButton = {
            TextButton(onClick = aoCancelar) {
                Text("Cancelar")
            }
        },
    )
}
