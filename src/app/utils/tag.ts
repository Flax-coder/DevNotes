/**
 * Regole dei tag, le stesse del backend (Tags.java):
 * "Spring Boot" -> "spring-boot", "#Java" -> "java"; 1-30 caratteri a-z 0-9 e "-".
 */
export const MAX_TAGS_PER_ARTICLE = 5;

export function normalizeTag(raw: string): string {
  let slug = (raw ?? '')
    .normalize('NFD')
    .replace(/\p{M}/gu, '')       // via gli accenti
    .toLowerCase()
    .trim()
    .replace(/^#+/, '')
    .replace(/[\s_.]+/g, '-')
    .replace(/[^a-z0-9-]/g, '')
    .replace(/-{2,}/g, '-')
    .replace(/^-+|-+$/g, '');

  if (slug.length > 30) slug = slug.slice(0, 30).replace(/-+$/g, '');
  return slug;
}
