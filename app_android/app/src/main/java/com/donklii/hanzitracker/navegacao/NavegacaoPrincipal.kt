package com.donklii.hanzitracker.navegacao

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.busca.BuscaTela
import com.donklii.hanzitracker.busca.BuscaViewModel
import com.donklii.hanzitracker.busca.BuscaViewModelFactory
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.comum.EstadoOverlay
import com.donklii.hanzitracker.configuracoes.ConfiguracoesTela
import com.donklii.hanzitracker.configuracoes.ConfiguracoesViewModel
import com.donklii.hanzitracker.configuracoes.ConfiguracoesViewModelFactory
import com.donklii.hanzitracker.configuracoes.TemaAplicativo
import com.donklii.hanzitracker.descobrimento.DescobrimentoTela
import com.donklii.hanzitracker.descobrimento.DescobrimentoViewModel
import com.donklii.hanzitracker.descobrimento.DescobrimentoViewModelFactory
import com.donklii.hanzitracker.dicionario.DetalheHanziViewModel
import com.donklii.hanzitracker.dicionario.DetalheHanziViewModelFactory
import com.donklii.hanzitracker.dicionario.ModalDetalheHanzi
import com.donklii.hanzitracker.estudos.EstudosTela
import com.donklii.hanzitracker.estudos.EstudosViewModel
import com.donklii.hanzitracker.estudos.EstudosViewModelFactory
import com.donklii.hanzitracker.notasversao.NotasVersaoAutomaticoHost
import com.donklii.hanzitracker.revisao.RevisaoTela
import com.donklii.hanzitracker.revisao.RevisaoViewModel
import com.donklii.hanzitracker.revisao.RevisaoViewModelFactory
import com.donklii.hanzitracker.tema.coresHanzi
import kotlinx.coroutines.launch

@Composable
fun NavegacaoPrincipal(
    container: ContainerDependencias,
    controladorAudio: ControladorAudio,
    temaAtual: TemaAplicativo,
    aoAlterarTema: (TemaAplicativo) -> Unit,
    uriCompartilhada: Uri?,
    aoConsumirUriCompartilhada: () -> Unit,
    versaoApp: String,
    modifier: Modifier = Modifier,
) {
    val estadoNucleo by container.estadoNucleo.collectAsStateWithLifecycle()
    val escopo = rememberCoroutineScope()

    when (val estado = estadoNucleo) {
        is EstadoCarregamento.Carregando,
        is EstadoCarregamento.Vazio,
        -> {
            TelaCarregandoNucleo(modifier = modifier)
        }
        is EstadoCarregamento.Erro -> {
            TelaErroNucleo(
                mensagem = estado.mensagem,
                aoTentarNovamente = {
                    escopo.launch { runCatching { container.garantirNucleoIniciado() } }
                },
                modifier = modifier,
            )
        }
        is EstadoCarregamento.Sucesso -> {
            ConteudoPrincipalComAbas(
                container = container,
                controladorAudio = controladorAudio,
                temaAtual = temaAtual,
                aoAlterarTema = aoAlterarTema,
                uriCompartilhada = uriCompartilhada,
                aoConsumirUriCompartilhada = aoConsumirUriCompartilhada,
                versaoApp = versaoApp,
                modifier = modifier,
            )
        }
    }
}



// ----- Estados Iniciais do Núcleo -----
@Composable
private fun TelaCarregandoNucleo(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = "Preparando dicionário e banco local...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@Composable
private fun TelaErroNucleo(
    mensagem: String,
    aoTentarNovamente: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Text(
                text = "Não foi possível iniciar o núcleo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = mensagem,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.coresHanzi.perigo,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = aoTentarNovamente) {
                Text("Tentar novamente")
            }
        }
    }
}



