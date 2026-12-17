import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { onAuthStateChanged, type User } from 'firebase/auth';
import en from '../i18n/en.json';
import { auth, isFirebaseConfigured } from '../lib/firebase';
import { loadTranslations, type TranslationDict } from '../services/i18n';
import { checkBackendHealth } from '../services/gemini';
import {
  subscribeCitizenProfile,
  subscribeRescueUserAndTeam,
} from '../services/auth';
import { speakText, stopSpeaking } from '../services/speech';
import type {
  AppSettings,
  CitizenProfile,
  LanguageCode,
  RescueTeamProfile,
  RescueUserProfile,
  UserRole,
} from '../types/astra';

const LS_LANG = 'astra_language';
const LS_ROLE = 'astra_role';
const LS_SETTINGS = 'astra_settings';
const LS_CITIZEN_ONBOARDED = 'astra_citizen_onboarded';

const DEFAULT_SETTINGS: AppSettings = {
  voiceReadout: true,
  voiceOnlyMode: false,
  textSize: 'normal',
  highContrast: false,
  dataSaverOverride: false,
  lowPowerMode: false,
};

interface AstraContextValue {
  firebaseReady: boolean;
  language: LanguageCode | null;
  setLanguage: (lang: LanguageCode) => void;
  role: UserRole | null;
  setRole: (role: UserRole | null) => void;
  dict: TranslationDict;
  t: (key: keyof TranslationDict) => string;
  isAiTranslated: boolean;
  usedFallbackEnglish: boolean;
  translating: boolean;
  authUser: User | null;
  authReady: boolean;
  citizenProfile: CitizenProfile | null;
  citizenOnboarded: boolean;
  markCitizenOnboarded: () => void;
  rescueUser: RescueUserProfile | null;
  rescueTeam: RescueTeamProfile | null;
  settings: AppSettings;
  updateSettings: (patch: Partial<AppSettings>) => void;
  isSpeaking: boolean;
  speakScreen: (text: string) => void;
  stopSpeech: () => void;
}

const AstraContext = createContext<AstraContextValue | null>(null);

export const AstraProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const firebaseReady = isFirebaseConfigured();

  const [language, setLanguageState] = useState<LanguageCode | null>(() => {
    const saved = localStorage.getItem(LS_LANG) as LanguageCode | null;
    return saved || null;
  });

  const [role, setRoleState] = useState<UserRole | null>(() => {
    const saved = localStorage.getItem(LS_ROLE) as UserRole | null;
    return saved === 'citizen' || saved === 'rescue' ? saved : null;
  });

  const [citizenOnboarded, setCitizenOnboarded] = useState<boolean>(() => {
    return localStorage.getItem(LS_CITIZEN_ONBOARDED) === '1';
  });

  const [settings, setSettings] = useState<AppSettings>(() => {
    try {
      const raw = localStorage.getItem(LS_SETTINGS);
      return raw ? { ...DEFAULT_SETTINGS, ...JSON.parse(raw) } : DEFAULT_SETTINGS;
    } catch {
      return DEFAULT_SETTINGS;
    }
  });

  const [dict, setDict] = useState<TranslationDict>(en);
  const [isAiTranslated, setIsAiTranslated] = useState(false);
  const [usedFallbackEnglish, setUsedFallbackEnglish] = useState(false);
  const [translating, setTranslating] = useState(false);

  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(!firebaseReady);
  const [citizenProfile, setCitizenProfile] = useState<CitizenProfile | null>(null);
  const [rescueUser, setRescueUser] = useState<RescueUserProfile | null>(null);
  const [rescueTeam, setRescueTeam] = useState<RescueTeamProfile | null>(null);
  const [isSpeaking, setIsSpeaking] = useState(false);

  useEffect(() => {
    const root = document.documentElement;
    root.classList.remove('text-large', 'text-xl', 'high-contrast');
    if (settings.textSize === 'large') root.classList.add('text-large');
    if (settings.textSize === 'xl') root.classList.add('text-xl');
    if (settings.highContrast) root.classList.add('high-contrast');
  }, [settings.textSize, settings.highContrast]);

  useEffect(() => {
    void checkBackendHealth().then(() => {
      const langToLoad = language || 'en';
      setTranslating(true);
      loadTranslations(langToLoad)
        .then((res) => {
          setDict(res.dict);
          setIsAiTranslated(res.isAiTranslated);
          setUsedFallbackEnglish(res.usedFallbackEnglish);
        })
        .finally(() => setTranslating(false));
    });
  }, [language]);

  useEffect(() => {
    if (!auth) {
      setAuthReady(true);
      return;
    }
    const unsub = onAuthStateChanged(auth, (user) => {
      setAuthUser(user);
      setAuthReady(true);
    });
    return unsub;
  }, []);

  useEffect(() => {
    if (!authUser) {
      setCitizenProfile(null);
      setRescueUser(null);
      setRescueTeam(null);
      return;
    }
    if (authUser.isAnonymous) {
      setRescueUser(null);
      setRescueTeam(null);
      return subscribeCitizenProfile(authUser.uid, setCitizenProfile);
    }
    setCitizenProfile(null);
    return subscribeRescueUserAndTeam(authUser.uid, (rUser, rTeam) => {
      setRescueUser(rUser);
      setRescueTeam(rTeam);
    });
  }, [authUser]);

  const setLanguage = useCallback((lang: LanguageCode) => {
    localStorage.setItem(LS_LANG, lang);
    setLanguageState(lang);
  }, []);

  const setRole = useCallback((nextRole: UserRole | null) => {
    if (nextRole) {
      localStorage.setItem(LS_ROLE, nextRole);
    } else {
      localStorage.removeItem(LS_ROLE);
    }
    setRoleState(nextRole);
  }, []);

  const markCitizenOnboarded = useCallback(() => {
    localStorage.setItem(LS_CITIZEN_ONBOARDED, '1');
    setCitizenOnboarded(true);
  }, []);

  const updateSettings = useCallback((patch: Partial<AppSettings>) => {
    setSettings((prev) => {
      const next = { ...prev, ...patch };
      localStorage.setItem(LS_SETTINGS, JSON.stringify(next));
      return next;
    });
  }, []);

  const stopSpeech = useCallback(() => {
    stopSpeaking();
    setIsSpeaking(false);
  }, []);

  const speakScreen = useCallback(
    (text: string) => {
      if (!settings.voiceReadout) return;
      setIsSpeaking(true);
      speakText(text, language || 'en', () => setIsSpeaking(false));
    },
    [language, settings.voiceReadout]
  );

  const t = useCallback(
    (key: keyof TranslationDict): string => {
      return dict[key] || en[key] || key;
    },
    [dict]
  );

  return (
    <AstraContext.Provider
      value={{
        firebaseReady,
        language,
        setLanguage,
        role,
        setRole,
        dict,
        t,
        isAiTranslated,
        usedFallbackEnglish,
        translating,
        authUser,
        authReady,
        citizenProfile,
        citizenOnboarded,
        markCitizenOnboarded,
        rescueUser,
        rescueTeam,
        settings,
        updateSettings,
        isSpeaking,
        speakScreen,
        stopSpeech,
      }}
    >
      {children}
    </AstraContext.Provider>
  );
};

export function useAstra(): AstraContextValue {
  const ctx = useContext(AstraContext);
  if (!ctx) throw new Error('useAstra must be used inside AstraProvider');
  return ctx;
}
