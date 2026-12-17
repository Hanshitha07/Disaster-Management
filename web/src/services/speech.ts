import { SUPPORTED_LANGUAGES, type LanguageCode } from '../types/astra';
import { isGeminiConfigured, transcribeAudioWithGemini } from './gemini';

export function getSpeechLocale(lang: LanguageCode): string {
  return SUPPORTED_LANGUAGES.find((l) => l.code === lang)?.speechLang || 'en-IN';
}

export function isSpeechSynthesisSupported(): boolean {
  return typeof window !== 'undefined' && 'speechSynthesis' in window;
}

export function stopSpeaking(): void {
  if (!isSpeechSynthesisSupported()) return;
  try {
    window.speechSynthesis.cancel();
  } catch {
    // Ignore errors
  }
}

export function speakText(text: string, lang: LanguageCode, onEnd?: () => void): boolean {
  if (!isSpeechSynthesisSupported() || !text.trim()) {
    onEnd?.();
    return false;
  }

  try {
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    const locale = getSpeechLocale(lang);
    utterance.lang = locale;
    utterance.rate = 0.95;

    const voices = window.speechSynthesis.getVoices();
    const exact = voices.find((v) => v.lang.toLowerCase() === locale.toLowerCase());
    const prefix = voices.find((v) =>
      v.lang.toLowerCase().startsWith(locale.split('-')[0].toLowerCase())
    );
    if (exact) utterance.voice = exact;
    else if (prefix) utterance.voice = prefix;

    if (onEnd) {
      utterance.onend = onEnd;
      utterance.onerror = onEnd;
    }

    window.speechSynthesis.speak(utterance);
    return true;
  } catch {
    onEnd?.();
    return false;
  }
}

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  continuous: boolean;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
}

function getSpeechRecognitionCtor(): (new () => SpeechRecognitionInstance) | null {
  if (typeof window === 'undefined') return null;
  const win = window as unknown as Record<string, unknown>;
  const ctor = (win.SpeechRecognition || win.webkitSpeechRecognition) as
    | (new () => SpeechRecognitionInstance)
    | undefined;
  return ctor || null;
}

export function isWebSpeechRecognitionSupported(): boolean {
  return getSpeechRecognitionCtor() !== null;
}

export function isAudioRecordingSupported(): boolean {
  return (
    typeof navigator !== 'undefined' &&
    Boolean(navigator.mediaDevices?.getUserMedia) &&
    typeof MediaRecorder !== 'undefined'
  );
}

export function startNativeSpeechRecognition(
  lang: LanguageCode,
  onTranscript: (text: string) => void,
  onError: (message: string) => void,
  onDone: () => void
): () => void {
  const Ctor = getSpeechRecognitionCtor();
  if (!Ctor) {
    onError('Speech recognition unsupported on this browser.');
    onDone();
    return () => {};
  }

  const rec = new Ctor();
  rec.lang = getSpeechLocale(lang);
  rec.interimResults = false;
  rec.maxAlternatives = 1;
  rec.continuous = false;

  rec.onresult = (event) => {
    const first = event.results?.[0]?.[0]?.transcript;
    if (first) onTranscript(first.trim());
  };

  rec.onerror = (event) => {
    onError(event.error || 'Voice input failed.');
  };

  rec.onend = () => {
    onDone();
  };

  try {
    rec.start();
  } catch {
    onError('Could not start microphone.');
    onDone();
  }

  return () => {
    try {
      rec.stop();
    } catch {
      // Ignore
    }
  };
}

export interface AudioRecorderHandle {
  stopAndTranscribe: () => Promise<string | null>;
  cancel: () => void;
}

export async function startAudioRecordingForGemini(
  lang: LanguageCode
): Promise<AudioRecorderHandle> {
  if (!isAudioRecordingSupported()) {
    throw new Error('Microphone recording is not supported on this device.');
  }
  if (!isGeminiConfigured()) {
    throw new Error('Voice fallback requires GEMINI_API_KEY configured on the backend.');
  }

  const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
  const preferredMime = MediaRecorder.isTypeSupported('audio/webm')
    ? 'audio/webm'
    : MediaRecorder.isTypeSupported('audio/mp4')
      ? 'audio/mp4'
      : '';
  const recorder = preferredMime
    ? new MediaRecorder(stream, { mimeType: preferredMime })
    : new MediaRecorder(stream);

  const chunks: Blob[] = [];
  recorder.ondataavailable = (ev) => {
    if (ev.data.size > 0) chunks.push(ev.data);
  };
  recorder.start();

  const stopTracks = () => stream.getTracks().forEach((t) => t.stop());

  return {
    cancel: () => {
      try {
        if (recorder.state !== 'inactive') recorder.stop();
      } finally {
        stopTracks();
      }
    },
    stopAndTranscribe: () =>
      new Promise<string | null>((resolve, reject) => {
        recorder.onstop = async () => {
          stopTracks();
          try {
            const mimeType = recorder.mimeType || 'audio/webm';
            const blob = new Blob(chunks, { type: mimeType });
            const buffer = await blob.arrayBuffer();
            const bytes = new Uint8Array(buffer);
            let binary = '';
            for (let i = 0; i < bytes.byteLength; i++) {
              binary += String.fromCharCode(bytes[i]);
            }
            const base64 = btoa(binary);
            const meta = SUPPORTED_LANGUAGES.find((l) => l.code === lang);
            const hint = meta ? `${meta.englishName} (${meta.nativeName})` : lang;
            const text = await transcribeAudioWithGemini(base64, mimeType, hint);
            resolve(text);
          } catch (err) {
            reject(err);
          }
        };
        if (recorder.state !== 'inactive') {
          recorder.stop();
        } else {
          stopTracks();
          resolve(null);
        }
      }),
  };
}
