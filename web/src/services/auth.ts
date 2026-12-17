import {
  signInAnonymously,
  signInWithEmailAndPassword,
  signOut,
  type User,
} from 'firebase/auth';
import {
  collection,
  doc,
  getDocs,
  onSnapshot,
  setDoc,
  type Unsubscribe,
} from 'firebase/firestore';
import { auth, db } from '../lib/firebase';
import type {
  CitizenProfile,
  CoverageArea,
  LanguageCode,
  RescueTeamProfile,
  RescueTeamType,
  RescueUserProfile,
  TeamCapability,
} from '../types/astra';

export async function ensureCitizenSignedIn(): Promise<User> {
  if (!auth) throw new Error('Firebase Auth is not initialized.');
  if (auth.currentUser) return auth.currentUser;
  const cred = await signInAnonymously(auth);
  return cred.user;
}

export async function saveCitizenProfile(
  uid: string,
  data: Partial<Omit<CitizenProfile, 'uid' | 'createdAt'>> & { language: LanguageCode }
): Promise<{ savedToCloud: boolean; error?: string }> {
  const lsKey = `astra_citizen_profile_${uid}`;
  let existingLocal: Partial<CitizenProfile> = {};
  try {
    const raw = localStorage.getItem(lsKey);
    if (raw) existingLocal = JSON.parse(raw) as Partial<CitizenProfile>;
  } catch {
    // Ignore storage parse error
  }

  const now = Date.now();
  const payload: CitizenProfile = {
    uid,
    name: data.name ?? existingLocal.name ?? '',
    phone: data.phone ?? existingLocal.phone ?? '',
    emergencyContactName:
      data.emergencyContactName ?? existingLocal.emergencyContactName ?? '',
    emergencyContactPhone:
      data.emergencyContactPhone ?? existingLocal.emergencyContactPhone ?? '',
    contacts: data.contacts ?? existingLocal.contacts ?? [],
    language: data.language,
    locationSharingEnabled:
      data.locationSharingEnabled ?? existingLocal.locationSharingEnabled ?? true,
    createdAt: existingLocal.createdAt || now,
    updatedAt: now,
  };

  try {
    localStorage.setItem(lsKey, JSON.stringify(payload));
  } catch {
    // Ignore storage quota errors
  }

  if (!db) {
    return { savedToCloud: false, error: 'Firestore is not initialized.' };
  }

  try {
    const ref = doc(db, 'citizens', uid);
    await setDoc(ref, payload, { merge: true });
    return { savedToCloud: true };
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'Could not sync profile to Firestore.';
    return { savedToCloud: false, error: msg };
  }
}

export function loadLocalCitizenProfile(uid: string): CitizenProfile | null {
  try {
    const raw = localStorage.getItem(`astra_citizen_profile_${uid}`);
    return raw ? (JSON.parse(raw) as CitizenProfile) : null;
  } catch {
    return null;
  }
}

export function subscribeCitizenProfile(
  uid: string,
  cb: (profile: CitizenProfile | null) => void
): Unsubscribe {
  const localFallback = loadLocalCitizenProfile(uid);
  if (localFallback) cb(localFallback);

  if (!db) {
    return () => {};
  }
  return onSnapshot(
    doc(db, 'citizens', uid),
    (snap) => {
      if (snap.exists()) {
        const data = snap.data() as CitizenProfile;
        try {
          localStorage.setItem(`astra_citizen_profile_${uid}`, JSON.stringify(data));
        } catch {
          // Ignore
        }
        cb(data);
      } else {
        cb(loadLocalCitizenProfile(uid));
      }
    },
    () => cb(loadLocalCitizenProfile(uid))
  );
}

export async function verifyTeamAccessCode(enteredCode: string): Promise<void> {
  const clean = enteredCode.trim();
  if (!clean) {
    throw new Error('INVALID_ACCESS_CODE');
  }

  let res: Response;
  try {
    res = await fetch('/api/verify-team-code', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code: clean }),
    });
  } catch {
    throw new Error('Backend verification server unreachable.');
  }
  if (res.ok) return;

  const data = (await res.json().catch(() => ({}))) as { error?: string };
  if (res.status === 403) throw new Error('INVALID_ACCESS_CODE');
  if (data.error === 'MISSING_TEAM_ACCESS_CODE') throw new Error('MISSING_TEAM_ACCESS_CODE');
  throw new Error('Team access verification failed.');
}

