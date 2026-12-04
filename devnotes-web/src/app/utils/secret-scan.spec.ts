import { describe, expect, it } from 'vitest';
import { findSecrets, mask } from './secret-scan';

const labels = (text: string) => findSecrets(text).map((f) => f.label);

describe('findSecrets', () => {
  it('riconosce i formati più comuni', () => {
    expect(labels('aws_key = "AKIA' + 'X'.repeat(16) + '"')).toContain('Chiave di accesso AWS');
    expect(labels('token: ghp_' + 'a'.repeat(36))).toEqual(['Token GitHub']);
    expect(labels('-----BEGIN OPENSSH PRIVATE KEY-----\nabc')).toEqual(['Chiave privata']);
    expect(labels('-----BEGIN RSA PRIVATE KEY-----')).toEqual(['Chiave privata']);
    expect(labels('ANTHROPIC_API_KEY=sk-ant-api03-' + 'b'.repeat(40))).toContain('Chiave API Anthropic');
    expect(labels('const k = "AIza' + 'c'.repeat(35) + '"')).toEqual(['Chiave API Google']);
    expect(labels('Authorization: Bearer ' + ['eyJ' + 'h'.repeat(17), 'eyJ' + 'p'.repeat(27), 's'.repeat(43)].join('.')))
      .toEqual(['Token JWT']);
    expect(labels('sk_live_' + 'd'.repeat(24))).toEqual(['Chiave Stripe']);
  });

  it('trova le password nelle stringhe di connessione', () => {
    expect(labels('DB_URL=postgres://' + 'admin:' + 'finta-password' + '@db.example.com:5432/app')).toEqual(['Password in una stringa di connessione']);
    expect(labels('mongodb+srv://' + 'user:' + 'finta-password' + '@cluster.example.com')).toEqual(['Password in una stringa di connessione']);
  });

  it('trova password e chiavi scritte in chiaro', () => {
    expect(labels('spring.datasource.password=Qwerty!2026')).toEqual(['Password o chiave in chiaro']);
    expect(labels('"api_key": "f3a9c2e1b7d84c0e"')).toEqual(['Password o chiave in chiaro']);
  });

  it('ignora i valori d\'esempio dei tutorial', () => {
    expect(findSecrets('password=changeme')).toEqual([]);
    expect(findSecrets('password=${DB_PASSWORD}')).toEqual([]);
    expect(findSecrets('api_key: <la-tua-chiave>')).toEqual([]);
    expect(findSecrets('password = process.env.DB_PASSWORD')).toEqual([]);
    expect(findSecrets('password: ********')).toEqual([]);
    expect(findSecrets('secret=your-secret-here')).toEqual([]);
    expect(findSecrets('postgres://user:${PASS}@localhost/db')).toEqual([]);
  });

  it('non segnala testo normale né parole simili', () => {
    expect(findSecrets('Oggi ho capito come funziona la password hashing con BCrypt.')).toEqual([]);
    expect(findSecrets('Il campo password deve avere almeno 8 caratteri')).toEqual([]);
    expect(findSecrets('')).toEqual([]);
    expect(findSecrets(null)).toEqual([]);
  });

  it('indica la riga e oscura il valore', () => {
    const [f] = findSecrets('riga uno\nriga due\nAKIAIOSFODNN7EXAMPL3 qui');
    expect(f.line).toBe(3);
    expect(f.preview).toBe('AKIA…MPL3');
    expect(f.preview).not.toContain('IOSFODNN7');
  });

  it('una stessa chiave conta una volta sola', () => {
    expect(findSecrets('api_key=AKIAIOSFODNN7EXAMPL3')).toHaveLength(1);
  });

  it('mask', () => {
    expect(mask('abcdefghijkl')).toBe('abcd…ijkl');
    expect(mask('short')).toBe('sh…');
  });
});
