import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ArticleApiDto } from '../../models/article-api';
import { UserSummary } from '../../models/user-summary';
import { ArticlesService } from '../../services/articles.service';
import { UsersService } from '../../services/users.service';
import { FollowButtonComponent } from '../../shared/follow-button/follow-button.component';

/**
 * Feed personale: i tuoi articoli e quelli di chi segui, 10 alla volta.
 * Se è vuoto mostra gli articoli recenti di tutti; in alto i suggerimenti "Persone da seguire".
 */
@Component({
  selector: 'app-feed',
  standalone: true,
  imports: [CommonModule, RouterLink, FollowButtonComponent],
  templateUrl: './feed.component.html',
  styleUrls: ['./feed.component.css'],
})
export class FeedComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private articlesService = inject(ArticlesService);
  private usersService = inject(UsersService);

  articles: ArticleApiDto[] = [];
  hasNext = false;
  loading = true;
  loadingMore = false;
  errorMessage = '';
  private nextPage = 0;

  /** Feed vuoto: al suo posto gli articoli recenti di tutti. */
  recent: ArticleApiDto[] = [];

  suggestions: UserSummary[] = [];

  ngOnInit(): void {
    this.reloadFeed();
    this.usersService.getSuggestions(5).subscribe({
      next: (s) => (this.suggestions = s),
      error: () => (this.suggestions = []),
    });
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
        this.errorMessage = 'Errore durante il caricamento del feed.';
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

  /** Dopo un segui/smetti di seguire dai suggerimenti, il feed cambia: lo ricarichiamo. */
  onFollowChanged(): void {
    this.reloadFeed();
  }

  toggleLike(article: ArticleApiDto): void {
    this.articlesService.toggleLike(article.id).subscribe({
      next: (response) => {
        article.likedByCurrentUser = response.liked;
        article.likesCount = response.likesCount;
      },
      error: (err) => console.error('LIKE ERROR:', err),
    });
  }

  initial(name: string | null | undefined): string {
    return (name || '?').charAt(0).toUpperCase();
  }
}
