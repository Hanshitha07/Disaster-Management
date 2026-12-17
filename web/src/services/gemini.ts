let backendGeminiAvailable: boolean | null = null;

export async function checkBackendHealth(): Promise<{
  geminiConfigured: boolean;
  teamCodeConfigured: boolean;
}> {
  try {
    const res = await fetch('/api/health');
    if (!res.ok) return { geminiConfigured: false, teamCodeConfigured: false };
    const data = (await res.json()) as {
      geminiConfigured?: boolean;
      teamCodeConfigured?: boolean;
    };
    backendGeminiAvailable = Boolean(data.geminiConfigured);
    return {
      geminiConfigured: Boolean(data.geminiConfigured),
      teamCodeConfigured: Boolean(data.teamCodeConfigured),
    };
  } catch {
    return { geminiConfigured: false, teamCodeConfigured: false };
  }
}

export function isGeminiConfigured(): boolean {
  // Optimistically true until backend reports otherwise, since the key lives on the server
  return backendGeminiAvailable !== false;
}

export async function translateDictionaryWithGemini(
  sourceDict: Record<string, string>,
  targetLanguageName: string
): Promise<Record<string, string> | null> {
  const res = await fetch('/api/gemini/translate-dict', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ sourceDict, targetLanguageName }),
  });
  if (res.status === 503) {
    backendGeminiAvailable = false;
    return null;
  }
  if (!res.ok) return null;
  const data = (await res.json()) as { dictionary?: Record<string, string> };
  return data.dictionary || null;
}

export async function translateTextWithGemini(
  text: string,
  targetLanguageName: string
): Promise<string | null> {
  if (!text.trim()) return null;
  const res = await fetch('/api/gemini/translate-text', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ text, targetLanguageName }),
  });
  if (res.status === 503) {
    backendGeminiAvailable = false;
    return null;
  }
  if (!res.ok) return null;
  const data = (await res.json()) as { text?: string };
  return data.text || null;
}

export async function transcribeAudioWithGemini(
  base64Audio: string,
  mimeType: string,
  languageHint: string
): Promise<string | null> {
  const res = await fetch('/api/gemini/transcribe', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ base64Audio, mimeType, languageHint }),
  });
  if (res.status === 503) {
    backendGeminiAvailable = false;
    throw new Error('Gemini API key is not configured on the backend.');
  }
  if (!res.ok) {
    throw new Error('Audio transcription failed on backend.');
  }
  const data = (await res.json()) as { text?: string };
  return data.text || null;
}

export async function generateSituationReportWithGemini(
  stats: Record<string, unknown>,
  languageName: string
): Promise<string | null> {
  const res = await fetch('/api/gemini/report', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ stats, languageName }),
  });
  if (!res.ok) return null;
  const data = (await res.json()) as { report?: string };
  return data.report || null;
}
