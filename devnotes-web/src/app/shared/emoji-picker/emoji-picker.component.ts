import {
  ChangeDetectionStrategy, Component, ElementRef, computed, inject, input, output, signal, viewChild,
} from '@angular/core';

import { EMOJI_GROUPS, EmojiItem, findEmoji, insertAtCursor, searchEmoji } from './emoji-data';

const RECENT_KEY = 'devnotes-emoji-recent';
const RECENT_MAX = 8;

/**
 * Pulsante 😊 che apre una griglia di emoji e inserisce quella scelta nel campo collegato,
 * nella posizione del cursore. Uso: <app-emoji-picker [target]="campo" />
 * Senza [target] emette solo (picked): l'inserimento lo fa il genitore (es. l'editor Markdown).
 * Le ultime usate restano in cima (salvate nel browser).
 */
@Component({
  selector: 'app-emoji-picker',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(keydown.escape)': 'close(true)',
  },
  templateUrl: './emoji-picker.component.html',
  styleUrl: './emoji-picker.component.css',
})
export class EmojiPickerComponent {
  /** Campo in cui inserire l'emoji. */
  readonly target = input<HTMLInputElement | HTMLTextAreaElement | null | undefined>(null);
  /** Da che parte si apre il pannello rispetto al pulsante. */
  readonly align = input<'start' | 'end'>('end');
  /** L'emoji scelta (emessa sempre, anche quando viene inserita in [target]). */
  readonly picked = output<string>();

  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly toggleBtn = viewChild<ElementRef<HTMLButtonElement>>('toggleBtn');
  private readonly searchBox = viewChild<ElementRef<HTMLInputElement>>('search');

  readonly groups = EMOJI_GROUPS;
  readonly open = signal(false);
  readonly query = signal('');
  readonly activeGroup = signal(EMOJI_GROUPS[0].id);
  readonly recent = signal<EmojiItem[]>(loadRecent());

  readonly results = computed(() => searchEmoji(this.query()));
  readonly visibleItems = computed(
    () => this.groups.find((g) => g.id === this.activeGroup())?.items ?? [],
  );

  toggle(): void {
    if (this.open()) {
      this.close(false);
      return;
    }
    this.query.set('');
    this.open.set(true);
    setTimeout(() => this.searchBox()?.nativeElement.focus());
  }

  close(returnFocus: boolean): void {
    if (!this.open()) return;
    this.open.set(false);
    if (returnFocus) this.toggleBtn()?.nativeElement.focus();
  }

  pick(item: EmojiItem): void {
    const el = this.target();
    if (el) insertAtCursor(el, item.char);
    this.picked.emit(item.char);
    this.remember(item);
    this.open.set(false);
  }

  onSearch(value: string): void {
    this.query.set(value);
  }

  /** Invio nella ricerca: inserisce il primo risultato. */
  pickFirst(event: Event): void {
    event.preventDefault();
    const first = this.results()[0];
    if (first) this.pick(first);
  }

  onDocumentClick(event: MouseEvent): void {
    if (this.open() && !this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
  }

  private remember(item: EmojiItem): void {
    const next = [item, ...this.recent().filter((e) => e.char !== item.char)].slice(0, RECENT_MAX);
    this.recent.set(next);
    try {
      localStorage.setItem(RECENT_KEY, JSON.stringify(next.map((e) => e.char)));
    } catch {
      /* storage non disponibile: pazienza, restano solo per questa pagina */
    }
  }
}

function loadRecent(): EmojiItem[] {
  try {
    const chars = JSON.parse(localStorage.getItem(RECENT_KEY) ?? '[]') as string[];
    return chars.map(findEmoji).filter((e): e is EmojiItem => !!e).slice(0, RECENT_MAX);
  } catch {
    return [];
  }
}
