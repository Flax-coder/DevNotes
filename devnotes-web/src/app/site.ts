/**
 * Dati pubblici del sito, in un posto solo (footer, Privacy, Contatti).
 * OWNER_NAME: finché è vuoto la pagina Privacy mostra un segnaposto rosso ben visibile,
 * così non si pubblica per sbaglio un'informativa senza titolare.
 */
export const SITE = {
  name: 'DevNotes',
  contactEmail: 'flax.coder90@gmail.com',
  ownerName: 'Flavio Trettenero',
  /** Data dell'ultima modifica di Privacy, Termini e Linee guida. */
  policiesUpdated: '4 dicembre 2026',
} as const;
