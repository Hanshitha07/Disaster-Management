import React from 'react';
import {
  X,
  Volume2,
  Eye,
  Type,
  WifiLow,
  BatteryCharging,
  ShieldCheck,
  Languages,
  UserCog,
  AlertTriangle,
} from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { saveCitizenProfile, signOutCurrentUser } from '../services/auth';
import { SUPPORTED_LANGUAGES, type TextSize } from '../types/astra';

export const SettingsModal: React.FC<{
  open: boolean;
  onClose: () => void;
  onOpenLanguagePicker: () => void;
}> = ({ open, onClose, onOpenLanguagePicker }) => {
  const {
    t,
    language,
    role,
    setRole,
    settings,
    updateSettings,
    isAiTranslated,
    usedFallbackEnglish,
    authUser,
    citizenProfile,
  } = useAstra();

  if (!open) return null;

  const currentLang = SUPPORTED_LANGUAGES.find((l) => l.code === language);

  const handleRoleSwitch = async () => {
    if (authUser && !authUser.isAnonymous && role === 'rescue') {
      await signOutCurrentUser();
    }
    setRole(null);
    onClose();
  };

  const handleStopLocationSharing = async () => {
    if (authUser && authUser.isAnonymous) {
      await saveCitizenProfile(authUser.uid, {
        language: language || 'en',
        locationSharingEnabled: false,
      });
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-slate-900/50 backdrop-blur-xs p-0 sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label={t('settings')}
    >
      <div className="w-full max-w-lg max-h-[92vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-white border border-slate-200 p-5 text-slate-900 shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 pb-3 mb-4">
          <h2 className="text-xl font-extrabold text-slate-900">{t('settings')}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label={t('cancel')}
            className="rounded-xl bg-slate-100 p-2 text-slate-600 hover:bg-slate-200"
          >
            <X className="h-6 w-6" />
          </button>
        </div>

        {(isAiTranslated || usedFallbackEnglish) && (
          <div className="mb-4 flex items-start gap-2.5 rounded-2xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
            <AlertTriangle className="h-5 w-5 shrink-0 text-amber-600" />
            <span>
              {usedFallbackEnglish ? t('gemini_missing_note') : t('verify_translation_note')}
            </span>
          </div>
        )}

        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => {
                onClose();
                onOpenLanguagePicker();
              }}
              className="flex flex-col items-start gap-1 rounded-2xl border border-slate-200 bg-slate-50 p-3.5 text-left hover:border-sky-400"
            >
              <div className="flex items-center gap-2 text-sky-600 text-xs font-bold uppercase">
                <Languages className="h-4 w-4" />
                <span>{t('change_language')}</span>
              </div>
              <div className="text-base font-bold text-slate-900">{currentLang?.nativeName || 'English'}</div>
            </button>

            <button
              type="button"
              onClick={handleRoleSwitch}
              className="flex flex-col items-start gap-1 rounded-2xl border border-slate-200 bg-slate-50 p-3.5 text-left hover:border-amber-400"
            >
              <div className="flex items-center gap-2 text-amber-600 text-xs font-bold uppercase">
                <UserCog className="h-4 w-4" />
                <span>{t('switch_role')}</span>
              </div>
              <div className="text-base font-bold capitalize text-slate-900">{role || '—'}</div>
            </button>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4 space-y-3">
            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <span className="flex items-center gap-2.5 font-semibold text-slate-800">
                <Volume2 className="h-5 w-5 text-sky-600" />
                {t('voice_readout')}
              </span>
              <input
                type="checkbox"
                checked={settings.voiceReadout}
                onChange={(e) => updateSettings({ voiceReadout: e.target.checked })}
                className="h-6 w-6 accent-sky-600"
              />
            </label>

            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <span className="flex items-center gap-2.5 font-semibold text-slate-800">
                <Volume2 className="h-5 w-5 text-emerald-600" />
                {t('voice_only_mode')}
              </span>
              <input
                type="checkbox"
                checked={settings.voiceOnlyMode}
                onChange={(e) => updateSettings({ voiceOnlyMode: e.target.checked })}
                className="h-6 w-6 accent-emerald-600"
              />
            </label>

            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <span className="flex items-center gap-2.5 font-semibold text-slate-800">
                <Eye className="h-5 w-5 text-amber-600" />
                {t('high_contrast')}
              </span>
              <input
                type="checkbox"
                checked={settings.highContrast}
                onChange={(e) => updateSettings({ highContrast: e.target.checked })}
                className="h-6 w-6 accent-amber-600"
              />
            </label>

            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <span className="flex items-center gap-2.5 font-semibold text-slate-800">
                <WifiLow className="h-5 w-5 text-amber-600" />
                {t('manual_weak_toggle')}
              </span>
              <input
                type="checkbox"
                checked={settings.dataSaverOverride}
                onChange={(e) => updateSettings({ dataSaverOverride: e.target.checked })}
                className="h-6 w-6 accent-amber-600"
              />
            </label>

            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <span className="flex items-center gap-2.5 font-semibold text-slate-800">
                <BatteryCharging className="h-5 w-5 text-emerald-600" />
                {t('low_power')}
              </span>
              <input
                type="checkbox"
                checked={settings.lowPowerMode}
                onChange={(e) => updateSettings({ lowPowerMode: e.target.checked })}
                className="h-6 w-6 accent-emerald-600"
              />
            </label>

            <div className="pt-2 border-t border-slate-200">
              <div className="flex items-center gap-2 font-semibold text-slate-800 mb-2">
                <Type className="h-5 w-5 text-sky-600" />
                <span>{t('text_size')}</span>
              </div>
              <div className="grid grid-cols-3 gap-2">
                {(['normal', 'large', 'xl'] as TextSize[]).map((sz) => (
                  <button
                    key={sz}
                    type="button"
                    onClick={() => updateSettings({ textSize: sz })}
                    className={`rounded-xl py-2 font-bold uppercase text-sm border ${
                      settings.textSize === sz
                        ? 'border-sky-600 bg-sky-600 text-white'
                        : 'border-slate-300 bg-white text-slate-700'
                    }`}
                  >
                    {sz}
                  </button>
                ))}
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4 space-y-2">
            <div className="flex items-center gap-2 font-bold text-emerald-700">
              <ShieldCheck className="h-5 w-5" />
              <span>{t('privacy_title')}</span>
            </div>
            <p className="text-xs text-slate-600 leading-relaxed">{t('privacy_desc')}</p>
            {authUser?.isAnonymous && (
              <div className="pt-1 flex items-center justify-between gap-2">
                <span className="text-xs text-slate-600">
                  Location sharing:{' '}
                  <strong className="text-slate-900">
                    {citizenProfile?.locationSharingEnabled === false ? 'Paused' : 'Active during SOS'}
                  </strong>
                </span>
                <button
                  type="button"
                  onClick={handleStopLocationSharing}
                  className="rounded-xl bg-red-600 hover:bg-red-700 px-3 py-1.5 text-xs font-bold text-white"
                >
                  {t('stop_location_sharing')}
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
