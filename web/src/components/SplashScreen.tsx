import React, { useEffect } from 'react';
import { ShieldAlert, ArrowRight } from 'lucide-react';
import { useAstra } from '../context/AstraContext';

export const SplashScreen: React.FC<{ onContinue: () => void }> = ({ onContinue }) => {
  const { t } = useAstra();

  useEffect(() => {
    const timer = window.setTimeout(onContinue, 1600);
    return () => window.clearTimeout(timer);
  }, [onContinue]);

  return (
    <div className="min-h-screen flex flex-col items-center justify-center bg-white px-6 text-center">
      <div className="relative mb-8 flex h-32 w-32 items-center justify-center rounded-full bg-red-50 border-2 border-red-500 animate-sos-pulse">
        <ShieldAlert className="h-16 w-16 text-red-600" strokeWidth={2.2} />
      </div>

      <h1 className="text-5xl font-black tracking-wider text-slate-900 mb-3">
        {t('app_name')}
      </h1>
      <p className="text-xl font-semibold text-amber-600 mb-3">
        {t('app_tagline')}
      </p>
      <p className="max-w-sm text-base text-slate-600 mb-10">
        {t('splash_subtitle')}
      </p>

      <button
        type="button"
        onClick={onContinue}
        className="inline-flex items-center gap-3 rounded-2xl bg-red-600 px-8 py-4 text-lg font-bold text-white shadow-lg hover:bg-red-700 active:scale-95 transition"
      >
        <span>{t('continue')}</span>
        <ArrowRight className="h-6 w-6" />
      </button>
    </div>
  );
};