export interface RegisterRescueTeamInput {
  email: string;
  password: string;
  displayName: string;
  accessCode: string;
  existingTeamId?: string;
  teamName?: string;
  teamType?: RescueTeamType;
  area?: CoverageArea;
  contactNumbers?: string[];
  helplineSmsNumber?: string;
  capabilities?: TeamCapability[];
  personnelCount?: number;
}

export async function registerRescueMember(input: RegisterRescueTeamInput): Promise<{
  user: User;
  rescueUser: RescueUserProfile;
  team: RescueTeamProfile;
}> {
  if (!auth || !db) throw new Error('Firebase is not initialized.');

  await verifyTeamAccessCode(input.accessCode);

  const isJoiningTeam = Boolean(input.existingTeamId?.trim());
  const team = isJoiningTeam
    ? undefined
    : {
        teamName: input.teamName?.trim() || 'Rescue Team',
        teamType: input.teamType || 'NDRF',
        area: input.area || {
          name: 'District Sector',
          center: { lat: 17.385, lng: 78.4867 },
          radiusKm: 15,
        },
        contactNumbers: (input.contactNumbers || []).filter(Boolean),
        helplineSmsNumber: input.helplineSmsNumber?.trim() || '',
        capabilities: input.capabilities?.length ? input.capabilities : ['rescue'],
        personnelCount: Math.max(1, input.personnelCount || 5),
      };
  const response = await fetch('/api/register-rescue-member', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      email: input.email.trim(),
      password: input.password,
      displayName: input.displayName.trim(),
      accessCode: input.accessCode,
      existingTeamId: input.existingTeamId?.trim() || '',
      team,
    }),
  });
  const result = (await response.json().catch(() => ({}))) as {
    error?: string;
    rescueUser?: RescueUserProfile;
    team?: RescueTeamProfile;
  };
  if (!response.ok) throw new Error(result.error || 'Rescue registration failed.');
  if (!result.rescueUser || !result.team) {
    throw new Error('Rescue registration returned an invalid response.');
  }

  const credential = await signInWithEmailAndPassword(auth, input.email.trim(), input.password);
  return { user: credential.user, rescueUser: result.rescueUser, team: result.team };
}

export async function signInRescueMember(email: string, password: string): Promise<User> {
  if (!auth) throw new Error('Firebase Auth is not initialized.');
  const cred = await signInWithEmailAndPassword(auth, email.trim(), password);
  return cred.user;
}

export async function listExistingTeams(): Promise<RescueTeamProfile[]> {
  if (!db) return [];
  const snap = await getDocs(collection(db, 'teams'));
  return snap.docs.map((d) => d.data() as RescueTeamProfile);
}

export function subscribeRescueUserAndTeam(
  uid: string,
  cb: (user: RescueUserProfile | null, team: RescueTeamProfile | null) => void
): Unsubscribe {
  const firestore = db;
  if (!firestore) {
    cb(null, null);
    return () => {};
  }

  let teamUnsub: Unsubscribe | null = null;
  const userUnsub = onSnapshot(
    doc(firestore, 'rescueUsers', uid),
    (uSnap) => {
      if (teamUnsub) {
        teamUnsub();
        teamUnsub = null;
      }
      if (!uSnap.exists()) {
        cb(null, null);
        return;
      }
      const rUser = uSnap.data() as RescueUserProfile;
      teamUnsub = onSnapshot(
        doc(firestore, 'teams', rUser.teamId),
        (tSnap) => {
          cb(rUser, tSnap.exists() ? (tSnap.data() as RescueTeamProfile) : null);
        },
        () => cb(rUser, null)
      );
    },
    () => cb(null, null)
  );

  return () => {
    userUnsub();
    if (teamUnsub) teamUnsub();
  };
}

export async function signOutCurrentUser(): Promise<void> {
  if (!auth) return;
  await signOut(auth);
}
