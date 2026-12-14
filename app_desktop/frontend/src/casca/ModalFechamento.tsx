import { useState } from 'react';
import { t } from '../i18n/i18n';

interface ModalFechamentoProps {
  aberto: boolean;
  aoFechar: () => void;
  aoMinimizarParaBandeja: (lembrar: boolean) => void;
  aoEncerrarDeVez: (lembrar: boolean) => void;
  ehWindows: boolean;
}

export function ModalFechamento({
  aberto,
  aoFechar,
  aoMinimizarParaBandeja,
  aoEncerrarDeVez,
  ehWindows,
}: ModalFechamentoProps) {
  const [lembrarEscolha, setLembrarEscolha] = useState(false);

  if (!aberto) return null;

  return (
    <div className="modal-overlay" onClick={aoFechar} style={{ zIndex: 10000 }}>
      <div
        className="modal-content"
        style={{
          maxWidth: '520px',
          width: '90%',
          padding: '28px',
          flexDirection: 'column',
          height: 'auto',
          borderRadius: '16px',
          backgroundColor: 'var(--cor-fundo-painel, #171717)',
          boxShadow: '0 20px 40px rgba(0, 0, 0, 0.7), 0 0 0 1px var(--cor-borda)',
        }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header" style={{ marginBottom: '8px' }}>
          <h2 style={{ fontSize: '20px', margin: 0, display: 'flex', alignItems: 'center', gap: '8px' }}>
            <span>🚪</span> {t('Fechar Hanzi Tracker')}
          </h2>
          <button className="modal-close" onClick={aoFechar}>×</button>
        </div>

        <p style={{ color: 'var(--cor-texto-suave)', fontSize: '14px', lineHeight: 1.5, margin: '0 0 20px 0' }}>
          {t('O que você gostaria de fazer ao fechar a janela do aplicativo?')}
        </p>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px', marginBottom: '20px' }}>
          {ehWindows && (
            <button
              type="button"
              onClick={() => aoMinimizarParaBandeja(lembrarEscolha)}
              style={{
                display: 'flex',
                alignItems: 'flex-start',
                gap: '14px',
                padding: '16px',
                backgroundColor: 'rgba(99, 102, 241, 0.08)',
                border: '1.5px solid var(--cor-destaque, #6366f1)',
                borderRadius: '12px',
                cursor: 'pointer',
                textAlign: 'left',
                color: 'var(--cor-texto-primario)',
                transition: 'all 0.2s ease',
              }}
            >
              <span style={{ fontSize: '26px', lineHeight: 1 }}>📥</span>
              <div style={{ flex: 1 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '4px' }}>
                  <strong style={{ fontSize: '15px', color: 'var(--cor-destaque, #6366f1)' }}>
                    {t('Minimizar para a Bandeja do Windows')}
                  </strong>
                  <span
                    style={{
                      fontSize: '11px',
                      backgroundColor: 'rgba(99, 102, 241, 0.2)',
                      color: 'var(--cor-destaque)',
                      padding: '2px 8px',
                      borderRadius: '10px',
                      fontWeight: 600,
                    }}
                  >
                    {t('Recomendado')}
                  </span>
                </div>
                <div style={{ fontSize: '13px', color: 'var(--cor-texto-suave)', lineHeight: 1.4 }}>
                  {t('Mantém o aplicativo ativo em segundo plano. Atalhos de OCR, vigia e pop-ups de atividade continuam funcionando.')}
                </div>
              </div>
            </button>
          )}

          <button
            type="button"
            onClick={() => aoEncerrarDeVez(lembrarEscolha)}
            style={{
              display: 'flex',
              alignItems: 'flex-start',
              gap: '14px',
              padding: '16px',
              backgroundColor: 'var(--cor-fundo-secundario, #262626)',
              border: '1.5px solid var(--cor-borda)',
              borderRadius: '12px',
              cursor: 'pointer',
              textAlign: 'left',
              color: 'var(--cor-texto-primario)',
              transition: 'all 0.2s ease',
            }}
          >
            <span style={{ fontSize: '26px', lineHeight: 1 }}>🛑</span>
            <div style={{ flex: 1 }}>
              <div style={{ marginBottom: '4px' }}>
                <strong style={{ fontSize: '15px' }}>{t('Encerrar de vez')}</strong>
              </div>
              <div style={{ fontSize: '13px', color: 'var(--cor-texto-suave)', lineHeight: 1.4 }}>
                {t('Encerra todos os processos em segundo plano e fecha o aplicativo por completo.')}
              </div>
            </div>
          </button>
        </div>

        <label
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '10px',
            fontSize: '13px',
            color: 'var(--cor-texto-suave)',
            cursor: 'pointer',
            marginBottom: '20px',
            userSelect: 'none',
          }}
        >
          <input
            type="checkbox"
            checked={lembrarEscolha}
            onChange={(e) => setLembrarEscolha(e.target.checked)}
            style={{ width: '16px', height: '16px', accentColor: 'var(--cor-destaque)' }}
          />
          <span>{t('Lembrar minha decisão (pode ser alterada nas Configurações)')}</span>
        </label>

        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px' }}>
          <button
            type="button"
            className="scan-btn"
            style={{ backgroundColor: 'var(--cor-fundo-secundario)', padding: '8px 18px' }}
            onClick={aoFechar}
          >
            {t('Cancelar')}
          </button>
        </div>
      </div>
    </div>
  );
}
