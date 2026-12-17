import React, { useEffect, useState } from 'react';
import { Loader2, Shield, Siren, KeyRound, ArrowLeft } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import {
  listExistingTeams,
  registerRescueMember,
  signInRescueMember,
} from '../services/auth';
import type {
  CoverageArea,
  RescueTeamProfile,
  RescueTeamType,
  TeamCapability,
} from '../types/astra';
import { CoverageAreaPicker } from './CoverageAreaPicker';
import { ReadAloudButton } from './SpeechControls';

const TEAM_TYPES: RescueTeamType[] = [
  'NDRF',
  'SDRF',
  'fire',
  'medical',
  'police',
  'NGO',
  'volunteer',
];

const CAPABILITIES: TeamCapability[] = ['rescue', 'medical', 'food', 'boats', 'shelter'];

export const AuthRescueGate: React.FC = () => {
  const { setRole, t } = useAstra();
  const [tab, setTab] = useState<'login' | 'signup'>('login');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [accessCode, setAccessCode] = useState('');

  const [existingTeams, setExistingTeams] = useState<RescueTeamProfile[]>([]);
  const [joinExistingId, setJoinExistingId] = useState('');

  const [teamName, setTeamName] = useState('');
  const [teamType, setTeamType] = useState<RescueTeamType>('NDRF');
  const [area, setArea] = useState<CoverageArea>({
    name: '',
    center: { lat: 17.385, lng: 78.4867 },
    radiusKm: 15,
    polygon: [],
  });
  const [contactNumbers, setContactNumbers] = useState('');
  const [helplineSms, setHelplineSms] = useState('');
  const [capabilities, setCapabilities] = useState<TeamCapability[]>(['rescue']);
  const [personnelCount, setPersonnelCount] = useState(8);

  useEffect(() => {
    if (tab === 'signup') {
      listExistingTeams()
        .then(setExistingTeams)
        .catch(() => {});
    }
  }, [tab]);

  const toggleCapability = (cap: TeamCapability) => {
    setCapabilities((prev) =>
      prev.includes(cap) ? prev.filter((c) => c !== cap) : [...prev, cap]
    );
  };

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await signInRescueMember(email, password);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign in failed.');
    } finally {
      setLoading(false);
    }
  };

  const handleSignup = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!joinExistingId && !area.name.trim()) {
      setError('Please enter a coverage area name.');
      return;
    }
    setLoading(true);
    try {
      await registerRescueMember({
        email,
        password,
        displayName,
        accessCode,
        existingTeamId: joinExistingId || undefined,
        teamName,
        teamType,
        area,
        contactNumbers: contactNumbers
          .split(',')
          .map((s) => s.trim())
          .filter(Boolean),
        helplineSmsNumber: helplineSms,
        capabilities,
        personnelCount,
      });
    } catch (err) {
      const code = err instanceof Error ? err.message : '';
      if (code === 'MISSING_TEAM_ACCESS_CODE') {
        setError(t('team_access_missing_env'));
      } else if (code === 'INVALID_ACCESS_CODE') {
        setError(t('invalid_access_code'));
      } else {
        setError(code || 'Registration failed.');
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 max-w-2xl mx-auto">
      <div className="flex items-center justify-between gap-2 mb-5">
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={() => setRole(null)}
            aria-label={t('back')}
            className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-bold text-slate-700 hover:bg-slate-100"
          >
            <ArrowLeft className="h-4 w-4" />
            <span>{t('back')}</span>
          </button>
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-sky-100 border border-sky-300">
            <Siren className="h-6 w-6 text-sky-600" />
          </div>
          <h1 className="text-xl sm:text-2xl font-black text-slate-900">{t('rescue_auth_title')}</h1>
        </div>
        <ReadAloudButton text={t('rescue_auth_title')} />
      </div>

      <div className="grid grid-cols-2 gap-2 rounded-2xl bg-slate-200/80 p-1.5 border border-slate-300 mb-6">
        <button
          type="button"
          onClick={() => setTab('login')}
          className={`rounded-xl py-3 font-bold text-sm transition ${
            tab === 'login' ? 'bg-sky-600 text-white shadow-xs' : 'text-slate-700 hover:text-slate-900'
          }`}
        >
          {t('rescue_login_tab')}
        </button>
        <button
          type="button"
          onClick={() => setTab('signup')}
          className={`rounded-xl py-3 font-bold text-sm transition ${
            tab === 'signup' ? 'bg-sky-600 text-white shadow-xs' : 'text-slate-700 hover:text-slate-900'
          }`}
        >
          {t('rescue_signup_tab')}
        </button>
      </div>

      {error && (
        <div className="mb-4 rounded-2xl border border-red-300 bg-red-50 p-3.5 text-sm text-red-800">
          {error}
        </div>
      )}

      {tab === 'login' ? (
        <form onSubmit={handleLogin} className="space-y-4 bg-white border border-slate-200 rounded-3xl p-5 shadow-xs">
          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('email')}
            </label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('password')}
            </label>
            <input
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-sky-500 focus:outline-none"
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full flex items-center justify-center gap-2 rounded-2xl bg-sky-600 hover:bg-sky-700 py-4 text-lg font-extrabold text-white disabled:opacity-60"
          >
            {loading ? <Loader2 className="h-5 w-5 animate-spin" /> : <Shield className="h-5 w-5" />}
            <span>{t('sign_in_btn')}</span>
          </button>
        </form>
      ) : (
        <form onSubmit={handleSignup} className="space-y-4 pb-10">
          <div className="rounded-2xl border border-amber-300 bg-amber-50 p-4">
            <label className="flex items-center gap-2 text-sm font-bold text-amber-900 mb-1.5">
              <KeyRound className="h-4 w-4 text-amber-600" />
              <span>{t('team_access_code')}</span>
            </label>
            <input
              type="password"
              required
              value={accessCode}
              onChange={(e) => setAccessCode(e.target.value)}
              placeholder={t('team_access_code_hint')}
              className="w-full rounded-xl border border-amber-300 bg-white px-4 py-3 text-base text-slate-900 focus:border-amber-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                {t('display_name')}
              </label>
              <input
                type="text"
                required
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900 focus:border-sky-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                {t('email')}
              </label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900 focus:border-sky-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('password')}
            </label>
            <input
              type="password"
              required
              minLength={6}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900 focus:border-sky-500 focus:outline-none"
            />
          </div>

          {existingTeams.length > 0 && (
            <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2">
              <label className="block text-sm font-semibold text-slate-700">
                Join existing team (optional)
              </label>
              <select
                value={joinExistingId}
                onChange={(e) => setJoinExistingId(e.target.value)}
                className="w-full rounded-xl border border-slate-300 bg-white px-3 py-3 text-slate-900"
              >
                <option value="">Create a new rescue team</option>
                {existingTeams.map((tm) => (
                  <option key={tm.id} value={tm.id}>
                    {tm.teamName} ({tm.teamType}) — {tm.area.name}
                  </option>
                ))}
              </select>
              {joinExistingId && (
                <p className="text-xs text-slate-600">
                  New members join as Field Responders. A team admin can change their role later.
                </p>
              )}
            </div>
          )}

          {!joinExistingId && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                    {t('team_name')}
                  </label>
                  <input
                    type="text"
                    required
                    value={teamName}
                    onChange={(e) => setTeamName(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                  />
                </div>
                <div>
                  <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                    {t('team_type')}
                  </label>
                  <select
                    value={teamType}
                    onChange={(e) => setTeamType(e.target.value as RescueTeamType)}
                    className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                  >
                    {TEAM_TYPES.map((tp) => (
                      <option key={tp} value={tp}>
                        {tp}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                  {t('coverage_area_name')}
                </label>
                <input
                  type="text"
                  required
                  value={area.name}
                  onChange={(e) => setArea({ ...area, name: e.target.value })}
                  placeholder="e.g. Vijayawada Rural / East Mandal"
                  className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                />
              </div>

              <div>
                <label className="block text-sm font-semibold text-slate-700 mb-1">
                  {t('coverage_radius_km')}: {area.radiusKm} km
                </label>
                <input
                  type="range"
                  min={2}
                  max={100}
                  value={area.radiusKm}
                  onChange={(e) => setArea({ ...area, radiusKm: Number(e.target.value) })}
                  className="w-full accent-sky-600"
                />
              </div>

              <CoverageAreaPicker
                value={area}
                onChange={setArea}
                hint={t('tap_map_coverage')}
              />

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                    {t('contact_numbers')}
                  </label>
                  <input
                    type="text"
                    required
                    value={contactNumbers}
                    onChange={(e) => setContactNumbers(e.target.value)}
                    placeholder="+91..., +91..."
                    className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                  />
                </div>
                <div>
                  <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                    {t('helpline_sms_number')}
                  </label>
                  <input
                    type="tel"
                    value={helplineSms}
                    onChange={(e) => setHelplineSms(e.target.value)}
                    placeholder="+91..."
                    className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                  />
                </div>
              </div>

              <div>
                <label className="block text-sm font-semibold text-slate-700 mb-2">
                  {t('capabilities')}
                </label>
                <div className="flex flex-wrap gap-2">
                  {CAPABILITIES.map((cap) => {
                    const active = capabilities.includes(cap);
                    return (
                      <button
                        key={cap}
                        type="button"
                        onClick={() => toggleCapability(cap)}
                        className={`rounded-xl border px-3.5 py-2 text-sm font-bold transition ${
                          active
                            ? 'border-sky-600 bg-sky-600 text-white'
                            : 'border-slate-300 bg-white text-slate-700'
                        }`}
                      >
                        {t(`cap_${cap}` as 'cap_rescue')}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label className="block text-sm font-semibold text-slate-700 mb-1.5">
                  {t('personnel_count')}
                </label>
                <input
                  type="number"
                  min={1}
                  max={500}
                  value={personnelCount}
                  onChange={(e) => setPersonnelCount(Math.max(1, Number(e.target.value)))}
                  className="w-36 rounded-xl border border-slate-300 bg-white px-4 py-3 text-slate-900"
                />
              </div>
            </>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full flex items-center justify-center gap-2 rounded-2xl bg-sky-600 hover:bg-sky-700 py-4 text-lg font-extrabold text-white disabled:opacity-60"
          >
            {loading ? <Loader2 className="h-5 w-5 animate-spin" /> : <Shield className="h-5 w-5" />}
            <span>{t('register_team_btn')}</span>
          </button>
        </form>
      )}
    </div>
  );
};
