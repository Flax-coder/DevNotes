import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';

/**
 * Foto profilo, oppure l'iniziale del nome su un colore ricavato dall'handle:
 * la stessa persona ha sempre lo stesso colore. Se la foto non si carica, torna all'iniziale.
 */
@Component({
  selector: 'app-avatar',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (src() && src() !== brokenSrc()) {
      <img class="avatar" [src]="src()" alt="" [style.width.px]="size()" [style.height.px]="size()"
           (error)="brokenSrc.set(src())" />
    } @else {
      <span class="avatar" aria-hidden="true"
            [style.width.px]="size()" [style.height.px]="size()"
            [style.font-size.px]="size() * 0.42" [style.background]="color()">{{ initial() }}</span>
    }
  `,
  styles: [`:host { display: inline-flex; flex: none; }`],
})
export class AvatarComponent {
  readonly name = input<string | null | undefined>('');
  /** Base del colore: l'handle è stabile anche se la persona cambia nome visualizzato. */
  readonly seed = input<string | null | undefined>('');
  readonly src = input<string | null | undefined>(null);
  readonly size = input(36);

  /** Ultimo URL che non si è caricato: se la foto cambia, si riprova con quella nuova. */
  readonly brokenSrc = signal<string | null | undefined>(null);

  readonly initial = computed(() => (this.name() || '?').trim().charAt(0).toUpperCase() || '?');

  readonly color = computed(() => {
    const key = this.seed() || this.name() || '';
    let hash = 0;
    for (const ch of key) hash = (hash * 31 + ch.charCodeAt(0)) | 0;
    return `hsl(${Math.abs(hash) % 360} 45% 46%)`;
  });
}
