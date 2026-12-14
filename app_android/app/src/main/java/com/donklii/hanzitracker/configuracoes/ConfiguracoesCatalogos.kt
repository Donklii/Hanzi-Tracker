package com.donklii.hanzitracker.configuracoes

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.donklii.hanzitracker.dados.modelos.Config
import kotlin.math.roundToInt

const val CONFIANCA_OCR_MIN = 0.1
const val CONFIANCA_OCR_MAX = 1.0
const val QUESTOES_REVISAO_MIN = 8
const val QUESTOES_REVISAO_MAX = 50
const val TAMANHO_FOCO_MIN = 1
const val TAMANHO_FOCO_MAX = 30
const val COTA_TRADUCAO_MIN = 10.0
const val COTA_TRADUCAO_MAX = 100.0
const val LIMITE_GEMINI_FLASH_PADRAO = 1500
const val LIMITE_GEMINI_PRO_PADRAO = 50
const val CHAVE_ARMAZENAMENTO_BANCO = "banco"

private const val PREFS_TEMA_ARQUIVO = "hanzi_tracker_preferencias_ui"
private const val PREFS_CHAVE_TEMA = "tema_aplicativo"

enum class TemaAplicativo(val codigo: String, val rotulo: String) {
    SISTEMA("sistema", "Seguir sistema"),
    CLARO("claro", "Claro"),
    ESCURO("escuro", "Escuro"),
}

enum class SecaoConfiguracao(val rotulo: String) {
    TODAS("Todas"),
    GERAL("Geral"),
    OCR_OVERLAY("OCR & Overlay"),
    REVISAO_ESTUDO("Revisão"),
    TRADUCAO_GEMINI("Tradução & IA"),
    ARMAZENAMENTO("Nuvem & Dados"),
    INFO("Info"),
}

data class OpcaoSelecao(
    val valor: String,
    val rotulo: String,
)

data class ModoRevisaoInfo(
    val chave: String,
    val titulo: String,
    val descricao: String,
)

data class SubAtividadeInfo(
    val chave: String,
    val titulo: String,
    val descricao: String,
    val dificuldade: String,
)

val OPCOES_IDIOMA_TRADUCAO = listOf(
    OpcaoSelecao("pt-BR", "Português (Brasil)"),
    OpcaoSelecao("en", "English"),
    OpcaoSelecao("es", "Espanhol"),
)

val OPCOES_TIPO_HANZI = listOf(
    OpcaoSelecao("ambos", "Ambos"),
    OpcaoSelecao("tradicional", "Tradicional"),
    OpcaoSelecao("simplificado", "Simplificado"),
)

val OPCOES_MODELO_GEMINI = listOf(
    OpcaoSelecao("gemini-2.5-flash", "Gemini 2.5 Flash (Cota alta)"),
    OpcaoSelecao("gemini-2.0-flash", "Gemini 2.0 Flash (Rápido)"),
    OpcaoSelecao("gemini-2.0-pro", "Gemini 2.0 Pro (Avançado)"),
    OpcaoSelecao("gemini-1.5-flash", "Gemini 1.5 Flash (Legado)"),
    OpcaoSelecao("gemini-1.5-pro", "Gemini 1.5 Pro (Legado)"),
)

val MODOS_REVISAO_CATALOGO = listOf(
    ModoRevisaoInfo("significado", "Significado", "Ligue o Hanzi ao seu significado e vice-versa."),
    ModoRevisaoInfo("fonetica", "Fonética", "Ligue o som e o pinyin ao caractere."),
    ModoRevisaoInfo("desenho", "Desenho", "Pratique traços, componentes e escrita de memória."),
    ModoRevisaoInfo("contexto", "Contexto", "Complete lacunas, ordene e interprete frases."),
    ModoRevisaoInfo("pronuncia", "Pronúncia", "Fale palavras e frases no microfone."),
)

