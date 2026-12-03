import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Logo DevNotes: il simbolo (blocco note con "D" e spunta) e la scritta bicolore.
 * Vettoriale e senza sfondo: "Dev" usa il colore del testo e "Notes" il verde del tema,
 * quindi si adatta da solo al tema chiaro e scuro. Lo stesso simbolo è in public/favicon.svg.
 */
@Component({
  selector: 'app-logo',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="logo" role="img" aria-label="DevNotes" [style.--logo-size.px]="size()">
      <svg class="logo__mark" viewBox="0 0 64 64" aria-hidden="true">
        <path fill="#1e5a37" d="M16 10h28l14 14v26a10 10 0 0 1-10 10H16A10 10 0 0 1 6 50V20a10 10 0 0 1 10-10z" />
        <path fill="#e3ebe5" d="M44 10v10a4 4 0 0 0 4 4h10z" />
        <g fill="#6fcf97">
          <rect x="12" y="3" width="8" height="11" rx="2.5" />
          <rect x="23" y="3" width="8" height="11" rx="2.5" />
          <rect x="34" y="3" width="8" height="11" rx="2.5" />
        </g>
        <path fill="#fff" fill-rule="evenodd"
              d="M17 22h12c10.5 0 17 6.4 17 15s-6.5 15-17 15H17zm7.5 7v16H29c6 0 9.5-3.2 9.5-8s-3.5-8-9.5-8z" />
        <path fill="none" stroke="#1e5a37" stroke-width="10" stroke-linecap="round" stroke-linejoin="round"
              d="M37 47l5.5 5.5L55 40" />
        <path fill="none" stroke="#6fcf97" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"
              d="M37 47l5.5 5.5L55 40" />
      </svg>
      @if (showName()) {
        <span class="logo__name" aria-hidden="true">Dev<span class="logo__accent">Notes</span></span>
      }
    </span>
  `,
  styles: [`
    :host { display: inline-flex; }
    .logo {
      display: inline-flex;
      align-items: center;
      gap: calc(var(--logo-size) * 0.27);
      color: var(--text);
      line-height: 1;
    }
    .logo__mark {
      width: var(--logo-size);
      height: var(--logo-size);
      flex: none;
    }
    .logo__name {
      font-family: var(--font-sans);
      font-weight: 800;
      font-size: calc(var(--logo-size) * 0.7);
      letter-spacing: -0.045em;
      white-space: nowrap;
    }
    .logo__accent { color: var(--primary); }
  `],
})
export class LogoComponent {
  /** Lato del simbolo in px; la scritta si proporziona di conseguenza. */
  readonly size = input(34);
  /** false = solo il simbolo (es. spazi molto stretti). */
  readonly showName = input(true);
}
