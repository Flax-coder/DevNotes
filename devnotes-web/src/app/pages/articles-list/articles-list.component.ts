import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../auth/auth.service';
import { ArticleApiDto } from '../../models/article-api';
import { ArticlesService } from '../../services/articles.service';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

/** Home: articoli pubblicati da tutti, dal più recente, 10 alla volta con "Carica altri". */
@Component({
  selector: 'app-articles-list',
  standalone: true,
  imports: [RouterLink, PostCardComponent, SidePanelComponent],
  templateUrl: './articles-list.component.html',
})
export class ArticlesListComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private articlesService = inject(ArticlesService);
  readonly auth = inject(AuthService);

  articles: ArticleApiDto[] = [];
  loading = true;
  loadingMore = false;
  hasNext = false;
  error = false;
  private nextPage = 0;

  ngOnInit(): void {
    this.loadPage();
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadPage();
  }

  /** Aggiorna like e contatore con la risposta del server. */
  toggleLike(article: ArticleApiDto): void {
    this.articlesService.toggleLike(article.id).subscribe({
      next: (res) => {
        this.articles = this.articles.map((a) =>
          a.id === article.id ? { ...a, likedByCurrentUser: res.liked, likesCount: res.likesCount } : a,
        );
      },
    });
  }

  private loadPage(): void {
    if (this.nextPage === 0) this.loading = true; else this.loadingMore = true;

    this.articlesService.getPage(this.nextPage, ArticlesListComponent.PAGE_SIZE).subscribe({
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
