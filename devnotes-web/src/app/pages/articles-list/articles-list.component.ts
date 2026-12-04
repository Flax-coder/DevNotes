import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';

import { AuthService } from '../../auth/auth.service';
import { ArticleApiDto } from '../../models/article-api';
import { NOTE_TYPES, NoteType, noteTypeInfo } from '../../models/note-type';
import { ArticlesService } from '../../services/articles.service';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

/**
 * Home: articoli pubblicati da tutti, dal più recente, 10 alla volta con "Carica altri".
 * Il filtro per tipo sta nell'URL (/?tipo=BUG_FIX): si può condividere e funziona con avanti/indietro.
 */
@Component({
  selector: 'app-articles-list',
  standalone: true,
  imports: [RouterLink, PostCardComponent, SidePanelComponent],
  templateUrl: './articles-list.component.html',
  styleUrl: './articles-list.component.css',
})
export class ArticlesListComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private articlesService = inject(ArticlesService);
  private route = inject(ActivatedRoute);
  private destroyRef = inject(DestroyRef);
  readonly auth = inject(AuthService);

  readonly noteTypes = NOTE_TYPES;
  /** Tipo scelto; null = tutti. */
  type: NoteType | null = null;

  articles: ArticleApiDto[] = [];
  loading = true;
  loadingMore = false;
  hasNext = false;
  error = false;
  private nextPage = 0;
  /** Richiesta in corso: cambiando filtro la si annulla, così non arrivano articoli del filtro vecchio. */
  private request?: Subscription;

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const raw = params.get('tipo');
      // Un valore sconosciuto nell'URL vale "tutti", senza errori.
      this.type = NOTE_TYPES.some((t) => t.type === raw) ? (raw as NoteType) : null;
      this.reset();
      this.loadPage();
    });
  }

  /** Nome del tipo scelto, per i messaggi (es. "Bug risolto"). */
  typeLabel(): string {
    return this.type ? noteTypeInfo(this.type).label : '';
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadPage();
  }

  private reset(): void {
    this.request?.unsubscribe();
    this.articles = [];
    this.nextPage = 0;
    this.hasNext = false;
    this.error = false;
    this.loadingMore = false;
  }

  private loadPage(): void {
    if (this.nextPage === 0) this.loading = true; else this.loadingMore = true;

    this.request = this.articlesService.getPage(this.nextPage, ArticlesListComponent.PAGE_SIZE, this.type).subscribe({
      next: (page) => {
        this.articles = [...this.articles, ...page.items];
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: () => {
        // Se fallisce "Carica altri" teniamo gli articoli già mostrati: il pulsante resta per riprovare.
        if (this.articles.length === 0) this.error = true;
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }
}
