/**
 * Build di produzione (ng build / immagine Docker): l'API sta sullo STESSO host del frontend,
 * sotto /api (nginx o l'Ingress di Kubernetes inoltrano al backend). Quindi URL relativi: niente
 * indirizzi fissi e niente CORS.
 */
export const environment = {
  production: true,
  apiBaseUrl: '',
  /** Immagini caricate su DevNotes: stesso host, sotto /media (nginx -> MinIO). */
  mediaBaseUrl: '/media',
};
