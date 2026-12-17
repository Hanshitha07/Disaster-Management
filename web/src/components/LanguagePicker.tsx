import React from 'react';
import { Globe, Sparkles, CheckCircle2 } from 'lucide-react';
import { SUPPORTED_LANGUAGES, type LanguageCode } from '../types/astra';
import { useAstra } from '../context/AstraContext';
import { ReadAloudButton } from './SpeechControls';

export const LanguagePicker: React.FC<{ onSelected: () => void }> = ({ onSelected }) => {
  const { language, setLanguage, t, speakScreen } = useAstra();

  const handleSelect = (code: LanguageCode) => {
    setLanguage(code);
    onSelected();
  };

  const screenPrompt = `${t('choose_language')}. ${t('language_hint')}`;

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 flex flex-col max-w-2xl mx-auto">
      <div className="flex items-center justify-between gap-3 mb-6">
        <div className="flex items-center gap-2.5">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-sky-100 border border-sky-300">
            <Globe className="h-6 w-6 text-sky-600" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold text-slate-900">{t('choose_language')}</h1>
            <p className="text-sm text-slate-600">{t('language_hint')}</p>
          </div>
        </div>
        <ReadAloudButton text={screenPrompt} />
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 flex-1">
        {SUPPORTED_LANGUAGES.map((lang) => {
          const active = language === lang.code;
          return (
            <button
              key={lang.code}
              type="button"
              onClick={() => {
                speakScreen(lang.nativeName);
                handleSelect(lang.code);
              }}
              className={`hc-card flex items-center justify-between rounded-2xl border-2 px-5 py-4 text-left transition active:scale-[0.98] shadow-xs ${
                active
                  ? 'border-amber-500 bg-amber-50 text-slate-900'
                  : 'border-slate-200 bg-white hover:border-sky-400 text-slate-900'
              }`}
            >
              <div>
                <div className="text-2xl font-bold leading-snug text-slate-900">{lang.nativeName}</div>
                <div className="text-sm text-slate-600 mt-0.5">{lang.englishName}</div>
              </div>
              <div className="flex items-center gap-2">
                {lang.isBundled ? (
                  <CheckCircle2 className="h-5 w-5 text-emerald-600" aria-label="Verified translation" />
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-700 border border-amber-300">
                    <Sparkles className="h-3.5 w-3.5" />
                    AI
                  </span>
                )}
              </div>
            </button>
          );
        })}
      </div>

      <p className="mt-5 text-xs text-slate-500 text-center">
        {t('verify_translation_note')}
      </p>
    </div>
  );
};
