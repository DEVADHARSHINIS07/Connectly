import * as SecureStore from 'expo-secure-store';
import * as Crypto from 'expo-crypto';

// Your computer's Wi-Fi IP, not localhost (the phone cannot reach localhost).
export const HOST = '192.168.1.10:8080';
export let token = '';
export const setToken = (t: string) => { token = t; };

async function deviceId() {
  let id = await SecureStore.getItemAsync('deviceId');
  if (!id) { id = Crypto.randomUUID(); await SecureStore.setItemAsync('deviceId', id); }
  return id;
}

export async function api(path: string, method = 'GET', body?: object) {
  const res = await fetch(`http://${HOST}${path}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      'X-Device-Id': await deviceId(),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data: any = text;
  try { data = text ? JSON.parse(text) : null; } catch {}
  if (!res.ok) throw new Error(data?.message || data?.error || `Request failed (${res.status})`);
  return data;
}
