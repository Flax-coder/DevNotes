/**
 * Il link per reimpostare la password si apre in una scheda nuova (lo decide il programma di posta).
 * Quando la password viene salvata lì, questo canale avvisa le altre schede del sito:
 * quella rimasta su "Password dimenticata" passa da sola al login.
 */
const CHANNEL = 'devnotes-password-reset';

export function announcePasswordReset(): void {
  if (typeof BroadcastChannel === 'undefined') return;
  const channel = new BroadcastChannel(CHANNEL);
  channel.postMessage('done');
  channel.close();
}

/** Chiama `onReset` quando un'altra scheda ha cambiato la password. Restituisce la funzione per smettere di ascoltare. */
export function listenForPasswordReset(onReset: () => void): () => void {
  if (typeof BroadcastChannel === 'undefined') return () => {};
  const channel = new BroadcastChannel(CHANNEL);
  channel.onmessage = (e) => {
    if (e.data === 'done') onReset();
  };
  return () => channel.close();
}
