import { ChangeDetectionStrategy, Component, ElementRef, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { REACTIONS, ReactionCount, ReactionType, reactionEmoji, reactionLabel, toggleReaction } from '../../models/reaction';
import { ReactionsService } from '../../services/reactions.service';

/**
 * Reazioni sotto un articolo: una "pillola" per ogni reazione già data (emoji + numero)
 * e un pulsante per aggiungerne altre. Il clic si vede subito; se il server rifiuta, si torna indietro.
 * Chi non ha fatto l'accesso vede i numeri e un link al login.
 */
@Component({
  selector: 'app-reaction-bar',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './reaction-bar.component.html',
  styleUrl: './reaction-bar.component.css',
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(keydown.escape)': 'menuOpen.set(false)',
  },
})
export class ReactionBarComponent {
  readonly articleId = input.required<number>();
  readonly canReact = input(false);

  readonly all = REACTIONS;
  readonly emoji = reactionEmoji;
  readonly label = reactionLabel;

  readonly reactions = signal<ReactionCount[]>([]);
  readonly menuOpen = signal(false);
  /** Una richiesta alla volta per tipo, così due clic veloci non si accavallano. */
  private readonly pending = new Set<ReactionType>();

  /** Le reazioni da mostrare come pillole: quelle date da qualcuno (o da te). */
  readonly shown = computed(() => this.reactions().filter((r) => r.count > 0 || r.reacted));
  readonly total = computed(() => this.reactions().reduce((sum, r) => sum + r.count, 0));

  private readonly service = inject(ReactionsService);
  private readonly host = inject(ElementRef<HTMLElement>);

  constructor() {
    effect((onCleanup) => {
      const sub = this.service.list(this.articleId()).subscribe({
        next: (list) => this.reactions.set(list),
        error: () => this.reactions.set([]),
      });
      onCleanup(() => sub.unsubscribe());
    });
  }

  isOn(type: ReactionType): boolean {
    return this.reactions().some((r) => r.type === type && r.reacted);
  }

  toggle(type: ReactionType): void {
    if (!this.canReact() || this.pending.has(type)) return;
    const before = this.reactions();
    const wasOn = before.some((r) => r.type === type && r.reacted);

    this.pending.add(type);
    this.reactions.set(toggleReaction(before, type));

    const id = this.articleId();
    const request = wasOn ? this.service.remove(id, type) : this.service.add(id, type);
    request.subscribe({
      next: (list) => {
        this.pending.delete(type);
        this.reactions.set(list);
      },
      error: () => {
        this.pending.delete(type);
        this.reactions.set(before);
      },
    });
  }

  pickFromMenu(type: ReactionType): void {
    this.toggle(type);
    this.menuOpen.set(false);
  }

  onDocumentClick(e: MouseEvent): void {
    if (this.menuOpen() && !this.host.nativeElement.contains(e.target as Node)) this.menuOpen.set(false);
  }
}
