import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';

import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { IconComponent } from '../../shared/icon/icon.component';
import { timeAgo } from '../../utils/time';
import { NoteTypeBadgeComponent } from '../../shared/note-type-badge/note-type-badge.component';

/** /writer/articles: i propri articoli, con modifica ed eliminazione (conferma nella riga). */
@Component({
  selector: 'app-writer-articles',
  standalone: true,
  imports: [CommonModule, RouterModule, IconComponent, NoteTypeBadgeComponent],
  templateUrl: './writer-articles.component.html',
})
export class WriterArticlesComponent implements OnInit {
  private articlesService = inject(ArticlesService);

  loading = false;
  error = '';
  items: ArticleApiDto[] = [];

  /** Riga in cui si sta chiedendo conferma dell'eliminazione. */
  confirmingId: number | null = null;
  deletingId: number | null = null;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = '';

    this.articlesService.getMine().subscribe({
      next: (res) => {
        this.items = res ?? [];
        this.loading = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento dei tuoi articoli';
        this.loading = false;
      },
    });
  }

  remove(id: number): void {
    this.deletingId = id;
    this.error = '';

    this.articlesService.delete(id).subscribe({
      next: () => {
        this.items = this.items.filter((a) => a.id !== id);
        this.deletingId = null;
        this.confirmingId = null;
      },
      error: () => {
        this.error = "Errore durante l'eliminazione";
        this.deletingId = null;
      },
    });
  }

  when(date: string | null | undefined): string {
    return timeAgo(date);
  }

  getCoverUrl(a: ArticleApiDto): string | null {
    return a.images?.map((img) => img?.path?.trim()).find((p) => !!p) ?? null;
  }

  onCoverError(ev: Event) {
    (ev.target as HTMLImageElement).style.display = 'none';
  }
}
