import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { SecretFinding } from '../../utils/secret-scan';

/** Avviso prima di pubblicare un testo che sembra contenere segreti (vedi utils/secret-scan). */
@Component({
  selector: 'app-secret-warning',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (findings().length) {
      <div class="secret-warning" role="alert">
        <strong>Attenzione: sembra che ci sia un segreto.</strong>
        <ul>
          @for (f of findings(); track $index) {
            <li>{{ f.label }} alla riga {{ f.line }}: <code>{{ f.preview }}</code></li>
          }
        </ul>
        <p>
          Se lo pubblichi lo vedranno tutti, e un segreto pubblicato va considerato rubato:
          sostituiscilo con un valore d'esempio (es. <code>{{ example }}</code>).
          Se è già finito online, revocalo e generane uno nuovo.
          Se invece è un valore finto, puoi {{ action() }} comunque.
        </p>
      </div>
    }
  `,
  styles: [`
    .secret-warning {
      padding: 12px 14px; border: 1px solid color-mix(in srgb, var(--danger) 45%, transparent);
      border-radius: var(--radius-sm); background: color-mix(in srgb, var(--danger) 8%, transparent);
      font-size: 0.88rem; line-height: 1.45;
    }
    .secret-warning strong { color: var(--danger); }
    .secret-warning ul { margin: 6px 0; padding-left: 18px; }
    .secret-warning p { margin: 0; color: var(--muted); }
    .secret-warning code { font-family: var(--font-mono); font-size: 0.84em; overflow-wrap: anywhere; }
  `],
})
export class SecretWarningComponent {
  readonly findings = input.required<SecretFinding[]>();
  /** "pubblicare", "salvare", "commentare". */
  readonly action = input('pubblicare');
  readonly example = '${API_KEY}';
}
