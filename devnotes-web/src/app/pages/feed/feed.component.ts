import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ArticleApiDto } from '../../models/article-api';
import { ArticlesService } from '../../services/articles.service';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

/**
 * Feed personale: i tuoi articoli e quelli di chi segui, 10 alla volta.
 * Se è vuoto mostra gli articoli recenti di tutti; le persone da seguire sono nel pannello a destra.
 */
@Component({
  selector: 'app-feed',
  standalone: true,
  imports: [RouterLink, PostCardComponent, SidePanelComponent],
  templateUrl: './feed.component.html',
  styles: [`.recent-title { margin: 12px 0 0; }`],
})
export class FeedComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private articlesService = inject(ArticlesService);

  articles: ArticleApiDto[] = [];
  hasNext = false;
  loading = true;
  loadingMore = false;
  errorMessage = '';
  private nextPage = 0;

  /** Feed vuoto: al suo posto gli articoli recenti di tutti. */
  recent: ArticleApiDto[] = [];

  ngOnInit(): void {
    this.reloadFeed();
  }

  /** Ricarica il feed dall'inizio (es. dopo aver seguito qualcuno). */
  reloadFeed(): void {
    this.articles = [];
    this.recent = [];
    this.nextPage = 0;
    this.loading = true;
    this.loadPage();
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadPage();
  }

  toggleLike(article: ArticleApiDto): void {
    this.articlesService.toggleLike(article.id).subscribe({
      next: (res) => {
        const update = (list: ArticleApiDto[]) =>
          list.map((a) => (a.id === article.id ? { ...a, likedByCurrentUser: res.liked, likesCount: res.likesCount } : a));
        this.articles = update(this.articles);
        this.recent = update(this.recent);
      },
    });
  }

  private loadPage(): void {
    this.errorMessage = '';

    this.articlesService.getFeed(this.nextPage, FeedComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        this.articles = [...this.articles, ...page.items];
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;

        if (page.page === 0 && page.items.length === 0) {
          this.loadRecent();
        }
      },
      error: () => {
        if (this.articles.length === 0) this.errorMessage = 'Errore durante il caricamento del feed.';
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }

  private loadRecent(): void {
    this.articlesService.getPage(0, FeedComponent.PAGE_SIZE).subscribe({
      next: (page) => (this.recent = page.items),
      error: () => (this.recent = []),
    });
  }
}