// ----- Conteúdo Principal com Abas e Modais Globais -----
@Composable
private fun ConteudoPrincipalComAbas(
    container: ContainerDependencias,
    controladorAudio: ControladorAudio,
    temaAtual: TemaAplicativo,
    aoAlterarTema: (TemaAplicativo) -> Unit,
    uriCompartilhada: Uri?,
    aoConsumirUriCompartilhada: () -> Unit,
    versaoApp: String,
    modifier: Modifier = Modifier,
) {
    val contexto = LocalContext.current
    val navController = rememberNavController()
    val entradaAtual by navController.currentBackStackEntryAsState()
    val destinoAtual = entradaAtual?.destination

    val descobrimentoViewModel: DescobrimentoViewModel = viewModel(
        factory = DescobrimentoViewModelFactory(container),
    )
    val estudosViewModel: EstudosViewModel = viewModel(
        factory = EstudosViewModelFactory(container),
    )
    val revisaoViewModel: RevisaoViewModel = viewModel(
        factory = RevisaoViewModelFactory(container),
    )
    val buscaViewModel: BuscaViewModel = viewModel(
        factory = BuscaViewModelFactory(container),
    )
    val configuracoesViewModel: ConfiguracoesViewModel = viewModel(
        factory = ConfiguracoesViewModelFactory(
            container = container,
            temaInicial = temaAtual,
            aoAlterarTemaLocal = aoAlterarTema,
        ),
    )
    val detalheViewModel: DetalheHanziViewModel = viewModel(
        factory = DetalheHanziViewModelFactory(container),
    )

    val overlayFlow = container.controladorOverlay?.estadoCaptura
    val estadoOverlay = if (overlayFlow != null) {
        overlayFlow.collectAsStateWithLifecycle().value
    } else {
        EstadoOverlay.Inativo
    }

    LaunchedEffect(uriCompartilhada) {
        val uri = uriCompartilhada ?: return@LaunchedEffect

        navController.navigate(RotaAba.Descobrimento.rota) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        descobrimentoViewModel.ProcessarUri(contexto.contentResolver, uri)
        aoConsumirUriCompartilhada()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                RotaAba.entries.forEach { aba ->
                    val selecionada = destinoAtual?.hierarchy?.any { it.route == aba.rota } == true
                    NavigationBarItem(
                        selected = selecionada,
                        onClick = {
                            navController.navigate(aba.rota) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = iconeDaAba(aba),
                                contentDescription = aba.rotulo,
                            )
                        },
                        label = { Text(aba.rotulo) },
                    )
                }
            }
        },
    ) { preenchimentoInterno ->
        NavHost(
            navController = navController,
            startDestination = RotaAba.Descobrimento.rota,
            modifier = Modifier
                .fillMaxSize()
                .padding(preenchimentoInterno),
        ) {
            composable(RotaAba.Descobrimento.rota) {
                DescobrimentoTela(
                    viewModel = descobrimentoViewModel,
                    controladorAudio = controladorAudio,
                    controladorOverlay = container.controladorOverlay,
                    aoAbrirDetalhe = { hanzi -> container.navegadorDetalhe.abrirDetalhe(hanzi) },
                )
            }
            composable(RotaAba.Estudos.rota) {
                EstudosTela(
                    viewModel = estudosViewModel,
                    controladorAudio = controladorAudio,
                    aoAbrirDetalhe = { hanzi -> container.navegadorDetalhe.abrirDetalhe(hanzi) },
                )
            }
            composable(RotaAba.Revisao.rota) {
                RevisaoTela(
                    viewModel = revisaoViewModel,
                    controladorAudio = controladorAudio,
                )
            }
            composable(RotaAba.Busca.rota) {
                BuscaTela(
                    viewModel = buscaViewModel,
                    controladorAudio = controladorAudio,
                    aoAbrirDetalhe = { hanzi -> container.navegadorDetalhe.abrirDetalhe(hanzi) },
                )
            }
            composable(RotaAba.Configuracoes.rota) {
                ConfiguracoesTela(
                    viewModel = configuracoesViewModel,
                    estadoOverlay = estadoOverlay,
                    versaoApp = versaoApp,
                )
            }
        }
    }

    ModalDetalheHanzi(
        navegadorDetalhe = container.navegadorDetalhe,
        viewModel = detalheViewModel,
        controladorAudio = controladorAudio,
    )

    NotasVersaoAutomaticoHost(
        nucleoPonte = container.nucleoPonte,
        nucleoPronto = true,
    )
}


private fun iconeDaAba(aba: RotaAba): ImageVector =
    when (aba) {
        RotaAba.Descobrimento -> Icons.Filled.CameraAlt
        RotaAba.Estudos -> Icons.Filled.School
        RotaAba.Revisao -> Icons.Filled.Psychology
        RotaAba.Busca -> Icons.Filled.Search
        RotaAba.Configuracoes -> Icons.Filled.Settings
    }
