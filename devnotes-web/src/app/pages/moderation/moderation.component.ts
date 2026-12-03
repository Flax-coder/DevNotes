import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { ArticlesService, ArticleStatus } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { IconComponent } from '../../shared/icon/icon.component';
import { timeAgo } from '../../utils/time';
import { NoteTypeBadgeComponent } from '../../shared/note-type-badge/note-type-badge.component';

/**
 * Moderazione a posteriori (MODERATOR / ADMIN): gli articoli escono subito,
 * qui si possono nascondere e ripristinare.
 */
@Component({
  selector: 'app-moderation',
  standalone: true,
  imports: [CommonModule, RouterModule, IconComponent, NoteTypeBadgeComponent],
  templateUrl: './moderation.component.html',
})
export class ModerationComponent implements OnInit {
  private articles = inject(ArticlesService);

  /** Scheda attiva: articoli pubblicati (da eventualmente nascondere) o nascosti (da ripristinare). */
  tab: ArticleStatus = 'PUBLISHED';

  loading = false;
  error = '';
  items: ArticleApiDto[] = [];
  /** id degli articoli su cui è in corso un'azione (per disabilitare i pulsanti). */
  busy = new Set<number>();

  ngOnInit(): void {
    this.load();
  }

  showTab(tab: ArticleStatus): void {
    if (this.tab === tab) return;
    this.tab = tab;
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = '';
    this.items = [];

    this.articles.getForModeration(this.tab).subscribe({
      next: (res) => {
        this.items = res ?? [];
        this.loading = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento degli articoli';
        this.loading = false;
      },
    });
  }

  when(date: string | null | undefined): string {
    return timeAgo(date);
  }

  hide(id: number): void {
    this.run(id, this.articles.hide(id), 'Errore: articolo non nascosto');
  }

  restore(id: number): void {
    this.run(id, this.articles.restore(id), 'Errore: articolo non ripristinato');
  }

  /** Esegue l'azione e, se va a buon fine, toglie l'articolo dalla scheda corrente. */
  private run(id: number, action: ReturnType<ArticlesService['hide']>, errorMessage: string): void {
    this.busy.add(id);
    this.error = '';

    action.subscribe({
      next: () => {
        this.items = this.items.filter((a) => a.id !== id);
        this.busy.delete(id);
      },
      error: (err) => {
        this.error = err?.error?.message || errorMessage;
        this.busy.delete(id);
      },
    });
  }
}
