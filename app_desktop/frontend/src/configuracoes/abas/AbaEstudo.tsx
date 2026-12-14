// ----- Seção: Configurações — aba Estudo (revisão, destaques e tipo de hanzi) -----
import { config } from '../../../wailsjs/go/models';
import { SecaoDependente } from '../comum';
import { t } from '../../i18n/i18n';

interface AbaEstudoProps {
  termoBusca: string;
  configuracoesApp: config.Config;
  AtualizarConfiguracao: (key: keyof config.Config, value: any) => void;
}

export function AbaEstudo({ termoBusca, configuracoesApp, AtualizarConfiguracao }: AbaEstudoProps) {
  return (
    <>
      {termoBusca && <h3 className="settings-section-title" style={{ marginTop: '32px' }}>{t('Estudo')}</h3>}



      {(!termoBusca || "revisão sons efeitos sonoros acerto erro jingle".includes(termoBusca.toLowerCase())) && (
        <div className="form-group">
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
            <span>{t('Sons de acerto e erro nas revisões')}</span>
            <input
              type="checkbox"
              checked={configuracoesApp.sonsRevisao}
              onChange={e => AtualizarConfiguracao('sonsRevisao', e.target.checked)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
            {t('Jingles curtos de feedback ao responder (acerto, erro, sequência e fim de sessão), gerados pelo próprio app — não dependem do motor de voz.')}
          </small>
        </div>
      )}

      {(!termoBusca || "sugestao sugerir palavras vistas ocr pop-up popup baralho cartas balatro estudo".includes(termoBusca.toLowerCase())) && (
        <div className="form-group">
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
            <span>{t('Sugerir para estudo as palavras muito vistas pelo OCR')}</span>
            <input
              type="checkbox"
              checked={configuracoesApp.mostrarSugestaoPalavrasVistas ?? true}
              onChange={e => AtualizarConfiguracao('mostrarSugestaoPalavrasVistas', e.target.checked)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
            {t('Ao abrir as abas "Palavras Dessa Seção" e "Já Vistas", um pop-up em forma de baralho oferece as palavras que mais apareceram nos seus scans para você mover para "Em estudo".')}
          </small>
        </div>
      )}

      {(!termoBusca || "popup pop-up atividade atividades espontâneas espontaneo intervalo jogos tela cheia".includes(termoBusca.toLowerCase())) && (
        <div className="form-group" style={{ border: '1px solid var(--cor-borda)', borderRadius: '12px', padding: '16px', backgroundColor: 'rgba(255, 255, 255, 0.02)', marginBottom: '20px' }}>
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between', marginBottom: '8px' }}>
            <span style={{ fontWeight: 600, fontSize: '15px' }}>{t('Pop-up de Atividades Espontâneas')}</span>
            <input
              type="checkbox"
              checked={configuracoesApp.popupAtividadeAtivo ?? true}
              onChange={e => AtualizarConfiguracao('popupAtividadeAtivo', e.target.checked)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginBottom: '14px' }}>
            {t('Exibe esporadicamente um pop-up com uma única questão para praticar enquanto o aplicativo estiver aberto em segundo plano.')}
          </small>

          {(configuracoesApp.popupAtividadeAtivo ?? true) && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '14px', paddingTop: '10px', borderTop: '1px solid rgba(255, 255, 255, 0.08)' }}>
              <div>
                <label style={{ fontSize: '13px', marginBottom: '4px', display: 'block' }}>
                  {t('Modo da questão')}
                </label>
                <select
                  className="form-input"
                  value={configuracoesApp.popupAtividadeModo || 'significado'}
                  onChange={e => AtualizarConfiguracao('popupAtividadeModo', e.target.value)}
                >
                  <option value="significado">{t('Significado (Múltipla Escolha)')}</option>
                  <option value="fonetica">{t('Fonética / Pinyin')}</option>
                  <option value="geral">{t('Geral (Todos os modos)')}</option>
                </select>
              </div>

              <div style={{ display: 'flex', alignItems: 'center', gap: '16px', flexWrap: 'wrap' }}>
                <div style={{ flex: 1, minWidth: '180px' }}>
                  <label style={{ fontSize: '13px', marginBottom: '4px', display: 'block' }}>
                    {t('Intervalo Mínimo: ')} <strong>{configuracoesApp.popupAtividadeIntervaloMin || 15} min</strong>
                  </label>
                  <input
                    type="range"
                    min="5"
                    max="60"
                    step="5"
                    value={configuracoesApp.popupAtividadeIntervaloMin || 15}
                    onChange={e => {
                      const val = parseInt(e.target.value, 10);
                      AtualizarConfiguracao('popupAtividadeIntervaloMin', val);
                      if ((configuracoesApp.popupAtividadeIntervaloMax || 40) < val) {
                        AtualizarConfiguracao('popupAtividadeIntervaloMax', val + 10);
                      }
                    }}
                    style={{ width: '100%' }}
                  />
                </div>

                <div style={{ flex: 1, minWidth: '180px' }}>
                  <label style={{ fontSize: '13px', marginBottom: '4px', display: 'block' }}>
                    {t('Intervalo Máximo: ')} <strong>{configuracoesApp.popupAtividadeIntervaloMax || 40} min</strong>
                  </label>
                  <input
                    type="range"
                    min="10"
                    max="120"
                    step="5"
                    value={configuracoesApp.popupAtividadeIntervaloMax || 40}
                    onChange={e => {
                      const val = parseInt(e.target.value, 10);
                      const minVal = configuracoesApp.popupAtividadeIntervaloMin || 15;
                      AtualizarConfiguracao('popupAtividadeIntervaloMax', Math.max(val, minVal));
                    }}
                    style={{ width: '100%' }}
                  />
                </div>
              </div>

              <label style={{ display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer', marginTop: '4px' }}>
                <input
                  type="checkbox"
                  checked={configuracoesApp.popupAtividadeRespeitarJogos ?? true}
                  onChange={e => AtualizarConfiguracao('popupAtividadeRespeitarJogos', e.target.checked)}
                />
                <span style={{ fontSize: '13px' }}>
                  {t('Não exibir se houver jogos ou aplicações em tela cheia rodando')}
                </span>
              </label>

              <div style={{ marginTop: '6px' }}>
                <button
                  type="button"
                  className="scan-btn"
                  style={{
                    backgroundColor: 'var(--cor-fundo-secundario)',
                    border: '1px solid var(--cor-destaque)',
                    color: 'var(--cor-destaque)',
                    fontSize: '13px',
                    padding: '6px 14px',
                  }}
                  onClick={() => {
                    const fn = (window as any)?.go?.main?.App?.DispararPopupAtividade;
                    if (fn) fn();
                  }}
                >
                  ⚡ {t('Testar pop-up de atividade agora')}
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      {(!termoBusca || "estudando highlight azul destacar tela".includes(termoBusca.toLowerCase())) && (
        <div className="form-group">
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
            <span>{t('Destacar com um quadrado azul nativo os Hanzis recém-escaneados que já estão "Em Estudo"')}</span>
            <input
              type="checkbox"
              checked={configuracoesApp.destacarEstudoTela}
              onChange={e => AtualizarConfiguracao('destacarEstudoTela', e.target.checked)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
            {t('Eles serão destacados na tela logo após o escaneamento caso você permaneça na aba de Descobrimento ou de Palavras dessa Seção.')}
          </small>
        </div>
      )}

      {(!termoBusca || "estudando highlight amarelo destacar tela parcial".includes(termoBusca.toLowerCase())) && (
        <div className="form-group">
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
            <span>{t('Destacar com um quadrado amarelo Hanzis que estão "Em Estudo" quando aparecerem dentro de outras palavras')}</span>
            <input
              type="checkbox"
              checked={configuracoesApp.destacarEstudoParcialTela}
              onChange={e => AtualizarConfiguracao('destacarEstudoParcialTela', e.target.checked)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
            {t('Ex: se você está estudando o caractere "好", ele receberá um highlight amarelo dentro do card "你好".')}
          </small>
        </div>
      )}
      {(!termoBusca || "hanzi tradicional simplificado ambos tipo exibir cards".includes(termoBusca.toLowerCase())) && (
        <div className="form-group">
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
            <span>{t('Grafia de Hanzi preferida')}</span>
            <ToggleOpcoes
              opcoes={[
                { valor: 'ambos', rotulo: 'Ambos' },
                { valor: 'tradicional', rotulo: 'Tradicional' },
                { valor: 'simplificado', rotulo: 'Simplificado' }
              ]}
              valor={configuracoesApp.tipoHanziExibicao || 'simplificado'}
              onChange={v => AtualizarConfiguracao('tipoHanziExibicao', v)}
            />
          </label>
          <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
            {t('Define a grafia dos cards do OCR, do Descobrimento ao vivo e do conteúdo gerado na revisão. Suas listas de Estudos mostram cada palavra na grafia em que foi salva — as versões simplificada e tradicional convivem como itens separados. A busca global ignora este filtro.')}
          </small>
        </div>
      )}

      <SecaoDependente ativa={configuracoesApp.tipoHanziExibicao === 'ambos'}>
        {(!termoBusca || "hanzi tradicional simplificado ambos tipo gerar cards".includes(termoBusca.toLowerCase())) && (
          <div className="form-group">
            <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
              <span>{t('Tipo de Hanzi gerado pelo OCR')}</span>
              <ToggleOpcoes
                opcoes={[
                  { valor: 'ambos', rotulo: 'Ambos' },
                  { valor: 'tradicional', rotulo: 'Tradicional' },
                  { valor: 'simplificado', rotulo: 'Simplificado' }
                ]}
                valor={configuracoesApp.tipoHanziGerado || 'ambos'}
                onChange={v => AtualizarConfiguracao('tipoHanziGerado', v)}
              />
            </label>
            <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
              {t('Quando o OCR detectar texto, os cards gerados serão convertidos para o tipo escolhido caso a palavra possua a respectiva versão.')}
            </small>
          </div>
        )}
      </SecaoDependente>

      <SecaoDependente ativa={configuracoesApp.tipoHanziExibicao !== 'ambos'}>
        {(!termoBusca || "restringir busca pesquisa desenho hanzi".includes(termoBusca.toLowerCase())) && (
          <div className="form-group">
            <label style={{ display: 'flex', alignItems: 'center', gap: '8px', justifyContent: 'space-between' }}>
              <span>{t('Aplicar restrição de tipo na pesquisa por desenho')}</span>
              <input
                type="checkbox"
                checked={configuracoesApp.restringirHanziDesenho ?? true}
                onChange={e => AtualizarConfiguracao('restringirHanziDesenho', e.target.checked)}
              />
            </label>
            <small style={{ color: 'var(--cor-texto-suave)', display: 'block', marginTop: '6px', paddingLeft: '24px' }}>
              {t('Ao desenhar um Hanzi para pesquisar, exibir apenas resultados do tipo selecionado acima.')}
            </small>
          </div>
        )}
      </SecaoDependente>
    </>
  );
}

// ToggleOpcoes é o seletor segmentado (Ambos/Tradicional/Simplificado) usado só nesta aba.
function ToggleOpcoes({ opcoes, valor, onChange }: { opcoes: { valor: string, rotulo: string }[], valor: string, onChange: (v: string) => void }) {
  return (
    <div style={{ display: 'flex', backgroundColor: 'var(--cor-fundo-secundario)', borderRadius: '6px', padding: '2px', border: '1px solid var(--cor-borda)' }}>
      {opcoes.map(opcao => (
        <button
          key={opcao.valor}
          onClick={() => onChange(opcao.valor)}
          style={{
            flex: 1,
            padding: '6px 16px',
            border: 'none',
            borderRadius: '4px',
            backgroundColor: valor === opcao.valor ? 'var(--cor-destaque)' : 'transparent',
            color: valor === opcao.valor ? '#fff' : 'var(--cor-texto-suave)',
            cursor: 'pointer',
            fontWeight: valor === opcao.valor ? 'bold' : 'normal',
            transition: 'all 0.2s',
            fontSize: '13px'
          }}
        >
          {t(opcao.rotulo)}
        </button>
      ))}
    </div>
  );
}
