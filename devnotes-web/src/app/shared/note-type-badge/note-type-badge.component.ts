import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { NoteType, noteTypeInfo } from '../../models/note-type';

/** Etichetta del tipo di nota (es. "🐛 Bug risolto"), per card, articolo e liste. */
@Component({
  selector: 'app-note-type-badge',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="badge" [attr.data-type]="info().type"><span aria-hidden="true">{{ info().emoji }}</span> {{ info().label }}</span>`,
  styles: `
    :host { display: inline-flex; }
    .badge {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      height: 22px;
      padding: 0 8px;
      border-radius: 999px;
      background: var(--card-2);
      color: var(--text);
      font-size: 0.74rem;
      font-weight: 600;
      white-space: nowrap;
    }
  `,
})
export class NoteTypeBadgeComponent {
  readonly type = input<NoteType | null | undefined>(null);
  readonly info = computed(() => noteTypeInfo(this.type()));
}
