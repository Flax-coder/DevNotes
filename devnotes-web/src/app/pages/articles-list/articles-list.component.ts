import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../auth/auth.service';
import { TagsService } from '../../services/tags.service';
import { TagUsage } from '../../models/tag';

/** Home: tutti gli articoli pubblicati, 10 alla volta con "Carica altri". */
@Component({
  selector: 'app-articles-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './articles-list.component.html',
  styleUrls: ['./articles-list.css']
})
export class ArticlesListComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private articlesService = inject(ArticlesService);
  private tagsService = inject(TagsService);
  auth = inject(AuthService);

  popularTags: TagUsage[] = [];

  articles: ArticleApiDto[] = [];
  loading = true;
  loadingMore = false;
  hasNext = false;
  error = '';
  private nextPage = 0;

  ngOnInit(): void {
    this.loadPage();
    this.tagsService.popular(10).subscribe({
      next: (tags) => (this.popularTags = tags),
      error: () => (this.popularTags = []), // la riga dei tag è un extra: se fallisce non la mostriamo
    });
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadPage();
  }

  private loadPage(): void {
    const first = this.nextPage === 0;
    if (first) this.loading = true; else this.loadingMore = true;

    this.articlesService.getPage(this.nextPage, ArticlesListComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        this.articles = [...this.articles, ...page.items];
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: () => {
        this.error = 'Errore nel caricare gli articoli';
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }

  getCoverUrl(a: ArticleApiDto): string | null {
    const path = a.images
      ?.find(img => img?.path?.trim())
      ?.path
      ?.trim();

    return path ? path : null;
  }
}