val SUB_ATIVIDADES_POR_MODO: Map<String, List<SubAtividadeInfo>> = mapOf(
    "significado" to listOf(
        SubAtividadeInfo("hanzi_para_significado", "Hanzi para Significado", "Escolha o significado correto para o Hanzi exibido.", "Iniciante"),
        SubAtividadeInfo("significado_para_hanzi", "Significado para Hanzi", "Escolha o Hanzi correto para a definição exibida.", "Iniciante"),
        SubAtividadeInfo("hanzi_frase_para_significado", "Frase Hanzi para Significado", "Identifique o significado usando o contexto da frase.", "Introdução"),
        SubAtividadeInfo("significado_para_hanzi_conhecido", "Significado para Hanzi Conhecido", "Associe a definição a caracteres já praticados.", "Introdução"),
        SubAtividadeInfo("imagem_para_significado", "Imagem para Significado", "Identifique o significado correspondente à imagem.", "Introdução"),
        SubAtividadeInfo("significado_para_imagem", "Significado para Imagem", "Escolha a imagem correspondente à definição.", "Introdução"),
        SubAtividadeInfo("quebracabeca_significado", "Quebra-Cabeça de Significado", "Relacione pares de Hanzis e significados.", "Intermediário"),
        SubAtividadeInfo("quebracabeca_trio", "Quebra-Cabeça Trio", "Combine trios de Hanzi, Pinyin e Significado.", "Avançado"),
    ),
    "fonetica" to listOf(
        SubAtividadeInfo("audio_para_hanzi", "Áudio para Hanzi", "Escute a pronúncia e selecione o Hanzi correto.", "Introdução"),
        SubAtividadeInfo("hanzi_para_audio", "Hanzi para Áudio", "Veja o Hanzi e selecione o áudio correspondente.", "Iniciante"),
        SubAtividadeInfo("hanzi_para_pinyin", "Hanzi para Pinyin", "Selecione o Pinyin com os tons corretos.", "Introdução"),
        SubAtividadeInfo("fonetica_palavra_pinyin", "Pinyin da Palavra", "Escolha o Pinyin correto para a palavra.", "Iniciante"),
        SubAtividadeInfo("fonetica_frase", "Fila Fonética com Frase", "Escute a frase completa e identifique os caracteres.", "Avançado"),
        SubAtividadeInfo("fonetica_traducao", "Fonética com Tradução", "Relacione a pronúncia à tradução contextual.", "Intermediário"),
        SubAtividadeInfo("fonetica_fila_pinyin", "Fila de Pinyin", "Monte a sequência de sílabas em Pinyin da frase.", "Intermediário"),
        SubAtividadeInfo("quebracabeca_fonetica", "Quebra-Cabeça Fonético", "Ligue sons e tons aos caracteres no tabuleiro.", "Avançado"),
        SubAtividadeInfo("quebracabeca_trio", "Quebra-Cabeça Trio", "Combine trios de Hanzi, Pinyin e Significado.", "Avançado"),
    ),
    "desenho" to listOf(
        SubAtividadeInfo("desenho_guiado", "Desenho Guiado", "Pratique a escrita seguindo o contorno dos traços.", "Introdução"),
        SubAtividadeInfo("desenho_memoria", "Desenho de Memória", "Desenhe o Hanzi sem contorno de fundo.", "Intermediário"),
        SubAtividadeInfo("desenho_montagem", "Montagem de Traços", "Posicione os componentes do Hanzi.", "Iniciante"),
        SubAtividadeInfo("desenho_componente", "Redesenho de Radical", "Desenhe componentes e radicais da decomposição.", "Iniciante"),
        SubAtividadeInfo("desenho_contexto", "Desenho em Contexto", "Escreva de memória o Hanzi que completa a frase.", "Avançado"),
    ),
    "contexto" to listOf(
        SubAtividadeInfo("contexto", "Completar Lacuna", "Escolha o Hanzi adequado para completar a frase.", "Iniciante"),
        SubAtividadeInfo("traducao_contexto", "Tradução de Contexto", "Identifique a tradução correta da frase no contexto.", "Intermediário"),
        SubAtividadeInfo("ordenacao", "Ordenação de Hanzi", "Organize os blocos de caracteres na ordem da frase.", "Avançado"),
        SubAtividadeInfo("ordenacao_traducao", "Ordenação da Tradução", "Organize os blocos da tradução em ordem coerente.", "Intermediário"),
        SubAtividadeInfo("compreensao", "Compreensão de Leitura", "Responda perguntas com base em texto em chinês.", "Avançado"),
        SubAtividadeInfo("compreensao_traduzida", "Compreensão Guiada", "Responda perguntas com auxílio de tradução.", "Iniciante"),
        SubAtividadeInfo("resposta_dialogo", "Resposta de Diálogo", "Escolha a melhor resposta para completar o diálogo.", "Avançado"),
    ),
    "pronuncia" to listOf(
        SubAtividadeInfo("pronuncia_tipo", "Pronúncia por Tipo", "Fale palavras e caracteres isolados no microfone.", "Iniciante"),
        SubAtividadeInfo("pronuncia_sequencia", "Sequência Verbal", "Pronuncie sequências de caracteres em voz alta.", "Intermediário"),
        SubAtividadeInfo("pronuncia_frase", "Leitura de Frase Inteira", "Leia a frase inteira em chinês no microfone.", "Intermediário"),
        SubAtividadeInfo("pronuncia_baralho", "Baralho de Dicção", "Pratique dicção e tons com cartas de fala.", "Avançado"),
    ),
)

