import React, { useRef, useState } from 'react';
import { Mic, MicOff, Volume2, VolumeX, Loader2 } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import {
  isAudioRecordingSupported,
  isWebSpeechRecognitionSupported,
  startAudioRecordingForGemini,
  startNativeSpeechRecognition,
  type AudioRecorderHandle,
} from '../services/speech';

export const ReadAloudButton: React.FC<{
  text: string;
  className?: string;
}> = ({ text, className = '' }) => {
  const { t, isSpeaking, speakScreen, stopSpeech } = useAstra();

  return (
    <button
      type="button"
      onClick={() => (isSpeaking ? stopSpeech() : speakScreen(text))}
      aria-label={isSpeaking ? t('stop_speaking') : t('speak_screen')}
      className={`inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-800 hover:bg-slate-100 shadow-xs active:scale-95 transition ${className}`}
    >
      {isSpeaking ? (
        <>
          <VolumeX className="h-5 w-5 text-amber-600 shrink-0" />
          <span>{t('stop_speaking')}</span>
        </>
      ) : (
        <>
          <Volume2 className="h-5 w-5 text-sky-600 shrink-0" />
          <span>{t('speak_screen')}</span>
        </>
      )}
    </button>
  );
};

export const VoiceInputButton: React.FC<{
  onResult: (transcript: string) => void;
  compact?: boolean;
}> = ({ onResult, compact = false }) => {
  const { language, t } = useAstra();
  const [status, setStatus] = useState<'idle' | 'listening' | 'transcribing'>('idle');
  const [error, setError] = useState<string | null>(null);
  const stopNativeRef = useRef<(() => void) | null>(null);
  const recorderRef = useRef<AudioRecorderHandle | null>(null);

  const handleToggle = async () => {
    setError(null);
    const lang = language || 'en';

    if (status === 'listening') {
      if (stopNativeRef.current) {
        stopNativeRef.current();
        stopNativeRef.current = null;
        setStatus('idle');
        return;
      }
      if (recorderRef.current) {
        setStatus('transcribing');
        try {
          const text = await recorderRef.current.stopAndTranscribe();
          if (text) onResult(text);
        } catch (err) {
          setError(err instanceof Error ? err.message : 'Transcription failed');
        } finally {
          recorderRef.current = null;
          setStatus('idle');
        }
        return;
      }
    }

    if (isWebSpeechRecognitionSupported()) {
      setStatus('listening');
      stopNativeRef.current = startNativeSpeechRecognition(
        lang,
        (text) => onResult(text),
        (msg) => setError(msg),
        () => {
          stopNativeRef.current = null;
          setStatus('idle');
        }
      );
      return;
    }

    if (isAudioRecordingSupported()) {
      try {
        recorderRef.current = await startAudioRecordingForGemini(lang);
        setStatus('listening');
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Microphone unavailable');
        setStatus('idle');
      }
      return;
    }

    setError('Voice input unsupported on this browser.');
  };

  return (
    <div className="inline-flex flex-col items-end">
      <button
        type="button"
        onClick={handleToggle}
        disabled={status === 'transcribing'}
        aria-label={t('voice_answer')}
        className={`inline-flex items-center justify-center gap-2 rounded-xl px-3 py-2 font-semibold transition active:scale-95 ${
          status === 'listening'
            ? 'bg-red-600 text-white animate-pulse'
            : 'bg-sky-600 hover:bg-sky-500 text-white'
        } ${compact ? 'min-w-[44px]' : 'text-sm'}`}
      >
        {status === 'transcribing' ? (
          <Loader2 className="h-5 w-5 animate-spin" />
        ) : status === 'listening' ? (
          <MicOff className="h-5 w-5" />
        ) : (
          <Mic className="h-5 w-5" />
        )}
        {!compact && (
          <span>
            {status === 'transcribing'
              ? t('transcribing')
              : status === 'listening'
                ? t('listening')
                : t('voice_answer')}
          </span>
        )}
      </button>
      {error && <span className="mt-1 text-xs text-red-600">{error}</span>}
    </div>
  );
};
