/** Una pagina di risultati (stesso formato di PageDto nel backend). */
export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  /** -1 quando il backend non conta il totale (home e feed). */
  totalElements: number;
  hasNext: boolean;
};
