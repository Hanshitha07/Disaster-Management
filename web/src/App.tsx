import React, { useState } from 'react';
import { AlertTriangle, Loader2 } from 'lucide-react';
import { AstraProvider, useAstra } from './context/AstraContext';
import { SplashScreen } from './components/SplashScreen';
import { LanguagePicker } from './components/LanguagePicker';
import { RolePicker } from './components/RolePicker';
import { SettingsModal } from './components/SettingsModal';
import { AuthCitizenGate } from './components/AuthCitizenGate';
import { AuthRescueGate } from './components/AuthRescueGate';
import { CitizenHome } from './components/CitizenHome';
import { LiveShareViewer } from './components/LiveShareViewer';
import { RescueDashboard } from './components/RescueDashboard';

const AppRouter: React.FC = () => {
  const {
    firebaseReady,
    language,
    role,
    authReady,
    authUser,
    citizenOnboarded,
    rescueUser,
    rescueTeam,
  } = useAstra();

  const [splashDone, setSplashDone] = useState(false);
  const [editingLanguage, setEditingLanguage] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);

  const shareId =
    typeof window !== 'undefined'
      ? new URLSearchParams(window.location.search).get('share')
      : null;
  if (shareId) {
    return <LiveShareViewer shareId={shareId} />;
  }

  if (!firebaseReady) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-6">
        <div className="max-w-md rounded-3xl border border-red-300 bg-white p-6 text-center space-y-3 shadow-sm">
          <AlertTriangle className="h-12 w-12 text-red-600 mx-auto" />
          <h1 className="text-xl font-black text-slate-900">Firebase Not Configured</h1>
          <p className="text-sm text-slate-600">
            Provide your Firebase web config values in <code>.env</code> to enable real-time sync.
          </p>
        </div>
      </div>
    );
  }

  if (!splashDone) {
    return <SplashScreen onContinue={() => setSplashDone(true)} />;
  }

  let screen: React.ReactNode;

  if (!language || editingLanguage) {
    screen = <LanguagePicker onSelected={() => setEditingLanguage(false)} />;
  } else if (!role) {
    screen = (
      <RolePicker
        onChangeLanguage={() => setEditingLanguage(true)}
        onOpenSettings={() => setSettingsOpen(true)}
      />
    );
  } else if (!authReady) {
    screen = (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center">
        <Loader2 className="h-10 w-10 animate-spin text-sky-600" />
      </div>
    );
  } else if (role === 'citizen') {
    if (!authUser || !authUser.isAnonymous || !citizenOnboarded) {
      screen = <AuthCitizenGate />;
    } else {
      screen = <CitizenHome onOpenSettings={() => setSettingsOpen(true)} />;
    }
  } else {
    if (!authUser || authUser.isAnonymous || !rescueUser || !rescueTeam) {
      screen = <AuthRescueGate />;
    } else {
      screen = <RescueDashboard onOpenSettings={() => setSettingsOpen(true)} />;
    }
  }

  return (
    <>
      {screen}
      <SettingsModal
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        onOpenLanguagePicker={() => setEditingLanguage(true)}
      />
    </>
  );
};

export const App: React.FC = () => (
  <AstraProvider>
    <AppRouter />
  </AstraProvider>
);

export default App;
