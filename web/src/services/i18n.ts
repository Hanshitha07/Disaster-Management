import en from '../i18n/en.json';
import te from '../i18n/te.json';
import hi from '../i18n/hi.json';
import ta from '../i18n/ta.json';
import { getLocalDB } from '../lib/db';
import { SUPPORTED_LANGUAGES, type LanguageCode } from '../types/astra';
import { isGeminiConfigured, translateDictionaryWithGemini } from './gemini';

export type TranslationDict = typeof en;

const BUNDLED: Partial<Record<LanguageCode, TranslationDict>> = {
  en,
  te,
  hi,
  ta,
};

export interface LoadedTranslations {
  dict: TranslationDict;
  isAiTranslated: boolean;
  usedFallbackEnglish: boolean;
}

export async function loadTranslations(lang: LanguageCode): Promise<LoadedTranslations> {
  const bundled = BUNDLED[lang];
  if (bundled) {
    return { dict: bundled, isAiTranslated: false, usedFallbackEnglish: false };
  }

  try {
    const db = await getLocalDB();
    const cached = await db.get('translations', lang);
    if (cached && Object.keys(cached.data).length >= Object.keys(en).length * 0.8) {
      return {
        dict: { ...en, ...cached.data } as TranslationDict,
        isAiTranslated: true,
        usedFallbackEnglish: false,
      };
    }
  } catch {
    // IndexedDB may be unavailable in restricted private tabs
  }

  if (!isGeminiConfigured()) {
    return { dict: en, isAiTranslated: false, usedFallbackEnglish: true };
  }

  const meta = SUPPORTED_LANGUAGES.find((l) => l.code === lang);
  const langLabel = meta ? `${meta.englishName} (${meta.nativeName})` : lang;

  try {
    const translated = await translateDictionaryWithGemini(en, langLabel);
    if (translated) {
      try {
        const db = await getLocalDB();
        await db.put(
          'translations',
          { lang, data: translated, updatedAt: Date.now() },
          lang
        );
      } catch {
        // Ignore cache write errors
      }
      return {
        dict: { ...en, ...translated } as TranslationDict,
        isAiTranslated: true,
        usedFallbackEnglish: false,
      };
    }
  } catch {
    // Network offline or API error — fall back cleanly to English
  }

  return { dict: en, isAiTranslated: false, usedFallbackEnglish: true };
}
