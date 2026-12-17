import React from 'react';
import { LifeBuoy, Siren, Languages, Settings } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { ReadAloudButton } from './SpeechControls';

export const RolePicker: React.FC<{
  onChangeLanguage: () => void;
  onOpenSettings: () => void;
}> = ({ onChangeLanguage, onOpenSettings }) => {
  const { setRole, t } = useAstra();

  const speechText = `${t('who_are_you')}. ${t('role_citizen_title')}, ${t('role_citizen_sub')}. ${t('role_rescue_title')}, ${t('role_rescue_sub')}.`;

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 flex flex-col max-w-xl mx-auto">
      <div className="flex items-center justify-between gap-2 mb-6">
        <button
          type="button"
          onClick={onChangeLanguage}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100 shadow-xs"
        >
          <Languages className="h-5 w-5 text-sky-600" />
          <span>{t('change_language')}</span>
        </button>

        <div className="flex items-center gap-2">
          <ReadAloudButton text={speechText} />
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label={t('settings')}
            className="inline-flex items-center justify-center rounded-xl border border-slate-300 bg-white p-2.5 text-slate-700 hover:bg-slate-100 shadow-xs"
          >
            <Settings className="h-5 w-5" />
          </button>
        </div>
      </div>

      <div className="mb-6">
        <h1 className="text-3xl font-black text-slate-900">{t('who_are_you')}</h1>
        <p className="text-slate-600 mt-1 text-base">{t('app_name')} — {t('app_tagline')}</p>
      </div>

      <div className="flex flex-col gap-5 flex-1 justify-center">
        <button
          type="button"
          onClick={() => setRole('citizen')}
          className="hc-card group flex flex-col items-start gap-3 rounded-3xl border-3 border-red-500 bg-gradient-to-br from-red-600 to-red-700 p-6 text-left shadow-lg hover:from-red-500 hover:to-red-700 active:scale-[0.98] transition min-h-[170px]"
        >
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-white/20 border border-white/30">
            <LifeBuoy className="h-10 w-10 text-white" />
          </div>
          <div>
            <div className="text-2xl font-black text-white tracking-wide">
              {t('role_citizen_title')}
            </div>
            <div className="text-base font-medium text-red-50 mt-1">
              {t('role_citizen_sub')}
            </div>
          </div>
        </button>

        <button
          type="button"
          onClick={() => setRole('rescue')}
          className="hc-card group flex flex-col items-start gap-3 rounded-3xl border-3 border-sky-500 bg-white p-6 text-left shadow-md hover:bg-sky-50 active:scale-[0.98] transition min-h-[170px]"
        >
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-sky-100 border border-sky-300">
            <Siren className="h-10 w-10 text-sky-600" />
          </div>
          <div>
            <div className="text-2xl font-black text-slate-900 tracking-wide">
              {t('role_rescue_title')}
            </div>
            <div className="text-base font-medium text-slate-600 mt-1">
              {t('role_rescue_sub')}
            </div>
          </div>
        </button>
      </div>
    </div>
  );
};
