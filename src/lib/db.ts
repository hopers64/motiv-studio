import type { PhotoDocument } from '../features/editor/photo/types';
import type { VideoDocument } from '../features/editor/video/types';

export type ProjectDocument = PhotoDocument | VideoDocument;

export interface ProjectRecord {
  id: string;
  kind: 'photo' | 'video';
  title: string;
  thumbnail: string;
  createdAt: number;
  updatedAt: number;
  doc: ProjectDocument;
  /** Present for uploaded video projects so they survive a reload. */
  videoBlob?: Blob;
}

const DB_NAME = 'motiv-studio';
const DB_VERSION = 1;
const STORE = 'projects';

let dbPromise: Promise<IDBDatabase> | null = null;

function openDb(): Promise<IDBDatabase> {
  if (!('indexedDB' in globalThis)) {
    return Promise.reject(new Error('IndexedDB недоступен в этом браузере'));
  }
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION);
    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains(STORE)) {
        const store = db.createObjectStore(STORE, { keyPath: 'id' });
        store.createIndex('updatedAt', 'updatedAt');
      }
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error ?? new Error('Не удалось открыть хранилище проектов'));
  });
  return dbPromise;
}

async function withStore<T>(mode: IDBTransactionMode, operation: (store: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const db = await openDb();
  return new Promise<T>((resolve, reject) => {
    const tx = db.transaction(STORE, mode);
    const request = operation(tx.objectStore(STORE));
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error ?? new Error('Ошибка хранилища проектов'));
  });
}

export async function saveProject(record: ProjectRecord): Promise<void> {
  await withStore('readwrite', (store) => store.put(record));
}

export async function getProject(id: string): Promise<ProjectRecord | undefined> {
  return withStore<ProjectRecord | undefined>('readonly', (store) => store.get(id));
}

export async function listProjects(): Promise<ProjectRecord[]> {
  const records = await withStore<ProjectRecord[]>('readonly', (store) => store.getAll());
  return records.sort((a, b) => b.updatedAt - a.updatedAt);
}

export async function deleteProject(id: string): Promise<void> {
  await withStore('readwrite', (store) => store.delete(id));
}

export async function clearProjects(): Promise<void> {
  await withStore('readwrite', (store) => store.clear());
}
