import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { LanguageCode } from '../types/astra';

interface AstraDB extends DBSchema {
  translations: {
    key: string;
    value: {
      lang: LanguageCode;
      data: Record<string, string>;
      updatedAt: number;
    };
  };
  offlineSosQueue: {
    key: string;
    value: {
      id: string;
      payload: Record<string, unknown>;
      createdAt: number;
      attempts: number;
      lastAttemptAt?: number;
      lastError?: string;
    };
  };
  offlineRescueUpdates: {
    key: string;
    value: {
      id: string;
      sosId: string;
      patch: Record<string, unknown>;
      createdAt: number;
    };
  };
  cachedSafePlaces: {
    key: string;
    value: {
      id: string;
      items: unknown[];
      updatedAt: number;
    };
  };
  cachedAlerts: {
    key: string;
    value: {
      id: string;
      items: unknown[];
      updatedAt: number;
    };
  };
}

let dbPromise: Promise<IDBPDatabase<AstraDB>> | null = null;

export function getLocalDB(): Promise<IDBPDatabase<AstraDB>> {
  if (!dbPromise) {
    dbPromise = openDB<AstraDB>('astra-local-db', 1, {
      upgrade(database) {
        if (!database.objectStoreNames.contains('translations')) {
          database.createObjectStore('translations');
        }
        if (!database.objectStoreNames.contains('offlineSosQueue')) {
          database.createObjectStore('offlineSosQueue', { keyPath: 'id' });
        }
        if (!database.objectStoreNames.contains('offlineRescueUpdates')) {
          database.createObjectStore('offlineRescueUpdates', { keyPath: 'id' });
        }
        if (!database.objectStoreNames.contains('cachedSafePlaces')) {
          database.createObjectStore('cachedSafePlaces');
        }
        if (!database.objectStoreNames.contains('cachedAlerts')) {
          database.createObjectStore('cachedAlerts');
        }
      },
    });
  }
  return dbPromise;
}
