import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';

import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

/** /cerca?q=...: risultati 10 alla volta, con «Carica altri». */
@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, PostCardComponent, SidePanelComponent],
  templateUrl: './search.component.html',
})
export class SearchComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private route = inject(ActivatedRoute);
  private articlesService = inject(ArticlesService);
  private destroyRef = inject(DestroyRef);

  loading = false;
  loadingMore = false;
  error: string | null = null;

  q = '';
  items: ArticleApiDto[] = [];
  total = 0;
  hasNext = false;
  private nextPage = 0;

  ngOnInit(): void {
    // Una nuova ricerca dalla barra in alto cambia solo il parametro: si riparte da capo.
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((pm) => {
      this.q = (pm.get('q') ?? '').trim();
      this.items = [];
      this.total = 0;
      this.hasNext = false;
      this.nextPage = 0;
      this.error = null;
      this.loadingMore = false;
      this.loading = !!this.q;
      if (this.q) this.loadPage();
    });
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadPage();
  }

  private loadPage(): void {
    const q = this.q;
    this.articlesService.search(q, this.nextPage, SearchComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        if (q !== this.q) return;          // risposta di una ricerca precedente
        this.items = [...this.items, ...page.items];
        this.total = page.totalElements;
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: (err: unknown) => {
        if (q !== this.q) return;
        this.error =
          err instanceof HttpErrorResponse
            ? (err.error?.message ?? err.message)
            : 'Errore durante la ricerca.';
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }
}
