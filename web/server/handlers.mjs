import crypto from 'node:crypto';
import { GoogleGenAI } from '@google/genai';
import { applicationDefault, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore } from 'firebase-admin/firestore';

function timingSafeEquals(a, b) {
  const bufA = Buffer.from(String(a), 'utf8');
  const bufB = Buffer.from(String(b), 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

const MAX_BODY_BYTES = 5 * 1024 * 1024;

async function readJsonBody(req) {
  const chunks = [];
  let totalBytes = 0;
  for await (const chunk of req) {
    totalBytes += chunk.length;
    if (totalBytes > MAX_BODY_BYTES) {
      throw new Error('PAYLOAD_TOO_LARGE');
    }
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString('utf8');
  if (!raw) return {};
  return JSON.parse(raw);
}

function sendJson(res, status, data) {
  res.statusCode = status;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.end(JSON.stringify(data));
}

function getFirebaseAdmin(env) {
  const projectId =
    env.FIREBASE_ADMIN_PROJECT_ID || env.GOOGLE_CLOUD_PROJECT || env.GCLOUD_PROJECT;
  if (!projectId) throw new Error('FIREBASE_ADMIN_PROJECT_ID_NOT_CONFIGURED');

  const appName = 'astra-web-server';
  const app =
    getApps().find((candidate) => candidate.name === appName) ||
    initializeApp(
      { credential: applicationDefault(), projectId },
      appName
    );

  return { auth: getAuth(app), db: getFirestore(app) };
}

function isRecord(value) {
  return value !== null && typeof value === 'object' && !Array.isArray(value);
}

function normalizedPoint(value) {
  if (!isRecord(value)) return null;
  const lat = Number(value.lat);
  const lng = Number(value.lng);
  if (!Number.isFinite(lat) || lat < -90 || lat > 90) return null;
  if (!Number.isFinite(lng) || lng < -180 || lng > 180) return null;
  return { lat, lng };
}

function buildTeamData(teamInput, uid, teamId) {
  if (!isRecord(teamInput)) return null;
  const teamName = String(teamInput.teamName || '').trim();
  const teamType = String(teamInput.teamType || '');
  const areaInput = teamInput.area;
  const areaName = isRecord(areaInput) ? String(areaInput.name || '').trim() : '';
  const center = isRecord(areaInput) ? normalizedPoint(areaInput.center) : null;
  const radiusKm = isRecord(areaInput) ? Number(areaInput.radiusKm) : NaN;
  const allowedTeamTypes = ['NDRF', 'SDRF', 'fire', 'medical', 'police', 'NGO', 'volunteer'];
  const allowedCapabilities = ['rescue', 'medical', 'food', 'boats', 'shelter'];
  const capabilities = Array.isArray(teamInput.capabilities)
    ? [...new Set(teamInput.capabilities.filter((value) => allowedCapabilities.includes(value)))]
    : [];
  const polygonInput = isRecord(areaInput) && Array.isArray(areaInput.polygon) ? areaInput.polygon : [];
  const polygon = polygonInput.map(normalizedPoint);
  if (
    teamName.length < 2 ||
    teamName.length > 120 ||
    !allowedTeamTypes.includes(teamType) ||
    areaName.length < 2 ||
    areaName.length > 120 ||
    !center ||
    !Number.isFinite(radiusKm) ||
    radiusKm < 0.1 ||
    radiusKm > 500 ||
    polygon.length > 100 ||
    polygon.some((point) => point === null)
  ) {
    return null;
  }

  const personnelCount = Number(teamInput.personnelCount);
  const safePersonnelCount =
    Number.isInteger(personnelCount) && personnelCount > 0 && personnelCount <= 10000
      ? personnelCount
      : 5;
  const contactNumbers = Array.isArray(teamInput.contactNumbers)
    ? teamInput.contactNumbers
        .filter((value) => typeof value === 'string')
        .map((value) => value.trim().slice(0, 30))
        .filter(Boolean)
        .slice(0, 10)
    : [];
  const safeCapabilities = capabilities.length > 0 ? capabilities : ['rescue'];
  const now = Date.now();

  return {
    id: teamId,
    teamName,
    teamType,
    area: {
      name: areaName,
      center,
      radiusKm,
      polygon,
    },
    contactNumbers,
    helplineSmsNumber: String(teamInput.helplineSmsNumber || '').trim().slice(0, 30),
    capabilities: safeCapabilities,
    personnelCount: safePersonnelCount,
    inventory: {
      personnelAvailable: safePersonnelCount,
      vehiclesAvailable: Math.max(1, Math.ceil(safePersonnelCount / 4)),
      medicalKits: safeCapabilities.includes('medical') ? 20 : 5,
      foodPackets: safeCapabilities.includes('food') ? 100 : 20,
    },
    escalationMinutes: 10,
    createdBy: uid,
    createdAt: now,
    updatedAt: now,
  };
}

async function registerRescueAccount(body, env, res) {
  const enteredCode = String(body.accessCode || '').trim();
  const configuredCode = String(env.TEAM_ACCESS_CODE || '').trim();
  if (!configuredCode) {
    return sendJson(res, 503, { error: 'MISSING_TEAM_ACCESS_CODE' });
  }
  if (!enteredCode || enteredCode.length > 256 || !timingSafeEquals(enteredCode, configuredCode)) {
    return sendJson(res, 403, { error: 'INVALID_ACCESS_CODE' });
  }

  const email = String(body.email || '').trim();
  const password = String(body.password || '');
  const displayName = String(body.displayName || '').trim();
  const existingTeamId = String(body.existingTeamId || '').trim();
  if (
    email.length > 254 ||
    !email.includes('@') ||
    password.length < 6 ||
    password.length > 128 ||
    displayName.length < 1 ||
    displayName.length > 100 ||
    existingTeamId.length > 128 ||
    existingTeamId.includes('/')
  ) {
    return sendJson(res, 400, { error: 'INVALID_REGISTRATION' });
  }

  let services;
  try {
    services = getFirebaseAdmin(env);
  } catch (error) {
    console.error('Firebase Admin initialization failed:', error);
    return sendJson(res, 503, { error: 'FIREBASE_ADMIN_NOT_CONFIGURED' });
  }

  const { auth: adminAuth, db } = services;
  let teamRef;
  let teamData;
  let role;
  try {
    if (existingTeamId) {
      teamRef = db.collection('teams').doc(existingTeamId);
      const teamSnapshot = await teamRef.get();
      if (!teamSnapshot.exists) {
        return sendJson(res, 404, { error: 'TEAM_NOT_FOUND' });
      }
      teamData = teamSnapshot.data();
      role = 'field_responder';
    } else {
      teamRef = db.collection('teams').doc();
      teamData = buildTeamData(body.team, '', teamRef.id);
      if (!teamData) {
        return sendJson(res, 400, { error: 'INVALID_TEAM_DETAILS' });
      }
      role = 'admin';
    }
  } catch (error) {
    console.error('Rescue team lookup failed:', error);
    return sendJson(res, 500, { error: 'REGISTRATION_FAILED' });
  }

  let user;
  try {
    user = await adminAuth.createUser({
      email,
      password,
      displayName,
      emailVerified: false,
    });

    if (!existingTeamId) {
      teamData = buildTeamData(body.team, user.uid, teamRef.id);
      if (!teamData) {
        await adminAuth.deleteUser(user.uid);
        return sendJson(res, 400, { error: 'INVALID_TEAM_DETAILS' });
      }
    }

    const now = Date.now();
    const rescueUser = {
      uid: user.uid,
      email: user.email || email,
      displayName,
      teamId: teamRef.id,
      role,
      verified: true,
      createdAt: now,
    };
    const batch = db.batch();
    if (!existingTeamId) batch.create(teamRef, teamData);
    batch.create(db.collection('rescueUsers').doc(user.uid), rescueUser);
    await batch.commit();

    return sendJson(res, 201, { rescueUser, team: teamData });
  } catch (error) {
    if (user) {
      try {
        await adminAuth.deleteUser(user.uid);
      } catch (cleanupError) {
        console.error('Failed to clean up incomplete rescue account:', cleanupError);
      }
    }
    if (error?.code === 'auth/email-already-exists') {
      return sendJson(res, 409, { error: 'EMAIL_ALREADY_IN_USE' });
    }
    console.error('Rescue account provisioning failed:', error);
    return sendJson(res, 500, { error: 'REGISTRATION_FAILED' });
  }
}

/**
 * Handles /api/* requests server-side so GEMINI_API_KEY and TEAM_ACCESS_CODE
 * remain strictly backend secrets and never ship in client JavaScript.
 */
export async function handleApiRequest(req, res, env = process.env) {
  const url = (req.url || '').split('?')[0];

  if (req.method === 'GET' && url === '/api/health') {
    return sendJson(res, 200, {
      ok: true,
      geminiConfigured: Boolean((env.GEMINI_API_KEY || '').trim()),
      teamCodeConfigured: Boolean((env.TEAM_ACCESS_CODE || '').trim()),
    });
  }

  if (req.method === 'POST' && url === '/api/verify-team-code') {
    try {
      const body = await readJsonBody(req);
      const entered = String(body.code || '').trim();
      const configured = String(env.TEAM_ACCESS_CODE || '').trim();

      if (!configured) {
        return sendJson(res, 503, {
          ok: false,
          error: 'MISSING_TEAM_ACCESS_CODE',
        });
      }

      if (!entered || !timingSafeEquals(entered, configured)) {
        return sendJson(res, 403, {
          ok: false,
          error: 'INVALID_ACCESS_CODE',
        });
      }

      return sendJson(res, 200, { ok: true });
    } catch {
      return sendJson(res, 400, { ok: false, error: 'INVALID_REQUEST' });
    }
  }

  if (req.method === 'POST' && url === '/api/register-rescue-member') {
    try {
      const body = await readJsonBody(req);
      return await registerRescueAccount(body, env, res);
    } catch (error) {
      console.error('Rescue registration request failed:', error);
      return sendJson(res, 400, { error: 'INVALID_REQUEST' });
    }
  }

  if (url.startsWith('/api/gemini/')) {
    const apiKey = String(env.GEMINI_API_KEY || '').trim();
    const model = String(env.GEMINI_MODEL || 'gemini-3.5-flash-lite').trim();
    if (!apiKey) {
      return sendJson(res, 503, { error: 'GEMINI_API_KEY_NOT_CONFIGURED' });
    }

    const ai = new GoogleGenAI({ apiKey });

    if (req.method === 'POST' && url === '/api/gemini/translate-dict') {
      try {
        const body = await readJsonBody(req);
        const sourceDict = body.sourceDict || {};
        const targetLanguageName = String(body.targetLanguageName || '');

        const prompt = `Translate the values of the following JSON object from English into ${targetLanguageName} using natural, clear, simple language suitable for disaster emergency communication and low-literacy users.
Return ONLY valid JSON with the exact same keys and translated string values. Do not change keys, do not add markdown fences. Keep "ASTRA", "SOS", "NDRF", "SDRF", "NGO", "SMS", "GPS", "AI", "Gemini" recognizable where appropriate.

${JSON.stringify(sourceDict, null, 2)}`;

        const response = await ai.models.generateContent({
          model,
          contents: prompt,
          config: { responseMimeType: 'application/json' },
        });
        const text = (response.text || '').trim().replace(/^```json\s*/i, '').replace(/```$/i, '').trim();
        const parsed = JSON.parse(text);
        const result = {};
        for (const key of Object.keys(sourceDict)) {
          const val = parsed[key];
          result[key] = typeof val === 'string' && val.trim() ? val.trim() : sourceDict[key];
        }
        return sendJson(res, 200, { dictionary: result });
      } catch (err) {
        return sendJson(res, 500, {
          error: err instanceof Error ? err.message : 'Translation failed',
        });
      }
    }

    if (req.method === 'POST' && url === '/api/gemini/translate-text') {
      try {
        const body = await readJsonBody(req);
        const text = String(body.text || '').trim();
        const targetLanguageName = String(body.targetLanguageName || '');
        if (!text) return sendJson(res, 400, { error: 'EMPTY_TEXT' });

        const response = await ai.models.generateContent({
          model,
          contents: `Translate this disaster emergency message accurately and concisely into ${targetLanguageName}. Return only the translated text, nothing else:\n\n${text}`,
        });
        return sendJson(res, 200, { text: (response.text || '').trim() });
      } catch (err) {
        return sendJson(res, 500, {
          error: err instanceof Error ? err.message : 'Translation failed',
        });
      }
    }

    if (req.method === 'POST' && url === '/api/gemini/transcribe') {
      try {
        const body = await readJsonBody(req);
        const base64Audio = String(body.base64Audio || '');
        const mimeType = String(body.mimeType || 'audio/webm');
        const languageHint = String(body.languageHint || 'English');
        if (!base64Audio) return sendJson(res, 400, { error: 'EMPTY_AUDIO' });

        const response = await ai.models.generateContent({
          model,
          contents: [
            {
              role: 'user',
              parts: [
                {
                  text: `Transcribe the spoken audio accurately. Expected language: ${languageHint}. Return ONLY the transcribed text (in the speaker's script or English if spoken in English), with no commentary.`,
                },
                {
                  inlineData: {
                    mimeType,
                    data: base64Audio,
                  },
                },
              ],
            },
          ],
        });
        return sendJson(res, 200, { text: (response.text || '').trim() });
      } catch (err) {
        return sendJson(res, 500, {
          error: err instanceof Error ? err.message : 'Transcription failed',
        });
      }
    }

    if (req.method === 'POST' && url === '/api/gemini/report') {
      try {
        const body = await readJsonBody(req);
        const statsJson = JSON.stringify(body.stats || {}, null, 2);
        const languageName = String(body.languageName || 'English');
        const prompt = `You are a humanitarian disaster operations officer writing a factual plain-language situation report in ${languageName}.
Use ONLY the verified numbers and facts provided in the JSON below. Do not invent any numbers, locations, or events. If a metric is 0 or missing, state that explicitly.

${statsJson}`;
        const response = await ai.models.generateContent({
          model,
          contents: prompt,
        });
        return sendJson(res, 200, { report: (response.text || '').trim() });
      } catch (err) {
        return sendJson(res, 500, {
          error: err instanceof Error ? err.message : 'Report generation failed',
        });
      }
    }
  }

  return sendJson(res, 404, { error: 'NOT_FOUND' });
}
