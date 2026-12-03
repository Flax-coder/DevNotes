import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { TagsService } from '../../services/tags.service';
import { ArticlesService } from '../../services/articles.service';
import { AuthService } from '../../auth/auth.service';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';
import { ArticleApiDto } from '../../models/article-api';

/** /tag/:name: articoli pubblicati con quel tag, 10 alla volta. */
@Component({
  selector: 'app-tag-articles',
  standalone: true,
  imports: [CommonModule, RouterLink, PostCardComponent, SidePanelComponent],
  templateUrl: './tag-articles.component.html',
})
export class TagArticlesComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private route = inject(ActivatedRoute);
  private tags = inject(TagsService);
  private articlesService = inject(ArticlesService);
  readonly auth = inject(AuthService);
  private destroyRef = inject(DestroyRef);

  tag = '';
  articles: ArticleApiDto[] = [];
  total = 0;
  hasNext = false;
  loading = true;
  loadingMore = false;
  error = '';
  private nextPage = 0;

  ngOnInit(): void {
    // Cliccando un altro tag dalla stessa pagina il componente resta: ricarichiamo.
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.tag = params.get('name') ?? '';
      this.articles = [];
      this.nextPage = 0;
      this.error = '';
      this.loading = true;
      this.loadPage();
    });
  }

  /** Mi piace dalla card: aggiorna solo l'articolo toccato. */
  toggleLike(article: ArticleApiDto): void {
    this.articlesService.toggleLike(article.id).subscribe({
      next: (res) => {
        this.articles = this.articles.map((a) =>
          a.id === article.id ? { ...a, likedByCurrentUser: res.liked, likesCount: res.likesCount } : a,
        );
      },
    });
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadPage();
  }

  private loadPage(): void {
    this.tags.articles(this.tag, this.nextPage, TagArticlesComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        this.articles = [...this.articles, ...page.items];
        this.total = page.totalElements;
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento degli articoli';
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }
}
