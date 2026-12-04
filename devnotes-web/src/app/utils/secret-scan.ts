/**
 * Cerca nel testo cose che sembrano segreti (chiavi API, token, chiavi private, password
 * in chiaro) prima di pubblicare una nota o un commento: su DevNotes si incolla spesso codice
 * e un segreto pubblicato è da considerare compromesso. È solo un avviso: il controllo gira
 * nel browser, il testo non viene mandato da nessuna parte e l'utente può pubblicare comunque.
 */

export type SecretFinding = {
  /** Cosa sembra, es. "Chiave di accesso AWS". */
  label: string;
  /** Riga (da 1) in cui compare. */
  line: number;
  /** Il valore con il centro oscurato, per riconoscerlo senza rimostrarlo intero. */
  preview: string;
};

type Rule = { label: string; pattern: RegExp; group?: number };

/** Dai formati più riconoscibili ai più generici. */
const RULES: Rule[] = [
  { label: 'Chiave privata', pattern: /-----BEGIN (?:RSA |EC |DSA |OPENSSH |PGP |ENCRYPTED )?PRIVATE KEY(?: BLOCK)?-----/g },
  { label: 'Chiave di accesso AWS', pattern: /\b(?:AKIA|ASIA)[0-9A-Z]{16}\b/g },
  { label: 'Token GitHub', pattern: /\b(?:gh[pousr]_[A-Za-z0-9]{36,}|github_pat_[A-Za-z0-9_]{60,})\b/g },
  { label: 'Token GitLab', pattern: /\bglpat-[A-Za-z0-9_-]{20,}\b/g },
  { label: 'Chiave API Anthropic', pattern: /\bsk-ant-[A-Za-z0-9_-]{20,}/g },
  { label: 'Chiave API OpenAI', pattern: /\bsk-(?:proj-|svcacct-)?[A-Za-z0-9_-]{32,}/g },
  { label: 'Chiave Stripe', pattern: /\b(?:sk|rk)_live_[A-Za-z0-9]{20,}\b/g },
  { label: 'Chiave API Google', pattern: /\bAIza[0-9A-Za-z_-]{35}\b/g },
  { label: 'Segreto OAuth Google', pattern: /\bGOCSPX-[A-Za-z0-9_-]{20,}/g },
  { label: 'Token Slack', pattern: /\bxox[abposr]-[A-Za-z0-9-]{10,}/g },
  { label: 'Token npm', pattern: /\bnpm_[A-Za-z0-9]{36}\b/g },
  { label: 'Token bot Telegram', pattern: /\b\d{8,10}:AA[A-Za-z0-9_-]{33}\b/g },
  { label: 'Token JWT', pattern: /\beyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}/g },
  {
    label: 'Password in una stringa di connessione',
    pattern: /\b(?:mysql|mariadb|postgres(?:ql)?|mongodb(?:\+srv)?|redis|rediss|amqps?|mssql|sqlserver|ftp|smtps?):\/\/[^\s:/@]+:([^\s@/]{3,})@/gi,
    group: 1,
  },
  {
    label: 'Password o chiave in chiaro',
    pattern: /\b(?:password|passwd|pwd|secret|client_secret|api[_-]?key|access[_-]?key|auth[_-]?token|secret[_-]?key|private[_-]?key)\b["']?\s*[:=]\s*["']?([^\s"'`,;]{8,})/gi,
    group: 1,
  },
];

/** Valori d'esempio che nei tutorial si scrivono al posto di quelli veri: non sono segreti. */
const PLACEHOLDER = /^(?:x+|\*+|\.+|<.*>|\$\{.*\}|\{\{.*\}\}|%.*%|\$[A-Z_]+|process\.env.*|os\.environ.*|System\.getenv.*|env\(.*)$|changeme|change_me|example|esempio|your[_-]?|tuo[_-]?|tua[_-]?|placeholder|dummy|fake|secret123|password123|replace|inserisci|qui_la|xxxx/i;

export function findSecrets(text: string | null | undefined): SecretFinding[] {
  if (!text) return [];
  const found: SecretFinding[] = [];
  const seen = new Set<string>();

  for (const rule of RULES) {
    rule.pattern.lastIndex = 0;
    for (const m of text.matchAll(rule.pattern)) {
      const value = rule.group ? m[rule.group] : m[0];
      if (!value || (rule.group && PLACEHOLDER.test(value))) continue;
      const index = (m.index ?? 0) + (rule.group ? m[0].indexOf(value) : 0);
      // la stessa posizione può corrispondere a più regole: vale la più specifica (la prima)
      const key = `${index}`;
      if (seen.has(key) || [...seen].some((k) => Math.abs(Number(k) - index) < value.length)) continue;
      seen.add(key);
      found.push({ label: rule.label, line: lineOf(text, index), preview: mask(value) });
    }
  }
  return found.sort((a, b) => a.line - b.line);
}

function lineOf(text: string, index: number): number {
  let line = 1;
  for (let i = 0; i < index; i++) if (text.charCodeAt(i) === 10) line++;
  return line;
}

/** "AKIAIOSFODNN7EXAMPLE" -> "AKIA…MPLE": si riconosce senza ripeterlo intero. */
export function mask(value: string): string {
  const v = value.trim();
  if (v.startsWith('-----BEGIN')) return v;
  if (v.length <= 8) return v.slice(0, 2) + '…';
  return v.slice(0, 4) + '…' + v.slice(-4);
}
