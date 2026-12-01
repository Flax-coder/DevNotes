/** Una pagina di risultati (stesso formato di PageDto nel backend). */
export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  hasNext: boolean;
};
