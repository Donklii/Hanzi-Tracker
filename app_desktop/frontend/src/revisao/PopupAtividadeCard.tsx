import { useState, useEffect, useCallback } from 'react';
import { t } from '../i18n/i18n';
import { revisao } from '../../wailsjs/go/models';
import { tocarSomAcerto, tocarSomErro } from '../comum/sons';

interface PopupAtividadeCardProps {
  questao: revisao.QuestaoRevisao | null;
  aberto: boolean;
  aoResponder: (acertou: boolean) => void;
  aoFechar: () => void;
  aoExpandir: () => void;
  sonsHabilitados?: boolean;
}

export function PopupAtividadeCard({
  questao,
  aberto,
  aoResponder,
  aoFechar,
  aoExpandir,
  sonsHabilitados = true,
}: PopupAtividadeCardProps) {
  const [opcaoSelecionada, setOpcaoSelecionada] = useState<number | null>(null);
  const [respondido, setRespondido] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  // Reseta estado quando uma nova questão chega
  useEffect(() => {
    setOpcaoSelecionada(null);
    setRespondido(false);
    setFeedback(null);
  }, [questao]);

  const tratarSelecao = useCallback(
    (indice: number) => {
      if (respondido || !questao || !questao.opcoes || !questao.opcoes[indice]) return;

      const opt = questao.opcoes[indice];
      const acertou = !!opt.correta;

      setOpcaoSelecionada(indice);
      setRespondido(true);

      if (acertou) {
        if (sonsHabilitados) tocarSomAcerto();
        setFeedback(t('Correto! Muito bem! 🔥'));
      } else {
        if (sonsHabilitados) tocarSomErro();
        setFeedback(t('Resposta incorreta. Veja a opção correta destacada.'));
      }

      // Notifica o backend para computar estatísticas
      aoResponder(acertou);

      // Fecha suavemente após 1.4 segundos para o usuário ver o feedback
      setTimeout(() => {
        aoFechar();
      }, 1400);
    },
    [respondido, questao, sonsHabilitados, aoResponder, aoFechar]
  );

  // Atalhos de teclado (1, 2, 3, 4, Esc)
  useEffect(() => {
    if (!aberto || respondido || !questao || !questao.opcoes) return;

    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        aoFechar();
        return;
      }
      const num = parseInt(e.key, 10);
      if (num >= 1 && num <= questao.opcoes.length) {
        tratarSelecao(num - 1);
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [aberto, respondido, questao, tratarSelecao, aoFechar]);

  if (!aberto || !questao) return null;

  const opcoes = questao.opcoes || [];

  return (
    <div
      className="popup-atividade-overlay"
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 99999,
        backgroundColor: 'rgba(0, 0, 0, 0.4)',
        backdropFilter: 'blur(8px)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '16px',
        animation: 'fadeIn 0.2s ease',
      }}
    >
      <div
        className="popup-atividade-card"
        style={{
          width: '100%',
          maxWidth: '430px',
          backgroundColor: 'var(--cor-fundo-painel, #171717)',
          border: '1.5px solid var(--cor-destaque, #6366f1)',
          borderRadius: '16px',
          boxShadow: '0 24px 48px rgba(0, 0, 0, 0.85), 0 0 0 1px rgba(99, 102, 241, 0.3)',
          padding: '20px',
          display: 'flex',
          flexDirection: 'column',
          position: 'relative',
          animation: 'slideUp 0.25s ease',
          fontFamily: 'var(--fonte-interface, system-ui, sans-serif)',
          color: 'var(--cor-texto-primario, #f3f4f6)',
        }}
        onClick={(e) => e.stopPropagation()}
      >
        {/* Cabeçalho */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '6px',
              backgroundColor: 'rgba(99, 102, 241, 0.15)',
              color: 'var(--cor-destaque, #6366f1)',
              padding: '4px 10px',
              borderRadius: '20px',
              fontSize: '12px',
              fontWeight: 600,
            }}
          >
            <span>🎯</span>
            <span>{t('Atividade Rápida')}</span>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <button
              type="button"
              onClick={aoExpandir}
              title={t('Abrir no aplicativo completo')}
              style={{
                background: 'none',
                border: 'none',
                color: 'var(--cor-texto-suave, #9ca3af)',
                cursor: 'pointer',
                fontSize: '16px',
                padding: '4px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                borderRadius: '6px',
              }}
            >
              ⤢
            </button>
            <button
              type="button"
              onClick={aoFechar}
              title={t('Fechar / Pular')}
              style={{
                background: 'none',
                border: 'none',
                color: 'var(--cor-texto-suave, #9ca3af)',
                cursor: 'pointer',
                fontSize: '18px',
                padding: '4px',
                lineHeight: 1,
              }}
            >
              ✕
            </button>
          </div>
        </div>

        {/* Hanzi e Pinyin centralizados */}
        <div style={{ textAlign: 'center', margin: '8px 0 16px 0' }}>
          {questao.pinyin && (
            <div style={{ fontSize: '18px', color: 'var(--cor-pinyin, #38bdf8)', fontWeight: 500, marginBottom: '6px' }}>
              {questao.pinyin}
            </div>
          )}
          <div
            style={{
              fontSize: '48px',
              fontFamily: 'var(--fonte-hanzi, "Noto Sans SC", sans-serif)',
              fontWeight: 'bold',
              lineHeight: 1.1,
              color: 'var(--cor-texto-primario, #f3f4f6)',
              textShadow: '0 2px 12px rgba(0, 0, 0, 0.5)',
            }}
          >
            {questao.hanzi}
          </div>
          {questao.modo === 'contexto' && questao.fraseLacuna && (
            <div
              style={{
                fontSize: '16px',
                color: 'var(--cor-texto-suave, #d1d5db)',
                marginTop: '10px',
                padding: '8px 12px',
                backgroundColor: 'rgba(255, 255, 255, 0.05)',
                borderRadius: '8px',
              }}
            >
              {questao.fraseLacuna}
            </div>
          )}
        </div>

        {/* Enunciado */}
        <div
          style={{
            fontSize: '13px',
            color: 'var(--cor-texto-suave, #9ca3af)',
            textAlign: 'center',
            marginBottom: '12px',
          }}
        >
          {questao.modo === 'fonetica'
            ? t('Qual é a pronúncia / pinyin correto?')
            : t('Qual é o significado correto?')}
        </div>

        {/* Lista de Opções */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', marginBottom: '14px' }}>
          {opcoes.map((opcao, idx) => {
            const ehSelecionada = opcaoSelecionada === idx;
            const ehCorreta = !!opcao.correta;

            let bgColor = 'var(--cor-fundo-secundario, #262626)';
            let borderColor = 'var(--cor-borda, #404040)';
            let textoCor = 'var(--cor-texto-primario, #f3f4f6)';

            if (respondido) {
              if (ehCorreta) {
                bgColor = 'rgba(34, 197, 94, 0.15)';
                borderColor = '#22c55e';
                textoCor = '#4ade80';
              } else if (ehSelecionada && !ehCorreta) {
                bgColor = 'rgba(239, 68, 68, 0.15)';
                borderColor = '#ef4444';
                textoCor = '#f87171';
              }
            }

            return (
              <button
                key={idx}
                type="button"
                disabled={respondido}
                onClick={() => tratarSelecao(idx)}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '10px',
                  padding: '11px 14px',
                  backgroundColor: bgColor,
                  border: `1.5px solid ${borderColor}`,
                  borderRadius: '10px',
                  cursor: respondido ? 'default' : 'pointer',
                  textAlign: 'left',
                  color: textoCor,
                  transition: 'all 0.18s ease',
                  fontSize: '14px',
                  fontWeight: ehSelecionada ? 600 : 400,
                }}
              >
                <span
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    width: '22px',
                    height: '22px',
                    borderRadius: '6px',
                    backgroundColor: 'rgba(255, 255, 255, 0.08)',
                    fontSize: '11px',
                    fontWeight: 'bold',
                    color: 'var(--cor-texto-suave, #9ca3af)',
                    flexShrink: 0,
                  }}
                >
                  {idx + 1}
                </span>
                <span style={{ flex: 1 }}>
                  {opcao.definicao || opcao.pinyin || opcao.hanzi}
                </span>
                {respondido && ehCorreta && (
                  <span style={{ color: '#22c55e', fontSize: '16px' }}>✓</span>
                )}
                {respondido && ehSelecionada && !ehCorreta && (
                  <span style={{ color: '#ef4444', fontSize: '16px' }}>✕</span>
                )}
              </button>
            );
          })}
        </div>

        {/* Feedback ou dica de atalho */}
        <div style={{ minHeight: '20px', textAlign: 'center' }}>
          {feedback ? (
            <div
              style={{
                fontSize: '13px',
                fontWeight: 600,
                color: feedback.includes('Correto') ? '#4ade80' : '#f87171',
                animation: 'fadeIn 0.2s ease',
              }}
            >
              {feedback}
            </div>
          ) : (
            <div style={{ fontSize: '11px', color: 'var(--cor-texto-suave, #6b7280)' }}>
              {t('Dica: você pode pressionar as teclas 1, 2, 3 ou 4 no teclado')}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
