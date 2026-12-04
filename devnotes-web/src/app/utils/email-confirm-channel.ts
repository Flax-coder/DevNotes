/**
 * Il link di conferma dell'email si apre in una scheda nuova (lo decide il programma di posta).
 * Quando l'account viene attivato lì, questo canale avvisa le altre schede del sito:
 * quella rimasta su "Controlla la tua email" passa da sola al login.
 */
const CHANNEL = 'devnotes-email-confirmed';

export function announceEmailConfirmed(): void {
  if (typeof BroadcastChannel === 'undefined') return;
  const channel = new BroadcastChannel(CHANNEL);
  channel.postMessage('done');
  channel.close();
}

/** Chiama `onConfirmed` quando un'altra scheda ha confermato l'email. Restituisce la funzione per smettere di ascoltare. */
export function listenForEmailConfirmed(onConfirmed: () => void): () => void {
  if (typeof BroadcastChannel === 'undefined') return () => {};
  const channel = new BroadcastChannel(CHANNEL);
  channel.onmessage = (e) => {
    if (e.data === 'done') onConfirmed();
  };
  return () => channel.close();
}
