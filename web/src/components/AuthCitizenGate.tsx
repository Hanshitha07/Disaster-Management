import React, { useEffect, useState } from 'react';
import { Loader2, UserCheck, ShieldCheck, ArrowRight, ArrowLeft } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { ensureCitizenSignedIn, saveCitizenProfile } from '../services/auth';
import { ReadAloudButton, VoiceInputButton } from './SpeechControls';

export const AuthCitizenGate: React.FC = () => {
  const { authUser, language, citizenProfile, markCitizenOnboarded, setRole, t } = useAstra();
  const [signingIn, setSigningIn] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [ecName, setEcName] = useState('');
  const [ecPhone, setEcPhone] = useState('');

  useEffect(() => {
    if (citizenProfile) {
      setName((prev) => prev || citizenProfile.name || '');
      setPhone((prev) => prev || citizenProfile.phone || '');
      setEcName((prev) => prev || citizenProfile.emergencyContactName || '');
      setEcPhone((prev) => prev || citizenProfile.emergencyContactPhone || '');
    }
  }, [citizenProfile]);

  useEffect(() => {
    if (!authUser) {
      setSigningIn(true);
      ensureCitizenSignedIn()
        .catch((err) => {
          setError(err instanceof Error ? err.message : 'Anonymous sign-in failed.');
        })
        .finally(() => setSigningIn(false));
    }
  }, [authUser]);

  const handleSave = async (skip: boolean) => {
    setError(null);
    setSaving(true);
    try {
      const user = authUser || (await ensureCitizenSignedIn());
      const res = await saveCitizenProfile(user.uid, {
        name: skip ? '' : name.trim(),
        phone: skip ? '' : phone.trim(),
        emergencyContactName: skip ? '' : ecName.trim(),
        emergencyContactPhone: skip ? '' : ecPhone.trim(),
        language: language || 'en',
        locationSharingEnabled: true,
      });
      if (!res.savedToCloud && res.error) {
        try {
          sessionStorage.setItem('astra_cloud_perm_warning', res.error);
        } catch {
          // Ignore
        }
      } else {
        try {
          sessionStorage.removeItem('astra_cloud_perm_warning');
        } catch {
          // Ignore
        }
      }
      markCitizenOnboarded();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save profile.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 max-w-lg mx-auto flex flex-col">
      <div className="flex items-center justify-between gap-2 mb-5">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setRole(null)}
            aria-label={t('back')}
            className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-bold text-slate-700 hover:bg-slate-100"
          >
            <ArrowLeft className="h-4 w-4" />
            <span>{t('back')}</span>
          </button>
          <span className="inline-flex items-center gap-2 rounded-full bg-emerald-50 border border-emerald-300 px-3 py-1 text-xs font-bold text-emerald-700">
            <ShieldCheck className="h-4 w-4" />
            {signingIn ? 'Connecting...' : t('anonymous_active')}
          </span>
        </div>
        <ReadAloudButton text={`${t('citizen_setup_title')}. ${t('citizen_setup_sub')}`} />
      </div>

      <h1 className="text-2xl font-black text-slate-900">{t('citizen_setup_title')}</h1>
      <p className="text-sm text-slate-600 mt-1 mb-6">{t('citizen_setup_sub')}</p>

      {error && (
        <div className="mb-4 rounded-2xl border border-red-300 bg-red-50 p-3 text-sm text-red-800">
          {error}
        </div>
      )}

      <div className="space-y-4 flex-1">
        <div>
          <label className="block text-sm font-semibold text-slate-700 mb-1.5">
            {t('your_name')}
          </label>
          <div className="flex gap-2">
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('your_name')}
              className="flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
            />
            <VoiceInputButton compact onResult={(txt) => setName(txt)} />
          </div>
        </div>

        <div>
          <label className="block text-sm font-semibold text-slate-700 mb-1.5">
            {t('your_phone')}
          </label>
          <div className="flex gap-2">
            <input
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="+91..."
              className="flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
            />
            <VoiceInputButton compact onResult={(txt) => setPhone(txt)} />
          </div>
        </div>

        <div className="pt-2 border-t border-slate-200 space-y-4">
          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('emergency_contact_name')}
            </label>
            <div className="flex gap-2">
              <input
                type="text"
                value={ecName}
                onChange={(e) => setEcName(e.target.value)}
                placeholder={t('emergency_contact_name')}
                className="flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
              />
              <VoiceInputButton compact onResult={(txt) => setEcName(txt)} />
            </div>
          </div>

          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('emergency_contact_phone')}
            </label>
            <input
              type="tel"
              value={ecPhone}
              onChange={(e) => setEcPhone(e.target.value)}
              placeholder="+91..."
              className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
            />
          </div>
        </div>
      </div>

      <div className="mt-6 grid grid-cols-1 gap-3">
        <button
          type="button"
          disabled={saving || signingIn}
          onClick={() => handleSave(false)}
          className="flex items-center justify-center gap-2 rounded-2xl bg-red-600 hover:bg-red-700 py-4 text-lg font-extrabold text-white shadow-lg disabled:opacity-60"
        >
          {saving ? <Loader2 className="h-5 w-5 animate-spin" /> : <UserCheck className="h-5 w-5" />}
          <span>{t('save_and_enter')}</span>
        </button>

        <button
          type="button"
          disabled={saving || signingIn}
          onClick={() => handleSave(true)}
          className="flex items-center justify-center gap-2 rounded-2xl border border-slate-300 bg-white hover:bg-slate-100 py-3.5 text-base font-bold text-slate-700 disabled:opacity-60"
        >
          <span>{t('skip_and_enter')}</span>
          <ArrowRight className="h-5 w-5" />
        </button>
      </div>
    </div>
  );
};