val CORES_CATEGORIA_ARMAZENAMENTO = listOf(
    Color(0xFF64B5F6),
    Color(0xFF81C784),
    Color(0xFFFFB74D),
    Color(0xFFBA68C8),
    Color(0xFFF06292),
    Color(0xFF4DB6AC),
)



// ----- Preservação de Campos Desktop -----
fun PreservarCamposDesktopEhNormalizar(
    base: Config,
    editada: Config,
): Config {
    val confiancaArredondada = (editada.confiancaMinimaOcr
        .coerceIn(CONFIANCA_OCR_MIN, CONFIANCA_OCR_MAX) * 20.0)
        .roundToInt() / 20.0

    return base.copy(
        idiomaTraducao = editada.idiomaTraducao.ifBlank { base.idiomaTraducao },
        tipoHanziExibicao = editada.tipoHanziExibicao.ifBlank { base.tipoHanziExibicao },
        tipoHanziGerado = editada.tipoHanziGerado.ifBlank { base.tipoHanziGerado },
        restringirHanziDesenho = editada.restringirHanziDesenho,
        confiancaMinimaOcr = confiancaArredondada,
        destacarEstudoTela = editada.destacarEstudoTela,
        destacarEstudoParcialTela = editada.destacarEstudoParcialTela,
        priorizarEstudoRevisao = editada.priorizarEstudoRevisao,
        tamanhoFocoRevisao = editada.tamanhoFocoRevisao.coerceIn(TAMANHO_FOCO_MIN, TAMANHO_FOCO_MAX),
        tamanhoFocoAutomatico = editada.tamanhoFocoAutomatico,
        sonsRevisao = editada.sonsRevisao,
        modosRevisaoGeralDesativados = editada.modosRevisaoGeralDesativados.distinct(),
        atividadesDesativadas = editada.atividadesDesativadas.distinct(),
        revisaoFiltroTema = editada.revisaoFiltroTema,
        revisaoFiltroDificuldade = editada.revisaoFiltroDificuldade,
        revisaoQuantidadeQuestoes = editada.revisaoQuantidadeQuestoes.coerceIn(
            QUESTOES_REVISAO_MIN,
            QUESTOES_REVISAO_MAX,
        ),
        revisarErradasAoFinal = editada.revisarErradasAoFinal,
        revisaoIaVibe = editada.revisaoIaVibe,
        mostrarSugestaoPalavrasVistas = editada.mostrarSugestaoPalavrasVistas,
        habilitarLeituraPinyin = editada.habilitarLeituraPinyin,
        lerPinyinAoAbrirPopup = editada.lerPinyinAoAbrirPopup,
        lerPinyinAoExpandirCard = editada.lerPinyinAoExpandirCard,
        lerPinyinAoCompletarDesenho = editada.lerPinyinAoCompletarDesenho,
        traducaoApiKey = editada.traducaoApiKey.trim(),
        traducaoAtiva = editada.traducaoAtiva,
        traducaoPausarPorCota = editada.traducaoPausarPorCota,
        traducaoLimiteCotaPercent = editada.traducaoLimiteCotaPercent.coerceIn(
            COTA_TRADUCAO_MIN,
            COTA_TRADUCAO_MAX,
        ),
        traducaoUsarCache = editada.traducaoUsarCache,
        geminiApiKey = editada.geminiApiKey.trim(),
        geminiAtivo = editada.geminiAtivo,
        geminiPopupResumo = editada.geminiPopupResumo,
        geminiPopupLinha = editada.geminiPopupLinha,
        geminiEnviarImagem = editada.geminiEnviarImagem,
        geminiPausarPorCota = editada.geminiPausarPorCota,
        geminiLimiteRequisicoesDia = editada.geminiLimiteRequisicoesDia.coerceAtLeast(1),
        geminiModelo = editada.geminiModelo.ifBlank { base.geminiModelo },
    )
}



// ----- Preferência Local de Tema -----
object PreferenciasTemaAndroid {

    fun Obter(contexto: Context): TemaAplicativo {
        val prefs = contexto.getSharedPreferences(PREFS_TEMA_ARQUIVO, Context.MODE_PRIVATE)
        val codigo = prefs.getString(PREFS_CHAVE_TEMA, TemaAplicativo.SISTEMA.codigo)
        return TemaAplicativo.entries.firstOrNull { it.codigo == codigo } ?: TemaAplicativo.SISTEMA
    }


    fun Salvar(contexto: Context, tema: TemaAplicativo) {
        val prefs = contexto.getSharedPreferences(PREFS_TEMA_ARQUIVO, Context.MODE_PRIVATE)
        prefs.edit().putString(PREFS_CHAVE_TEMA, tema.codigo).apply()
    }
}
